# Сброс базы данных КР1 к тестовым данным.
# Схема и seed будут созданы автоматически при следующем запуске приложения.

$psql = 'C:\Program Files\PostgreSQL\18\bin\psql.exe'
if (-not (Test-Path $psql)) {
    Write-Host "psql не найден: $psql" -ForegroundColor Red
    exit 1
}

$env:PGPASSWORD = 'postgres'
& $psql -U postgres -h localhost -d farmer_market -c `
    "DROP TABLE IF EXISTS orders CASCADE; DROP TABLE IF EXISTS customers CASCADE;"

Write-Host "База farmer_market очищена." -ForegroundColor Green
