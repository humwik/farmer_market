# Запуск JavaFX-клиента КР2: .\run.ps1
# Перед запуском должен работать PostgreSQL с базой farmer_market (КР1).
chcp 65001 | Out-Null
$ErrorActionPreference = 'Stop'

Set-Location -Path (Split-Path -Parent $MyInvocation.MyCommand.Path)

# Maven 3.9+ (если не добавлен в PATH глобально)
$mavenBin = 'C:\Tools\apache-maven-3.9.16\bin'
if (Test-Path $mavenBin) {
    $env:Path = "$mavenBin;$env:Path"
}

# Java 21 — как того требует задание КР2
$jdk21 = 'C:\Tools\jdk-21.0.12.1+1'
if (Test-Path $jdk21) {
    $env:JAVA_HOME = $jdk21
}

mvn javafx:run
