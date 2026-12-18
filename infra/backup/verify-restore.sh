#!/usr/bin/env bash
# Proves a dump restores, without touching production.
#
#   infra/backup/verify-restore.sh [dump-file]     (default: newest dump)
#
# Starts a throwaway container from the same image as mylive-postgres, with
# no network, restores the dump into it with --exit-on-error, and compares
# the restored tables and row counts with the live database. The container
# is removed on exit, also on failure.
set -euo pipefail
. "$(dirname "$0")/common.sh"

dump="${1:-$(latest_dump)}"
[ -n "$dump" ] && [ -f "$dump" ] || die "no dump found (looked in $BACKUP_DIR)"

image="$($DOCKER inspect -f '{{.Config.Image}}' "$PG_CONTAINER")"
scratch="mylive-restore-check-$$"
trap '$DOCKER rm -f "$scratch" >/dev/null 2>&1 || true' EXIT

log "verify: $dump in throwaway container $scratch ($image)"
$DOCKER run -d --name "$scratch" --network none --memory 512m \
  -e POSTGRES_PASSWORD="$(head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')" \
  "$image" >/dev/null

# The init-time server listens on the socket only, so a TCP answer means the real start.
for _ in $(seq 1 60); do
  $DOCKER exec "$scratch" pg_isready -h 127.0.0.1 -U postgres -q 2>/dev/null && break
  sleep 1
done
$DOCKER exec "$scratch" pg_isready -h 127.0.0.1 -U postgres -q || die "scratch Postgres did not start"

$DOCKER exec "$scratch" createdb -U postgres restore_check
$DOCKER exec -i "$scratch" pg_restore -U postgres -d restore_check \
  --exit-on-error --no-owner --no-privileges < "$dump"
log "restore finished without errors"

counts_sql=$(cat <<'SQL'
SELECT format('SELECT %L || ''|'' || count(*) FROM %I.%I', n.nspname || '.' || c.relname, n.nspname, c.relname)
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE c.relkind IN ('r','p') AND n.nspname NOT IN ('pg_catalog','information_schema')
  AND n.nspname NOT LIKE 'pg_toast%'
ORDER BY 1
\gexec
SQL
)
restored="$(printf '%s\n' "$counts_sql" | $DOCKER exec -i "$scratch" psql -U postgres -d restore_check -At -v ON_ERROR_STOP=1)"
live="$(printf '%s\n' "$counts_sql" | pg_exec_i 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -v ON_ERROR_STOP=1')"

tables="$(printf '%s\n' "$restored" | grep -c '|' || true)"
[ "$tables" -gt 0 ] || die "restored database has no tables"
printf '%s\n' "$restored" | grep -q 'flyway_schema_history|' || die "flyway_schema_history missing after restore"

flyway="$($DOCKER exec "$scratch" psql -U postgres -d restore_check -Atc \
  "select installed_rank || ' (v' || version || ')' from flyway_schema_history where success order by installed_rank desc limit 1")"
log "restored: $tables tables, flyway rank $flyway"

# Rows written after the dump are expected; missing tables are not.
missing="$(comm -23 <(printf '%s\n' "$live" | cut -d'|' -f1 | sort) <(printf '%s\n' "$restored" | cut -d'|' -f1 | sort))"
if [ -n "$missing" ]; then
  log "tables in live but not in the dump (newer migrations?):"; printf '  %s\n' $missing
fi
log "row counts (table | restored | live), differing rows only:"
join -t'|' -a1 -e'-' -o 0,1.2,2.2 <(printf '%s\n' "$restored" | sort) <(printf '%s\n' "$live" | sort) \
  | awk -F'|' '$2 != $3 { printf "  %s | %s | %s\n", $1, $2, $3; d++ } END { if (!d) print "  (none: restored data matches live)" }'
log "verify ok"
