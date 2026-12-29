$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $PSScriptRoot
Set-Location $RootDir

# Load .env variables for status checks
$envMap = @{}
if (Test-Path ".env") {
    Get-Content ".env" | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
            $envMap[$matches[1].Trim()] = $matches[2].Trim()
        }
    }
}

Write-Host "=== Docker Compose Infrastructure Status ==="
docker compose --profile infra ps

Write-Host "`n=== PostgreSQL Databases ==="
$pgUser = $envMap["POSTGRES_SUPERUSER"]
docker exec ecommerce-postgres psql -U $pgUser -d postgres -c "SELECT datname FROM pg_database WHERE datistemplate = false ORDER BY datname;"

Write-Host "`n=== Redis Ping ==="
$redisPass = $envMap["REDIS_PASSWORD"]
docker exec ecommerce-redis redis-cli -a $redisPass --no-auth-warning ping

Write-Host "`n=== RabbitMQ Exchanges ==="
docker exec ecommerce-rabbitmq rabbitmqctl list_exchanges name type durable

Write-Host "`n=== RabbitMQ Management UI ==="
try {
    $rmqResp = Invoke-WebRequest -Uri "http://localhost:15672" -UseBasicParsing -TimeoutSec 5
    Write-Host "HTTP $($rmqResp.StatusCode) OK (http://localhost:15672)"
} catch {
    Write-Warning "RabbitMQ Management UI not reachable on http://localhost:15672"
}

Write-Host "`n=== Mailpit Info ==="
try {
    $resp = Invoke-RestMethod -Uri "http://localhost:8025/api/v1/info" -TimeoutSec 5
    Write-Host "Mailpit v$($resp.Version) OK (http://localhost:8025)"
} catch {
    Write-Warning "Mailpit dashboard not reachable on http://localhost:8025"
}
