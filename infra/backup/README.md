# Database backups

| Script | What it does |
|---|---|
| `backup.sh [label]` | `pg_dump` (custom format) of the live DB into `/opt/mylive/backups/mylive-<label>-<UTC>.dump`, mode 600; checks the dump with `pg_restore --list`; then deletes dumps older than 7 days. Rotation only runs after a good dump. |
| `verify-restore.sh [dump]` | Restores a dump (default: newest) into a throwaway container with no network, from the same image as `mylive-postgres`, and compares tables and row counts with live. Production is only read. |
| `restore.sh <dump>` | **Replaces production data.** Asks for the DB name, runs `verify-restore.sh`, takes a `prerestore` backup, stops the backend, restores in one transaction, starts the backend. |
| `offsite.sh` | Encrypts the newest dump with the backup **public** key (gpg) and uploads it to Google Drive (`gdrive:MyLivePlanner-backups`) with rclone in Docker; checks the remote size; deletes remote copies older than 30 days only after a good upload. Log: `/opt/mylive/backups/offsite.log`. |
| `crontab.txt` | The cron line installed for the `ubuntu` user on the VPS. |

Settings (environment overrides): `PG_CONTAINER` (`mylive-postgres`), `BACKEND_CONTAINER` (`mylive-backend`), `BACKUP_DIR` (`/opt/mylive/backups`), `RETENTION_DAYS` (7), `DOCKER` (`docker`, else `sudo -n docker`). Credentials never leave the container: the scripts use its own `POSTGRES_USER` and `POSTGRES_DB`.

Notes:
- `restore.sh` uses `pg_restore --clean --if-exists`: objects in the dump are replaced; tables that exist only in the live DB (from newer migrations) stay.
- Local dumps live on the same disk as the database; `offsite.sh` keeps an encrypted copy on Google Drive for losing the VPS.

## Off-site copy (Google Drive)

Everything lives in `/opt/mylive/offsite/` (mode 700): `rclone.conf` (Drive token, `drive.file` scope, so rclone only sees files it created), `gnupg/` (public key only) and `recipient` (key fingerprint).
The private key is **not** on the VPS: the owner keeps `mlp-backup-private.asc` offline. Without it no copy can be restored.

Restore from Drive on any machine with gpg and rclone:

```
rclone copy gdrive:MyLivePlanner-backups/<file>.dump.gpg .
gpg --import mlp-backup-private.asc
gpg --output <file>.dump --decrypt <file>.dump.gpg
infra/backup/verify-restore.sh <file>.dump   # then restore.sh if needed
```

