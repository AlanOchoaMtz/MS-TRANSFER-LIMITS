# One-command start (Windows PowerShell 5.1+): checks Docker, builds and starts the UI, API,
# PostgreSQL and Jaeger, waits until the API is healthy, prints the URLs and opens the UI.
# Run:   powershell -ExecutionPolicy Bypass -File .\start.ps1 [-NoBrowser]
# Ports: $env:UI_PORT, $env:API_PORT, $env:JAEGER_PORT (or a .env file). Stop: docker compose down
param([switch]$NoBrowser)
$ErrorActionPreference = 'Continue'
Set-Location -Path $PSScriptRoot

function Stop-WithError([string]$Message) {
  Write-Host "ERROR: $Message" -ForegroundColor Red
  exit 1
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  Stop-WithError 'Docker is not installed. Install Docker Desktop: https://docs.docker.com/get-docker/'
}
docker info 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
  Stop-WithError 'Docker is installed but not running. Start Docker Desktop and retry.'
}
docker compose version 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
  Stop-WithError "Docker Compose v2 ('docker compose') is required. Update Docker Desktop."
}

Write-Host 'Building and starting... (the first run downloads images and dependencies: a few minutes)'
docker compose up --build -d
if ($LASTEXITCODE -ne 0) { Stop-WithError 'docker compose up failed (see output above).' }

Write-Host -NoNewline 'Waiting for the API to be healthy'
$status = ''
$deadline = (Get-Date).AddMinutes(5)
while ((Get-Date) -lt $deadline) {
  $id = docker compose ps -q app
  if ($id) { $status = docker inspect --format '{{.State.Health.Status}}' $id 2>$null }
  if ($status -eq 'healthy') { break }
  Write-Host -NoNewline '.'
  Start-Sleep -Seconds 3
}
Write-Host ''
if ($status -ne 'healthy') {
  docker compose logs --tail 40 app
  Stop-WithError 'The API did not become healthy within 5 minutes (logs above).'
}

function Get-HostPort([string]$Service, [int]$Port) {
  ((docker compose port $Service $Port) | Select-Object -First 1) -replace '.*:', ''
}
$ui = "http://localhost:$(Get-HostPort 'frontend' 8080)"
$api = "http://localhost:$(Get-HostPort 'app' 8080)"
$jaeger = "http://localhost:$(Get-HostPort 'jaeger' 16686)"

Write-Host ''
Write-Host 'MS-TRANSFER-LIMITS is running' -ForegroundColor Green
Write-Host "  Test UI     $ui"
Write-Host "  Swagger UI  $api/swagger-ui.html"
Write-Host "  Health      $api/actuator/health"
Write-Host "  Traces      $jaeger"
Write-Host 'Logs: docker compose logs -f     Stop: powershell -ExecutionPolicy Bypass -File .\stop.ps1'

if (-not $NoBrowser) { Start-Process $ui }
