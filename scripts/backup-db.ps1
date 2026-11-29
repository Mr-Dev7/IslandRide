<#
.SYNOPSIS
    IslandRide MySQL Database Backup Script (PowerShell)
.DESCRIPTION
    Creates a consistent, timestamped mysqldump backup of islandride_db.
    Supports local Docker container execution or direct MySQL host connection.
    Prunes backups older than RETENTION_DAYS (default: 7 days).
#>

[CmdletBinding()]
param(
    [string]$BackupDir = $env:BACKUP_DIR,
    [int]$RetentionDays = $(if ($env:RETENTION_DAYS) { [int]$env:RETENTION_DAYS } else { 7 }),
    [string]$ContainerName = $(if ($env:MYSQL_CONTAINER) { $env:MYSQL_CONTAINER } else { "islandride-mysql" }),
    [string]$Database = $(if ($env:MYSQL_DATABASE) { $env:MYSQL_DATABASE } else { "islandride_db" }),
    [string]$User = $(if ($env:MYSQL_USER) { $env:MYSQL_USER } else { "root" }),
    [string]$Password = $(if ($env:MYSQL_ROOT_PASSWORD) { $env:MYSQL_ROOT_PASSWORD } else { "root_dev_password" })
)

$ErrorActionPreference = "Stop"

if (-not $BackupDir) {
    $BackupDir = Join-Path (Split-Path -Parent $PSScriptRoot) "backups"
}

if (-not (Test-Path $BackupDir)) {
    New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
}

$Timestamp = (Get-Date).ToString("yyyyMMdd_HHmmss")
$BackupFileName = "islandride_db_backup_${Timestamp}.sql"
$BackupFilePath = Join-Path $BackupDir $BackupFileName

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "IslandRide Database Backup Operation" -ForegroundColor Cyan
Write-Host "Database: $Database"
Write-Host "Destination: $BackupFilePath"
Write-Host "Timestamp: $Timestamp"
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Execute dump via Docker container (preferred in local/compose dev)
$DumpSuccess = $false

$DockerCheck = docker ps --filter "name=$ContainerName" --format "{{.Names}}" 2>$null
if ($DockerCheck -match $ContainerName) {
    Write-Host "[1/3] Executing consistent mysqldump inside container [$ContainerName]..." -ForegroundColor Yellow
    docker exec -e MYSQL_PWD=$Password $ContainerName mysqldump `
        --user=$User `
        --single-transaction `
        --quick `
        --routines `
        --triggers `
        --set-gtid-purged=OFF `
        $Database > $BackupFilePath

    if ($LASTEXITCODE -eq 0 -and (Test-Path $BackupFilePath) -and ((Get-Item $BackupFilePath).Length -gt 1024)) {
        $DumpSuccess = $true
    }
} else {
    Write-Host "[1/3] Container [$ContainerName] not active; checking local mysqldump binary..." -ForegroundColor Yellow
    if (Get-Command mysqldump -ErrorAction SilentlyContinue) {
        $env:MYSQL_PWD = $Password
        mysqldump --host=127.0.0.1 --port=3307 --user=$User --single-transaction --quick --routines --triggers --set-gtid-purged=OFF $Database > $BackupFilePath
        $env:MYSQL_PWD = $null
        if ($LASTEXITCODE -eq 0 -and (Test-Path $BackupFilePath) -and ((Get-Item $BackupFilePath).Length -gt 1024)) {
            $DumpSuccess = $true
        }
    }
}

if (-not $DumpSuccess) {
    Write-Error "Backup failed: mysqldump exited with an error or generated an empty file."
    exit 1
}

$BackupSizeBytes = (Get-Item $BackupFilePath).Length
Write-Host "[2/3] Backup verified successfully ($BackupSizeBytes bytes)." -ForegroundColor Green

# 2. Prune old backups per retention policy
Write-Host "[3/3] Pruning backups older than $RetentionDays days..." -ForegroundColor Yellow
$CutoffDate = (Get-Date).AddDays(-$RetentionDays)
$OldBackups = Get-ChildItem -Path $BackupDir -Filter "islandride_db_backup_*.sql" | Where-Object { $_.LastWriteTime -lt $CutoffDate }
foreach ($Old in $OldBackups) {
    Remove-Item $Old.FullName -Force
    Write-Host "Pruned expired backup: $($Old.Name)" -ForegroundColor DarkGray
}

Write-Host "Backup completed successfully: $BackupFilePath" -ForegroundColor Green
exit 0

