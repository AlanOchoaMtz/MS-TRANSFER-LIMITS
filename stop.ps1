# Stops what start.ps1 started (UI, API, PostgreSQL, Jaeger) and removes the containers and network.
# The next start recreates the database with fresh demo data.
# Run:   powershell -ExecutionPolicy Bypass -File .\stop.ps1   (any folder, whatever ports were used)
$ErrorActionPreference = 'Continue'
Set-Location -Path $PSScriptRoot

function Stop-WithError([string]$Message) {
  Write-Host "ERROR: $Message" -ForegroundColor Red
  exit 1
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  Stop-WithError 'Docker is not installed.'
}
docker info 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
  Stop-WithError 'Docker is not running, so nothing is running either.'
}

if (-not (docker compose ps -q)) {
  Write-Host 'MS-TRANSFER-LIMITS is not running.'
  exit 0
}

Write-Host 'Stopping MS-TRANSFER-LIMITS...'
docker compose down
if ($LASTEXITCODE -ne 0) { Stop-WithError 'docker compose down failed (see output above).' }
Write-Host 'Stopped. Start again with: powershell -ExecutionPolicy Bypass -File .\start.ps1' -ForegroundColor Green
