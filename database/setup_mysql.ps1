# =============================================================================
# AeroGuard — Windows PowerShell MySQL Setup Helper
# Creates aeroguard_db, applies schema.sql + seed.sql, and generates .env
# Usage (from aeroguard folder):
#   powershell -ExecutionPolicy Bypass -File database\setup_mysql.ps1
# =============================================================================

param(
    [string]$MySqlHost = "localhost",
    [int]$MySqlPort = 3306,
    [string]$MySqlUser = "root"
)

Write-Host "=== AeroGuard MySQL Database Setup (aeroguard_db) ===" -ForegroundColor Cyan

$mysqlCmd = Get-Command mysql -ErrorAction SilentlyContinue
if (-not $mysqlCmd) {
    Write-Host "ERROR: 'mysql' CLI not found on PATH." -ForegroundColor Red
    Write-Host "Add MySQL Server bin folder (e.g., C:\Program Files\MySQL\MySQL Server 8.0\bin) to PATH or run database\schema.sql and database\seed.sql in MySQL Workbench."
    exit 1
}

$secPass = Read-Host "Enter MySQL password for user '$MySqlUser'" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secPass)
$plainPass = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)

try {
    Write-Host "1/2 Applying database\schema.sql ..." -ForegroundColor Yellow
    Get-Content -Raw "database\schema.sql" | & mysql -h $MySqlHost -P $MySqlPort -u $MySqlUser "-p$plainPass"
    if ($LASTEXITCODE -ne 0) { throw "Failed executing schema.sql" }

    Write-Host "2/2 Applying database\seed.sql ..." -ForegroundColor Yellow
    Get-Content -Raw "database\seed.sql" | & mysql -h $MySqlHost -P $MySqlPort -u $MySqlUser "-p$plainPass"
    if ($LASTEXITCODE -ne 0) { throw "Failed executing seed.sql" }

    $jdbcUrl = "jdbc:mysql://${MySqlHost}:${MySqlPort}/aeroguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
    $envContent = @"
AEROGUARD_STORAGE_MODE=MYSQL
AEROGUARD_DEMO_DATA_DIR=aeroguard-data
AEROGUARD_DB_URL=$jdbcUrl
AEROGUARD_DB_USER=$MySqlUser
AEROGUARD_DB_PASSWORD=$plainPass
"@
    Set-Content -Path ".env" -Value $envContent -Encoding UTF8
    Write-Host "SUCCESS: aeroguard_db initialized and .env written (excluded from Git)." -ForegroundColor Green
    Write-Host "Run 'mvn javafx:run' to launch AeroGuard connected to MySQL." -ForegroundColor Cyan
}
finally {
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    $plainPass = $null
}
