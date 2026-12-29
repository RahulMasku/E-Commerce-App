$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $PSScriptRoot
Set-Location $RootDir

Write-Host "Stopping infrastructure containers (preserving all named volumes)..."
docker compose --profile infra stop
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Infrastructure containers stopped."
