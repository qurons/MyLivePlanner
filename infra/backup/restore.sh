#!/usr/bin/env bash
# Restores a dump INTO PRODUCTION. Destructive: replaces the live data.
#
#   infra/backup/restore.sh <dump-file>
#
# Steps: verify the dump in a throwaway container, take a "prerestore" backup
# of the current data, stop the backend, restore in one transaction (all or
# nothing), start the backend again. Asks you to type the database name.
set -euo pipefail
. "$(dirname "$0")/common.sh"
here="$(cd "$(dirname "$0")" && pwd)"

dump="${1:-}"
[ -n "$dump" ] && [ -f "$dump" ] || die "usage: restore.sh <dump-file>"
BACKEND_CONTAINER="${BACKEND_CONTAINER:-mylive-backend}"

db="$(pg_exec 'printf %s "$POSTGRES_DB"')"
echo "This replaces ALL data in database '$db' ($PG_CONTAINER) with $dump."
read -r -p "Type the database name to continue: " answer
[ "$answer" = "$db" ] || die "aborted"

"$here/verify-restore.sh" "$dump"
"$here/backup.sh" prerestore

log "stopping $BACKEND_CONTAINER"
$DOCKER stop "$BACKEND_CONTAINER" >/dev/null
trap 'log "starting $BACKEND_CONTAINER"; $DOCKER start "$BACKEND_CONTAINER" >/dev/null' EXIT

pg_exec_i 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner --single-transaction --exit-on-error' < "$dump"
log "restore into $db done"
