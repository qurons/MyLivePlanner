#!/bin/sh
# Builds the Alertmanager config from env at start, so the token and chat id stay out of git.
set -eu
: "${TELEGRAM_BOT_TOKEN:?set TELEGRAM_BOT_TOKEN in /opt/mylive/.env}"
: "${TELEGRAM_CHAT_ID:?set TELEGRAM_CHAT_ID in /opt/mylive/.env}"
case "$TELEGRAM_CHAT_ID" in
  ''|*[!0-9-]*) echo "TELEGRAM_CHAT_ID must be a number" >&2; exit 1 ;;
esac
umask 077
printf '%s' "$TELEGRAM_BOT_TOKEN" > /tmp/telegram_bot_token
sed "s|__TELEGRAM_CHAT_ID__|$TELEGRAM_CHAT_ID|" /etc/alertmanager/alertmanager.yml.tmpl > /tmp/alertmanager.yml
unset TELEGRAM_BOT_TOKEN
exec /bin/alertmanager \
  --config.file=/tmp/alertmanager.yml \
  --storage.path=/alertmanager \
  --cluster.listen-address=
