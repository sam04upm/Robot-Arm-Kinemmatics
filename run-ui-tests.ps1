param(
    [string]$ResultsDirectory = (Join-Path $PSScriptRoot 'docs\results'),
    [string]$MavenLocalRepository = (Join-Path $env:USERPROFILE '.m2\repository'),
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $buildArguments = @('-B', 'test-compile', "-Dmaven.repo.local=$MavenLocalRepository")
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
    & java -Xmx512m --module-path ($fxJars -join ';') --add-modules javafx.controls -cp 'target/test-classes;target/classes' com.robotics.ui.InverseKinematicsUiChecks $ResultsDirectory
    if ($LASTEXITCODE -ne 0) { throw "UI checks failed. See $ResultsDirectory\ui-test-report.md." }
    & java -Xmx512m '-Drobotics.launchSmoke=true' --module-path ($fxJars -join ';') --add-modules javafx.controls -cp 'target/test-classes;target/classes' com.robotics.ui.InverseKinematicsUiChecks $ResultsDirectory
    if ($LASTEXITCODE -ne 0) { throw "Application launch smoke check failed." }
} finally {
    Pop-Location
}
