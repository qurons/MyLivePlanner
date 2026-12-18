#!/usr/bin/env bash
# Copies the newest dump off the VPS, encrypted, to Google Drive (audit AUD-017).
#
#   infra/backup/offsite.sh            (cron runs it after backup.sh)
#
# 1. Encrypts the newest $BACKUP_DIR/mylive-*.dump with the backup public key (gpg).
#    Only the public key is on the VPS; the private key is kept offline by the owner,
#    so neither the VPS nor Google can read an uploaded copy.
# 2. Uploads it with rclone (Docker image, nothing installed on the host) and checks
#    that the remote size matches.
# 3. Deletes remote copies older than $OFFSITE_RETENTION_DAYS days, only after a good upload.
set -euo pipefail
. "$(dirname "$0")/common.sh"

OFFSITE_DIR="${OFFSITE_DIR:-/opt/mylive/offsite}"            # rclone.conf + gnupg home, mode 700
OFFSITE_REMOTE="${OFFSITE_REMOTE:-gdrive:MyLivePlanner-backups}"
OFFSITE_RETENTION_DAYS="${OFFSITE_RETENTION_DAYS:-30}"
RCLONE_IMAGE="${RCLONE_IMAGE:-rclone/rclone:1.76.1@sha256:62dae32d3bf7a5d665b6bdb184ae8a154f94a4ef3481de0172d9f25768166134}"
export GNUPGHOME="$OFFSITE_DIR/gnupg"

[ -f "$OFFSITE_DIR/rclone.conf" ] || die "no $OFFSITE_DIR/rclone.conf: Google Drive is not connected yet"
recipient="$(cat "$OFFSITE_DIR/recipient" 2>/dev/null || true)"
[ -n "$recipient" ] || die "no $OFFSITE_DIR/recipient: backup public key is not set up"

dump="$(latest_dump)"
[ -n "$dump" ] || die "no dump in $BACKUP_DIR"

umask 077
enc="$OFFSITE_DIR/$(basename "$dump").gpg"
trap 'rm -f "$enc"' EXIT
gpg --batch --yes --quiet --trust-model always --recipient "$recipient" --output "$enc" --encrypt "$dump"

rclone() {
  $DOCKER run --rm --user "$(id -u):$(id -g)" \
    -e RCLONE_CONFIG=/config/rclone.conf \
    -v "$OFFSITE_DIR:/config" -v "$OFFSITE_DIR:/data:ro" \
    "$RCLONE_IMAGE" "$@"
}

name="$(basename "$enc")"
log "offsite upload start -> $OFFSITE_REMOTE/$name"
rclone copyto "/data/$name" "$OFFSITE_REMOTE/$name" --retries 3 --low-level-retries 10

local_size="$(wc -c < "$enc" | tr -d ' ')"
remote_size="$(rclone size --json "$OFFSITE_REMOTE/$name" | sed -n 's/.*"bytes":\([0-9]*\).*/\1/p')"
[ "$local_size" = "$remote_size" ] || die "remote size $remote_size != local $local_size for $name"
log "offsite upload ok: $name ($local_size bytes)"

rclone delete "$OFFSITE_REMOTE" --min-age "${OFFSITE_RETENTION_DAYS}d" --include 'mylive-*.dump.gpg'
log "offsite kept: $(rclone lsf "$OFFSITE_REMOTE" --include 'mylive-*.dump.gpg' | wc -l | tr -d ' ') copies"
