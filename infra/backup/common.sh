# Shared settings for the backup scripts. Sourced, not run.
# Every value can be overridden from the environment.

PG_CONTAINER="${PG_CONTAINER:-mylive-postgres}"
BACKUP_DIR="${BACKUP_DIR:-/opt/mylive/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-7}"

# The VPS user is not in the docker group, so fall back to passwordless sudo.
if [ -z "${DOCKER:-}" ]; then
  if docker info >/dev/null 2>&1; then
    DOCKER="docker"
  else
    DOCKER="sudo -n docker"
  fi
fi

log() { printf '%s %s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$*"; }
die() { log "ERROR: $*" >&2; exit 1; }

# Runs a shell snippet inside the live Postgres container, where
# POSTGRES_USER and POSTGRES_DB are already set: no secrets on the host side.
pg_exec() { $DOCKER exec "$PG_CONTAINER" sh -c "$1"; }
pg_exec_i() { $DOCKER exec -i "$PG_CONTAINER" sh -c "$1"; }

latest_dump() {
  ls -1t "$BACKUP_DIR"/mylive-*.dump 2>/dev/null | head -n 1
}
