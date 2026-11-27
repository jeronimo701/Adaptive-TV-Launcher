param([switch]$Offline)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$previousOptions = $env:JAVA_TOOL_OPTIONS
Push-Location $projectRoot
try {
    # Some Windows packaged-app hosts break JDK AF_UNIX pipes. An existing file
    # cannot host a socket, so the JDK falls back to TCP. Scoped to this build only.
    if ($env:OS -eq 'Windows_NT') {
        $socketFallback = (Join-Path $projectRoot 'gradle.properties').Replace('\', '/')
        $env:JAVA_TOOL_OPTIONS = ($previousOptions + ' -Djdk.net.unixdomain.tmpdir="' + $socketFallback + '"').Trim()
    }
    $gradleArgs = @('--no-daemon', ':app:testDebugUnitTest', ':app:lintDebug', ':app:exportDebugApk', '--console=plain')
    if ($Offline) { $gradleArgs = @('--offline') + $gradleArgs }
    & './gradlew.bat' @gradleArgs
    if ($LASTEXITCODE -ne 0) { throw "Build failed: $LASTEXITCODE" }
} finally {
    $env:JAVA_TOOL_OPTIONS = $previousOptions
    Pop-Location
}
