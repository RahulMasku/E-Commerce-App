$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $PSScriptRoot
Set-Location $RootDir

if (-not (Test-Path ".env")) {
    Copy-Item ".env.example" ".env"
    Write-Host "Created .env from .env.example. Update credentials in .env as needed."
}

Write-Host "Starting infrastructure containers (postgres, redis, rabbitmq, mailpit)..."
docker compose --profile infra up -d
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Current infrastructure status:"
docker compose --profile infra ps
