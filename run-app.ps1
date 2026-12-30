param(
    [string]$MavenLocalRepository = (Join-Path $env:USERPROFILE '.m2\repository'),
    [switch]$Offline
)

# Launch with the existing JavaFX dependencies; the optional javafx:run plugin is not required.
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $buildArguments = @('-B', 'compile', "-Dmaven.repo.local=$MavenLocalRepository")
    if ($Offline) { $buildArguments += '-o' }
    & mvn @buildArguments
    if ($LASTEXITCODE -ne 0) { throw "Maven compilation failed with exit code $LASTEXITCODE." }
    [xml]$projectPom = Get-Content -LiteralPath 'pom.xml'
    $fxVersion = [string]$projectPom.project.properties.'javafx.version'
    $fxJars = @('base', 'graphics', 'controls') | ForEach-Object {
        Join-Path $MavenLocalRepository "org\openjfx\javafx-$_\$fxVersion\javafx-$_-$fxVersion-win.jar"
    }
    foreach ($jar in $fxJars) {
        if (-not (Test-Path -LiteralPath $jar)) { throw "JavaFX runtime not found: $jar" }
    }
    & java --module-path ($fxJars -join ';') --add-modules javafx.controls -cp target/classes com.robotics.app.MainApp
    if ($LASTEXITCODE -ne 0) { throw "Application exited with code $LASTEXITCODE." }
} finally {
    Pop-Location
}
