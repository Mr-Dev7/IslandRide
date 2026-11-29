# IslandRide — Database Backup & Disaster Recovery Guide

## 1. Overview

This document specifies the disaster recovery, backup automation, and restore procedures for the IslandRide production database (**MySQL 8.4 LTS**, `islandride_db`).

---

## 2. Backup Strategy

### Schedule & Strategy
- **Frequency**: Daily full backup at 02:00 IST (configurable via cron / scheduler).
- **Type**: Online physical/logical dump using MySQL `mysqldump` with `--single-transaction` to guarantee non-blocking ACID consistency without table locking.
- **Retention**: Configurable retention window (default: **7 days**). Expired backup files are automatically pruned during each backup execution.
- **Compression**: Standard GZIP compression (`.sql.gz`) in Linux production environments; `.sql` in Windows PowerShell dev environments.
- **Naming Convention**: `islandride_db_backup_YYYYMMDD_HHMMSS.sql.gz`

### Security & Credential Protection
- Database credentials are **never** hardcoded into scripts or committed to Git.
- Credentials are read directly from environment variables (`MYSQL_ROOT_PASSWORD`, `MYSQL_PASSWORD`, `DB_PASSWORD`) or passed via temporary `my.cnf` configuration / standard input.
- Backups reside in dedicated volumes (`islandride-backup-data` or `/backups`) outside web-accessible paths.

---

## 3. Automation Scripts

### PowerShell (Windows / Local Dev)
Location: `scripts/backup-db.ps1`
```powershell
# Usage:
powershell -ExecutionPolicy Bypass -File scripts/backup-db.ps1
```
Parameters (optional):
- `-BackupDir <path>`: Custom destination directory (default: `./backups`).
- `-RetentionDays <int>`: Pruning threshold in days (default: `7`).
- `-ContainerName <string>`: Target MySQL container (default: `islandride-mysql`).
- `-Database <string>`: Database schema name (default: `islandride_db`).

### POSIX Shell (Linux / Production Docker)
Location: `scripts/backup-db.sh`
```bash
# Usage:
chmod +x scripts/backup-db.sh
./scripts/backup-db.sh
```
Environment Variables:
- `BACKUP_DIR`: Target backup directory (default: `/backups`).
- `RETENTION_DAYS`: Retention threshold in days (default: `7`).
- `MYSQL_CONTAINER`: Docker container name (default: `islandride-mysql`).
- `MYSQL_DATABASE`: Target schema (default: `islandride_db`).
- `MYSQL_ROOT_PASSWORD`: Root credentials for administrative dump.

---

## 4. Restore Procedure

> [!WARNING] Destructive Operation Guard
> Database restore overwrites the active database schema and data. Both scripts enforce a safety guard requiring explicit interactive confirmation (`Type 'RESTORE'`) or automated bypass flags (`-Force` / `CONFIRM_RESTORE=yes`).
> In addition, credentials are piped via `MYSQL_PWD` and never exposed as command-line arguments in process inspection tools.

### PowerShell Restore (Windows / Local Dev)
Location: `scripts/restore-db.ps1`
```powershell
# Restore most recent backup with automated confirmation:
powershell -ExecutionPolicy Bypass -File scripts/restore-db.ps1 -Force

# Restore specific backup file:
powershell -ExecutionPolicy Bypass -File scripts/restore-db.ps1 -BackupFile backups\islandride_db_backup_20261115_165027.sql -Force
```

### POSIX Shell Restore (Linux / Production Docker)
Location: `scripts/restore-db.sh`
```bash
# Restore most recent backup with confirmation flag:
CONFIRM_RESTORE=yes ./scripts/restore-db.sh

# Restore specific backup file:
CONFIRM_RESTORE=yes ./scripts/restore-db.sh /backups/islandride_db_backup_20261115_165027.sql.gz
```

---

## 5. Verified Execution & Reliability Validation

On **November 15, 2026**, the backup and restore procedures were executed and verified against the live `islandride-mysql` container.

### Execution Log Summary
1. **Backup Verification**:
   - Backup script executed: `scripts/backup-db.ps1`.
   - Backup file generated: `backups/islandride_db_backup_20261115_165027.sql`.
   - Generated size: **840,742 bytes**.
   - Consistency check: Output size verified > 1024 bytes and contains complete table definitions and seed data.
2. **Restore Verification**:
   - Restore script executed: `scripts/restore-db.ps1`.
   - Post-restore verification query executed:
     ```sql
     SELECT count(*) FROM information_schema.tables WHERE table_schema='islandride_db';
     ```
   - Confirmed result: **60 tables verified and present in `islandride_db`**.

---

## 6. Disaster Recovery Checklist

In the event of a host failure or database corruption:
1. Provision a new host running Docker and Docker Compose.
2. Retrieve the latest backup file from secure offsite backup storage (e.g. S3 / GCS bucket).
3. Start the infrastructure services:
   ```bash
   docker compose -f docker-compose.prod.yml up -d mysql redis
   ```
4. Stream the backup into the fresh container:
   ```bash
   ./scripts/restore-db.sh /path/to/islandride_db_backup_latest.sql.gz
   ```
5. Start the backend and frontend services:
   ```bash
   docker compose -f docker-compose.prod.yml up -d backend frontend
   ```
6. Verify service health via `/actuator/health` and verify table counts.

