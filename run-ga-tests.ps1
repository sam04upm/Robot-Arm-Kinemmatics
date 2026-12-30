param(
    [string]$ResultsDirectory = (Join-Path $PSScriptRoot 'docs\results'),
    [string]$MavenLocalRepository,
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $buildArguments = @('-B', 'test-compile')
    if ($Offline) {
        $buildArguments += '-o'
    }
    if ($MavenLocalRepository) {
        $buildArguments += "-Dmaven.repo.local=$MavenLocalRepository"
    }
    & mvn @buildArguments
    if ($LASTEXITCODE -ne 0) {
        throw "Maven compilation failed with exit code $LASTEXITCODE."
    }
    & java -Xmx512m -cp 'target/test-classes;target/classes' com.robotics.ga.GeneticAlgorithmDemo $ResultsDirectory
    if ($LASTEXITCODE -ne 0) {
        throw "Automated checks failed with exit code $LASTEXITCODE. See $ResultsDirectory\test-report.md."
    }
} finally {
    Pop-Location
}
