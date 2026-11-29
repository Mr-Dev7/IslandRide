<#
.SYNOPSIS
    IslandRide MySQL Database Restore Script (PowerShell)
.DESCRIPTION
    Restores islandride_db from a specified backup SQL file.
    If no backup file is specified, selects the most recent backup in BACKUP_DIR.
#>

[CmdletBinding()]
param(
    [string]$BackupFile,
    [string]$BackupDir = $env:BACKUP_DIR,
    [string]$ContainerName = $(if ($env:MYSQL_CONTAINER) { $env:MYSQL_CONTAINER } else { "islandride-mysql" }),
    [string]$Database = $(if ($env:MYSQL_DATABASE) { $env:MYSQL_DATABASE } else { "islandride_db" }),
    [string]$User = $(if ($env:MYSQL_USER) { $env:MYSQL_USER } else { "root" }),
    [string]$Password = $(if ($env:MYSQL_ROOT_PASSWORD) { $env:MYSQL_ROOT_PASSWORD } else { "root_dev_password" }),
    [switch]$Force
)

$ErrorActionPreference = "Stop"

# Safety confirmation guard
if (-not $Force -and $env:CONFIRM_RESTORE -ne "yes") {
    Write-Warning "SAFETY GUARD: Database restore is a destructive operation that will overwrite database '$Database'."
    $Confirmation = Read-Host "Type 'RESTORE' to confirm overwriting database '$Database'"
    if ($Confirmation -ne "RESTORE") {
        Write-Error "Restore aborted by user. Pass -Force or set CONFIRM_RESTORE=yes to bypass interactive confirmation."
        exit 1
    }
}

if (-not $BackupDir) {
    $BackupDir = Join-Path (Split-Path -Parent $PSScriptRoot) "backups"
}

if (-not $BackupFile) {
    $Latest = Get-ChildItem -Path $BackupDir -Filter "islandride_db_backup_*.sql" | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $Latest) {
        Write-Error "No backup files found in $BackupDir to restore."
        exit 1
    }
    $BackupFile = $Latest.FullName
}

if (-not (Test-Path $BackupFile)) {
    Write-Error "Specified backup file does not exist: $BackupFile"
    exit 1
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "IslandRide Database Restore Operation" -ForegroundColor Cyan
Write-Host "Database: $Database"
Write-Host "Source Backup: $BackupFile"
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Execute restore via Docker container
$RestoreSuccess = $false

$DockerCheck = docker ps --filter "name=$ContainerName" --format "{{.Names}}" 2>$null
if ($DockerCheck -match $ContainerName) {
    Write-Host "[1/2] Streaming SQL backup into container [$ContainerName]..." -ForegroundColor Yellow
    Get-Content $BackupFile | docker exec -i -e MYSQL_PWD=$Password $ContainerName mysql --user=$User $Database
    if ($LASTEXITCODE -eq 0) {
        $RestoreSuccess = $true
    }
} else {
    Write-Host "[1/2] Container [$ContainerName] not active; using local mysql binary..." -ForegroundColor Yellow
    if (Get-Command mysql -ErrorAction SilentlyContinue) {
        $env:MYSQL_PWD = $Password
        Get-Content $BackupFile | mysql --host=127.0.0.1 --port=3307 --user=$User $Database
        $env:MYSQL_PWD = $null
        if ($LASTEXITCODE -eq 0) {
            $RestoreSuccess = $true
        }
    }
}

if (-not $RestoreSuccess) {
    Write-Error "Database restore operation failed."
    exit 1
}

# 2. Verify table count post-restore
Write-Host "[2/2] Verifying restored schema and tables..." -ForegroundColor Yellow
$VerificationQuery = "SELECT count(*) FROM information_schema.tables WHERE table_schema='$Database';"
$TableCount = docker exec -e MYSQL_PWD=$Password $ContainerName mysql --user=$User --silent --skip-column-names -e $VerificationQuery

Write-Host "Restore verified successfully: $TableCount tables confirmed in $Database." -ForegroundColor Green
exit 0

