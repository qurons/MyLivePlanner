# Database backups

| Script | What it does |
|---|---|
| `backup.sh [label]` | `pg_dump` (custom format) of the live DB into `/opt/mylive/backups/mylive-<label>-<UTC>.dump`, mode 600; checks the dump with `pg_restore --list`; then deletes dumps older than 7 days. Rotation only runs after a good dump. |
| `verify-restore.sh [dump]` | Restores a dump (default: newest) into a throwaway container with no network, from the same image as `mylive-postgres`, and compares tables and row counts with live. Production is only read. |
| `restore.sh <dump>` | **Replaces production data.** Asks for the DB name, runs `verify-restore.sh`, takes a `prerestore` backup, stops the backend, restores in one transaction, starts the backend. |
| `crontab.txt` | The cron line installed for the `ubuntu` user on the VPS. |

Settings (environment overrides): `PG_CONTAINER` (`mylive-postgres`), `BACKEND_CONTAINER` (`mylive-backend`), `BACKUP_DIR` (`/opt/mylive/backups`), `RETENTION_DAYS` (7), `DOCKER` (`docker`, else `sudo -n docker`). Credentials never leave the container: the scripts use its own `POSTGRES_USER` and `POSTGRES_DB`.

Notes:
- `restore.sh` uses `pg_restore --clean --if-exists`: objects in the dump are replaced; tables that exist only in the live DB (from newer migrations) stay.
- Backups live on the same disk as the database. They protect against bad migrations, bugs and mistakes, not against losing the VPS. An off-site copy is still to do.
