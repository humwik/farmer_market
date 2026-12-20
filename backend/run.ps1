$ErrorActionPreference = 'Stop'
Set-Location -Path $PSScriptRoot

$envFile = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $envFile) {
    foreach ($line in Get-Content -LiteralPath $envFile) {
        $trimmed = $line.Trim()
        if ($trimmed -eq '' -or $trimmed.StartsWith('#')) { continue }
        $parts = $trimmed.Split('=', 2)
        if ($parts.Count -eq 2) {
            [Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), 'Process')
        }
    }
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    $mavenHome = $env:MAVEN_HOME
    if ($mavenHome -and (Test-Path -LiteralPath (Join-Path $mavenHome 'bin'))) {
        $env:Path = "$(Join-Path $mavenHome 'bin');$env:Path"
    } else {
        $localMaven = 'C:\Tools\apache-maven-3.9.16\bin'
        if (Test-Path -LiteralPath $localMaven) {
            $env:Path = "$localMaven;$env:Path"
        } else {
            Write-Host 'Maven not found. Install Maven and add it to PATH.' -ForegroundColor Red
            exit 1
        }
    }
}

Write-Host 'Starting Farmer Market Backend...' -ForegroundColor Cyan
mvn spring-boot:run
