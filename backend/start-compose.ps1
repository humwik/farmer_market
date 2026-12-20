param(
    [int]$WaitTimeoutSeconds = 900
)

$ErrorActionPreference = "Stop"
$BackendRoot = $PSScriptRoot
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ComposePath = Join-Path $BackendRoot "docker-compose.yml"
$EnvPath = Join-Path $ProjectRoot ".env"

Set-Location $ProjectRoot

if (-not (Test-Path $ComposePath)) {
    throw "docker-compose.yml not found: $ComposePath"
}

$composeText = Get-Content -LiteralPath $ComposePath -Raw
if ($composeText -notmatch "FARMER_MARKET_COMPOSE_V1") {
    throw "Wrong/old docker-compose.yml is active. Expected marker FARMER_MARKET_COMPOSE_V1."
}

if (-not (Test-Path $EnvPath)) {
    Write-Host ".env not found in project root. Creating it..." -ForegroundColor Yellow
    & (Join-Path $BackendRoot "init-env.ps1")
}

$compose = @("compose", "--env-file", $EnvPath, "-f", $ComposePath)

Write-Host ""
Write-Host "Active Compose: $ComposePath" -ForegroundColor Cyan
Write-Host ""

# РљРѕРЅС‚РµР№РЅРµСЂС‹ РїРµСЂРµСЃРѕР·РґР°СЋС‚СЃСЏ, Р° РёРјРµРЅРѕРІР°РЅРЅС‹Р№ volume СЃ РґР°РЅРЅС‹РјРё PostgreSQL СЃРѕС…СЂР°РЅСЏРµС‚СЃСЏ.
Write-Host "Stopping stale containers (database volume is preserved)..." -ForegroundColor Cyan
& docker @compose down --remove-orphans
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Starting containers..." -ForegroundColor Cyan
& docker @compose up -d --force-recreate --wait --wait-timeout $WaitTimeoutSeconds db backend

if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "Startup failed. Backend logs:" -ForegroundColor Yellow
    & docker @compose logs --tail 160 backend
    exit $LASTEXITCODE
}

function Read-DotEnv([string]$Path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $Path) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith("#")) { continue }
        $eq = $t.IndexOf("=")
        if ($eq -lt 1) { continue }
        $k = $t.Substring(0, $eq).Trim()
        $v = $t.Substring($eq + 1).Trim()
        if ($v.Length -ge 2 -and $v.StartsWith('"') -and $v.EndsWith('"')) {
            $v = $v.Substring(1, $v.Length - 2)
        }
        $values[$k] = $v
    }
    return $values
}

$e = Read-DotEnv $EnvPath
$appPort = if ($e.ContainsKey("APP_PORT")) { $e["APP_PORT"] } else { "8080" }
$pgPort = if ($e.ContainsKey("POSTGRES_PORT")) { $e["POSTGRES_PORT"] } else { "5433" }
$pgDb = if ($e.ContainsKey("POSTGRES_DB")) { $e["POSTGRES_DB"] } else { "farmer_market" }
$pgUser = if ($e.ContainsKey("POSTGRES_USER")) { $e["POSTGRES_USER"] } else { "farmer_market_app" }
$admin = if ($e.ContainsKey("BOOTSTRAP_ADMIN_EMAIL")) { $e["BOOTSTRAP_ADMIN_EMAIL"] } else { "admin@example.org" }

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " FARMER MARKET IS READY" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host " Web UI:           http://localhost:$appPort/"
Write-Host " Swagger UI:       http://localhost:$appPort/swagger-ui.html"
Write-Host " REST API:         http://localhost:$appPort/api"
Write-Host " OpenAPI JSON:     http://localhost:$appPort/v3/api-docs"
Write-Host " Health:           http://localhost:$appPort/actuator/health"
Write-Host " PostgreSQL JDBC:  jdbc:postgresql://localhost:$pgPort/$pgDb"
Write-Host " PostgreSQL user:  $pgUser"
Write-Host " Admin login:      $admin"
Write-Host "============================================================" -ForegroundColor Green
Write-Host "Passwords and secrets are not printed." -ForegroundColor DarkGray
Write-Host ""

& docker @compose ps
