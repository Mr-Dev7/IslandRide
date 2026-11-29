#!/usr/bin/env bash
# ==============================================================================
# IslandRide — Production Database Backup Procedure
# Database: MySQL 8.4 LTS (islandride_db)
# ==============================================================================

set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-7}"
CONTAINER_NAME="${MYSQL_CONTAINER:-islandride-mysql}"
DB_NAME="${MYSQL_DATABASE:-islandride_db}"
DB_USER="${MYSQL_USER:-root}"
DB_PASSWORD="${MYSQL_ROOT_PASSWORD:-${MYSQL_PASSWORD:-root_dev_password}}"

mkdir -p "${BACKUP_DIR}"

TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILE="${BACKUP_DIR}/islandride_db_backup_${TIMESTAMP}.sql.gz"

echo "=== IslandRide Database Backup Operation ==="
echo "Database: ${DB_NAME}"
echo "Destination: ${BACKUP_FILE}"
echo "Timestamp: ${TIMESTAMP}"

# Execute mysqldump with single-transaction consistency and gzip compression
if docker ps --format '{{.Names}}' | grep -q "^${CONTAINER_NAME}$"; then
    echo "[1/3] Executing consistent mysqldump via container [${CONTAINER_NAME}]..."
    docker exec -e MYSQL_PWD="${DB_PASSWORD}" "${CONTAINER_NAME}" mysqldump \
        --user="${DB_USER}" \
        --single-transaction \
        --quick \
        --routines \
        --triggers \
        --set-gtid-purged=OFF \
        "${DB_NAME}" | gzip -c > "${BACKUP_FILE}"
else
    echo "[1/3] Container not found; executing local mysqldump..."
    MYSQL_PWD="${DB_PASSWORD}" mysqldump \
        --host="${MYSQL_HOST:-127.0.0.1}" \
        --port="${MYSQL_PORT:-3306}" \
        --user="${DB_USER}" \
        --single-transaction \
        --quick \
        --routines \
        --triggers \
        --set-gtid-purged=OFF \
        "${DB_NAME}" | gzip -c > "${BACKUP_FILE}"
fi

# Verify backup size
BACKUP_SIZE=$(stat -c%s "${BACKUP_FILE}" 2>/dev/null || stat -f%z "${BACKUP_FILE}" 2>/dev/null || wc -c < "${BACKUP_FILE}")
if [ "${BACKUP_SIZE}" -lt 512 ]; then
    echo "ERROR: Backup file generated is invalid or too small (${BACKUP_SIZE} bytes)." >&2
    exit 1
fi
echo "[2/3] Backup file verified (${BACKUP_SIZE} bytes)."

# Retention pruning
echo "[3/3] Pruning backups older than ${RETENTION_DAYS} days..."
find "${BACKUP_DIR}" -type f -name "islandride_db_backup_*.sql.gz" -mtime +"${RETENTION_DAYS}" -delete

echo "Backup completed successfully: ${BACKUP_FILE}"
exit 0

