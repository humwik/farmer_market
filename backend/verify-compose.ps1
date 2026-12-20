$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$EnvPath = Join-Path $ProjectRoot ".env"
$compose = Join-Path $PSScriptRoot "docker-compose.yml"

Write-Host "Compose path: $compose"
Write-Host ""
Write-Host "Expected markers:" -ForegroundColor Cyan
Get-Content $compose | Select-String -Pattern "FARMER_MARKET_COMPOSE_V1|mvn -f|spring-boot-maven-plugin|healthcheck|restart:"

Write-Host ""
Write-Host "Rendered services:" -ForegroundColor Cyan
docker compose --env-file $EnvPath -f $compose config --services
