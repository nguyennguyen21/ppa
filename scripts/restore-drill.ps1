# Dien tap restore an toan: restore file backup vao MOT database nhap
# (mac dinh code_plagiarism_db_restore_drill), khong bao gio ghi de database
# chinh.
#
# Vi du:
#   .\scripts\restore-drill.ps1 -BackupFile backups\code_plagiarism_db_20260101_020000.sql
#   .\scripts\restore-drill.ps1 -BackupFile backups\... -DrillDatabase code_plagiarism_db_restore_drill
#
# Script se:
#   1. Tao database nhap (neu chua co).
#   2. Restore dump vao database nhap.
#   3. Dem so bang va mot vai bang quan trong.
#   4. In ket qua de ghi vao runbook.
#
# Khong tu dong xoa database nhap de nguoi van hanh co the kiem tra.

[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile,
    [string]$DrillDatabase = "code_plagiarism_db_restore_drill",
    [string]$User = "root",
    [string]$HostName = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Mysql = "mysql"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $BackupFile)) {
    throw "Backup file not found: $BackupFile"
}
if ($DrillDatabase -eq "code_plagiarism_db" -or $DrillDatabase -eq "code_plagiarism_db_test") {
    throw "Refusing to restore into '$DrillDatabase'. Use a scratch database name."
}

$sha = (Get-FileHash -LiteralPath $BackupFile -Algorithm SHA256).Hash
Write-Host "Restore drill source: $BackupFile"
Write-Host "sha256: $sha"
Write-Host "Target drill database: $DrillDatabase (will be recreated)"

$createSql = "DROP DATABASE IF EXISTS ``$DrillDatabase``; CREATE DATABASE ``$DrillDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
& $Mysql --host=$HostName --port=$Port --user=$User -e $createSql
if ($LASTEXITCODE -ne 0) { throw "Cannot create drill database" }

Write-Host "Restoring ..."
& $Mysql --host=$HostName --port=$Port --user=$User $DrillDatabase --binary-mode=1 -e "SOURCE $($BackupFile -replace '\\','/');"
if ($LASTEXITCODE -ne 0) { throw "Restore failed" }

Write-Host "Verifying ..."
$verifySql = @"
SELECT COUNT(*) AS table_count
FROM information_schema.tables
WHERE table_schema = '$DrillDatabase';

SELECT 'code_snippets' AS table_name, COUNT(*) AS row_count FROM ``$DrillDatabase``.code_snippets
UNION ALL
SELECT 'actor', COUNT(*) FROM ``$DrillDatabase``.actor
UNION ALL
SELECT 'similarity_results', COUNT(*) FROM ``$DrillDatabase``.similarity_results;
"@
& $Mysql --host=$HostName --port=$Port --user=$User -e $verifySql
if ($LASTEXITCODE -ne 0) { throw "Verification queries failed" }

Write-Host "Restore drill finished. Ghi ket qua vao docs/runbooks/backup-restore.md."
Write-Host "Don dep khi da kiem tra xong: DROP DATABASE ``$DrillDatabase``;"
