$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$profileRoot = $env:USERPROFILE.TrimEnd('\')
$cacheBefore = $env:GRADLE_USER_HOME
$drive = $null
Push-Location -LiteralPath $project
try {
    # The Windows JVM can misread Cyrillic in Gradle's test-worker argument file.
    if ($profileRoot -match '[^\x00-\x7F]' -and
        $project.StartsWith($profileRoot + '\', [StringComparison]::OrdinalIgnoreCase)) {
        $drive = @('R:', 'S:', 'T:', 'U:', 'V:') | Where-Object {
            -not (Test-Path ($_ + '\'))
        } | Select-Object -First 1
        if (-not $drive) { throw 'No free drive letter for Gradle tests.' }
        subst $drive $profileRoot
        if ($LASTEXITCODE) { $drive = $null; throw 'Could not map the project path.' }
        $env:GRADLE_USER_HOME = $drive + '\.gradle'
        Set-Location -LiteralPath ($drive + $project.Substring($profileRoot.Length))
    }
    & .\gradlew.bat --no-daemon --max-workers=2 testDebugUnitTest
    $result = $LASTEXITCODE
} finally {
    Pop-Location
    if ($drive) { subst $drive /D }
    $env:GRADLE_USER_HOME = $cacheBefore
}
exit $result
