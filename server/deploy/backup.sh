#!/bin/sh
# Daily database backup. Add to crontab:  0 3 * * * /home/plantdoc/plant-doctor/server/deploy/backup.sh
# Keeps the last 14 backups.
set -eu
cd "$(dirname "$0")/.."
mkdir -p backups
docker compose exec -T db pg_dump -U plantdoc plantdoc | gzip > "backups/plantdoc-$(date +%F).sql.gz"
ls -1t backups/plantdoc-*.sql.gz | tail -n +15 | xargs -r rm --
