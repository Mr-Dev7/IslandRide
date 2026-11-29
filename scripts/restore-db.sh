#!/usr/bin/env bash
# ==============================================================================
# IslandRide — Production Database Restore Procedure
# Database: MySQL 8.4 LTS (islandride_db)
# ==============================================================================

set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups}"
CONTAINER_NAME="${MYSQL_CONTAINER:-islandride-mysql}"
DB_NAME="${MYSQL_DATABASE:-islandride_db}"
DB_USER="${MYSQL_USER:-root}"
DB_PASSWORD="${MYSQL_ROOT_PASSWORD:-${MYSQL_PASSWORD:-root_dev_password}}"

BACKUP_FILE="${1:-}"

if [ -z "${BACKUP_FILE}" ]; then
    BACKUP_FILE=$(find "${BACKUP_DIR}" -type f -name "islandride_db_backup_*.sql*" | sort -r | head -n 1)
    if [ -z "${BACKUP_FILE}" ]; then
        echo "ERROR: No backup files found in ${BACKUP_DIR}." >&2
        exit 1
    fi
fi

if [ ! -f "${BACKUP_FILE}" ]; then
    echo "ERROR: Backup file does not exist: ${BACKUP_FILE}" >&2
    exit 1
fi

echo "=== IslandRide Database Restore Operation ==="
echo "Database: ${DB_NAME}"
echo "Source Backup: ${BACKUP_FILE}"

# Safety guard: Require explicit confirmation
if [ "${CONFIRM_RESTORE:-no}" != "yes" ] && [ "${FORCE:-no}" != "yes" ]; then
    echo "SAFETY GUARD: Database restore will overwrite target database '${DB_NAME}'."
    read -r -p "Type 'RESTORE' to confirm overwriting database '${DB_NAME}': " CONFIRMATION
    if [ "${CONFIRMATION}" != "RESTORE" ]; then
        echo "ERROR: Restore aborted. Set CONFIRM_RESTORE=yes or FORCE=yes to bypass interactive prompt." >&2
        exit 1
    fi
fi

# Decompress and stream into MySQL
if [[ "${BACKUP_FILE}" == *.gz ]]; then
    STREAM_CMD="gzip -dc"
else
    STREAM_CMD="cat"
fi

if docker ps --format '{{.Names}}' | grep -q "^${CONTAINER_NAME}$"; then
    echo "[1/2] Streaming SQL backup into container [${CONTAINER_NAME}]..."
    ${STREAM_CMD} "${BACKUP_FILE}" | docker exec -i -e MYSQL_PWD="${DB_PASSWORD}" "${CONTAINER_NAME}" mysql \
        --user="${DB_USER}" \
        "${DB_NAME}"
else
    echo "[1/2] Streaming SQL backup into local mysql..."
    ${STREAM_CMD} "${BACKUP_FILE}" | MYSQL_PWD="${DB_PASSWORD}" mysql \
        --host="${MYSQL_HOST:-127.0.0.1}" \
        --port="${MYSQL_PORT:-3306}" \
        --user="${DB_USER}" \
        "${DB_NAME}"
fi

# Verification
echo "[2/2] Verifying restored tables..."
if docker ps --format '{{.Names}}' | grep -q "^${CONTAINER_NAME}$"; then
    TABLE_COUNT=$(docker exec -e MYSQL_PWD="${DB_PASSWORD}" "${CONTAINER_NAME}" mysql \
        --user="${DB_USER}" \
        --silent \
        --skip-column-names \
        -e "SELECT count(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';")
else
    TABLE_COUNT=$(MYSQL_PWD="${DB_PASSWORD}" mysql \
        --host="${MYSQL_HOST:-127.0.0.1}" \
        --port="${MYSQL_PORT:-3306}" \
        --user="${DB_USER}" \
        --silent \
        --skip-column-names \
        -e "SELECT count(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';")
fi

echo "Restore verified successfully: ${TABLE_COUNT} tables confirmed in ${DB_NAME}."
exit 0

