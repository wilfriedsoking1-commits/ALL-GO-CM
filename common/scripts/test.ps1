$ErrorActionPreference = "Stop"
$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
Push-Location $projectRoot
try {
    New-Item -ItemType Directory -Force common/build | Out-Null
    $sources = @(Get-ChildItem common/src/main/java, common/src/test/java -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    & javac --release 17 -encoding UTF-8 -d common/build @sources
    if ($LASTEXITCODE -ne 0) { throw "Java compilation failed" }
    & java -cp common/build cm.allgo.NetworkSecurityTests
    if ($LASTEXITCODE -ne 0) { throw "Network/security tests failed" }
    & java -cp common/build cm.allgo.SecurityComponentsTests
    if ($LASTEXITCODE -ne 0) { throw "Security component tests failed" }
} finally {
    Pop-Location
}
