$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$classes = Join-Path $projectRoot 'build/classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(
    (Join-Path $projectRoot 'src/main/java/Lucky.java'),
    (Join-Path $projectRoot 'src/test/java/LuckyTest.java')
)
& javac -encoding UTF-8 -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes LuckyTest
exit $LASTEXITCODE
