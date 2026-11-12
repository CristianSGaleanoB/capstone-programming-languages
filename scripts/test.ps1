$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$classes = Join-Path $projectRoot 'build/classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(Get-ChildItem -Path (Join-Path $projectRoot 'src/main/java'), (Join-Path $projectRoot 'src/test/java') -Filter '*.java' -Recurse -File | ForEach-Object { $_.FullName })
& javac -encoding UTF-8 -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.CommandTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.TokenTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.LexerTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.AstTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.ParserTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $classes lucky.InterpreterTest
exit $LASTEXITCODE
