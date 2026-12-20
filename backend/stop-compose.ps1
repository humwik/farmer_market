$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$EnvPath = Join-Path $ProjectRoot ".env"
$ComposePath = Join-Path $PSScriptRoot "docker-compose.yml"

Set-Location $ProjectRoot

# Обычный down останавливает контейнеры, но не удаляет volume с данными PostgreSQL.
& docker compose --env-file $EnvPath -f $ComposePath down
exit $LASTEXITCODE
