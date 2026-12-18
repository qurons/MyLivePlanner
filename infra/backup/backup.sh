#!/usr/bin/env bash
# Daily logical backup of the production database.
#
#   infra/backup/backup.sh [label]
#
# Writes $BACKUP_DIR/mylive-<label>-<UTC timestamp>.dump (pg_dump custom
# format, mode 600), checks that pg_restore can read it, then deletes dumps
# older than $RETENTION_DAYS days. Rotation runs only after a good backup,
# so a failing pg_dump never eats the last good copies.
set -euo pipefail
. "$(dirname "$0")/common.sh"

label="${1:-daily}"
case "$label" in *[!a-z0-9-]*|'') die "label must be [a-z0-9-]" ;; esac

umask 077
mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

# One run at a time (flock is on the VPS; skipped where it is missing).
if command -v flock >/dev/null 2>&1; then
  exec 9>"$BACKUP_DIR/.lock"
  flock -n 9 || die "another backup is running"
fi

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
final="$BACKUP_DIR/mylive-$label-$stamp.dump"
tmp="$final.partial"
trap 'rm -f "$tmp"' EXIT

log "backup start -> $final"
pg_exec 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --compress=6 --no-owner' > "$tmp"

# A dump pg_restore cannot list is not a backup.
entries="$(pg_exec_i 'pg_restore --list' < "$tmp" | grep -vc '^;' || true)"
[ "${entries:-0}" -gt 0 ] || die "dump is unreadable or empty"

mv "$tmp" "$final"
trap - EXIT
size="$(du -h "$final" | cut -f1)"
log "backup ok: $final ($size, $entries TOC entries)"

# Rotation: anything older than RETENTION_DAYS (minus an hour of cron jitter).
max_age_min=$(( RETENTION_DAYS * 24 * 60 - 60 ))
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'mylive-*.dump' -mmin +"$max_age_min" -print -delete \
  | while read -r old; do log "rotated out: $old"; done
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'mylive-*.dump.partial' -mmin +60 -delete

log "kept: $(ls -1 "$BACKUP_DIR"/mylive-*.dump | wc -l | tr -d ' ') dump(s)"
