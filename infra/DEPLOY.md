# Deploying to the VPS

Production runs on a shared OVHcloud VPS as its own Docker Compose project, `mylive`.
Other projects on the same host (microide, fizika, portainer) must not be touched.

| What | Where |
|---|---|
| Public URL | https://planner.mosin.uz |
| App checkout | `/opt/mylive/app` (clone of this repo) |
| Secrets | `/opt/mylive/.env` (mode 600, never committed) |
| Compose file | `infra/docker-compose.prod.yml` |
| Containers | `mylive-postgres`, `mylive-redis`, `mylive-backend`, `mylive-admin` |
| TLS / routing | The existing microide Caddy (`/opt/microide/infra/Caddyfile`) has a `planner.mosin.uz` block that proxies to `mylive-admin:80`. Only `mylive-admin` joins the shared `infra_microide_internal` network. |

## Deploy the latest `main`

```bash
ssh mlp-vps 'cd /opt/mylive/app && git pull --ff-only && cd infra && sudo docker compose -f docker-compose.prod.yml --env-file /opt/mylive/.env up -d --build'
```

## Check

```bash
ssh mlp-vps 'sudo docker ps --filter name=mylive'
curl -sS -o /dev/null -w "%{http_code}\n" https://planner.mosin.uz/
```

## Secrets in `/opt/mylive/.env`

`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `JWT_SECRET`, `JOURNAL_ENC_KEY`, `ANTHROPIC_API_KEY` (optional; AI is disabled without it), `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` (first Super Admin, 12+ characters), `GOOGLE_CLIENT_IDS` (comma-separated OAuth client IDs; Google sign-in answers 503 without them), `ADMIN_JWT_SECRET` (32+ bytes, different from `JWT_SECRET`; signs admin sessions, which live in an httpOnly cookie). Admins must enroll TOTP on first sign-in; `ADMIN_REQUIRE_MFA=false` turns that off and is meant only for emergencies. The backend refuses to start if `JWT_SECRET` is shorter than 32 bytes or any secret is a public dev value. Google Play billing (all optional; purchase verification answers 503 until set): `GOOGLE_PLAY_PACKAGE_NAME`, `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_BASE64` (base64 of a service account key with Play Console access to subscriptions), `GOOGLE_PLAY_NOTIFICATION_TOKEN` (random value; the Pub/Sub push URL is `https://planner.mosin.uz/api/v1/billing/webhooks/google-play?token=<value>`). Play product ids must equal plan codes case-insensitively (`premium_monthly`, `premium_yearly`). Push notifications (optional; jobs wait in `notification_jobs` until set): `FCM_SERVICE_ACCOUNT_JSON_BASE64` (base64, one line, of a Firebase service account key from Project settings → Service accounts). Jobs older than 24 hours are dropped instead of sent. Monitoring: `GRAFANA_ADMIN_PASSWORD` (required; Grafana login `admin` at https://planner.mosin.uz/grafana/). Prometheus scrapes the backend's management port 8081, which is never published; it keeps 15 days (2 GB max). The "My Live Planner — overview" dashboard is provisioned from `infra/monitoring/grafana/dashboards/`. After a `git pull` that changes `admin/nginx.prod.conf`, run `up -d --force-recreate --no-deps admin`: the file is bind-mounted, and the running container keeps the old copy.

Names only here; values live on the VPS.

## Caddy note

The microide Caddy container bind-mounts a single file, and the host file has since been replaced, so the container still sees an older copy. Its live config was therefore reloaded from `/tmp/Caddyfile.live` inside the container: the running config plus only the `planner.mosin.uz` block. The host file also contains the same block, so it stays in place when microide restarts Caddy. Do not reload Caddy from the host file without the microide owner's OK: it carries an unapplied microide change.
