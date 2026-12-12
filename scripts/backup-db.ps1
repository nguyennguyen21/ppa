# Backup MySQL database ra file .sql co timestamp.
#
# Vi du:
#   .\scripts\backup-db.ps1 -Database code_plagiarism_db -User root
#   $env:MYSQL_PWD = "..." ; .\scripts\backup-db.ps1 -Database code_plagiarism_db_test
#
# Khong ghi mat khau vao file/log. Uu tien bien moi truong MYSQL_PWD hoac
# nhap mat khau khi mysqldump hoi.

[CmdletBinding()]
param(
    [string]$Database = "code_plagiarism_db",
    [string]$User = "root",
    [string]$HostName = "127.0.0.1",
    [int]$Port = 3306,
    [string]$BackupDir = "backups",
    [string]$Mysqldump = "mysqldump"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $BackupDir)) {
    New-Item -ItemType Directory -Path $BackupDir | Out-Null
}

$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$target = Join-Path $BackupDir "${Database}_${stamp}.sql"

Write-Host "Backing up '$Database' to '$target' ..."
& $Mysqldump --host=$HostName --port=$Port --user=$User `
    --single-transaction --quick --routines --triggers --events `
    --databases $Database --result-file=$target

if ($LASTEXITCODE -ne 0) {
    throw "mysqldump failed with exit code $LASTEXITCODE"
}

$file = Get-Item -LiteralPath $target
if ($file.Length -le 0) {
    throw "Backup file is empty: $target"
}

$sha = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
Write-Host ("Backup OK: {0} ({1:N0} bytes, sha256={2})" -f $target, $file.Length, $sha)

# Ghi manifest de buoc restore-drill doi chieu.
$manifest = [ordered]@{
    database  = $Database
    createdAt = (Get-Date).ToString("o")
    file      = $target
    bytes     = $file.Length
    sha256    = $sha
}
$manifestPath = Join-Path $BackupDir "latest-backup.json"
$manifest | ConvertTo-Json | Set-Content -LiteralPath $manifestPath -Encoding UTF8
Write-Host "Manifest: $manifestPath"
