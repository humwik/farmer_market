# Запуск КР1 «Фермерский рынок»
# Ставит UTF-8 для корректного вывода кириллицы и запускает приложение.

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

# Кодировка консоли UTF-8
chcp 65001 | Out-Null
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$env:JAVA_TOOL_OPTIONS = '-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'

# Если Maven не в PATH — укажите путь к распакованному дистрибутиву
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    $maven = 'C:\Tools\apache-maven-3.9.16\bin'
    if (Test-Path $maven) {
        $env:Path = "$maven;$env:Path"
    } else {
        Write-Host 'Maven не найден. Распакуйте apache-maven-3.9.16 и укажите путь в run.ps1' -ForegroundColor Red
        exit 1
    }
}

Write-Host 'Сборка и запуск Farmer Market...' -ForegroundColor Cyan
mvn -q compile exec:java
