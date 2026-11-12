$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$classes = Join-Path $projectRoot 'build/classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(Get-ChildItem -Path (Join-Path $projectRoot 'src/main/java'), (Join-Path $projectRoot 'src/test/java') -Filter '*.java' -Recurse -File | ForEach-Object { $_.FullName })
& javac -encoding UTF-8 -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
foreach ($test in @('LuckyTest', 'lucky.TokenTest', 'lucky.LexerTest', 'lucky.AstTest', 'lucky.ParserTest')) {
    & java -cp $classes $test
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
