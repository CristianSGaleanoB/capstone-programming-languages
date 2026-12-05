# Compiles main and test sources into build/classes and runs every test class.
# Tests that need Node.js or GCC are skipped when the tool is not on PATH.
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$classes = Join-Path $projectRoot 'build/classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(Get-ChildItem -Path (Join-Path $projectRoot 'src/main/java'), (Join-Path $projectRoot 'src/test/java') -Filter '*.java' -Recurse -File | ForEach-Object { $_.FullName })
& javac -encoding UTF-8 -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
foreach ($test in 'LuckyCommandTest', 'TokenTest', 'LexerTest', 'AstTest', 'ParserTest', 'InterpreterTest') {
    & java -cp $classes "lucky.$test"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
if (Get-Command node -ErrorAction SilentlyContinue) {
    Push-Location $projectRoot
    try {
        & java -cp $classes lucky.WebAssemblyTest
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
        & java -cp $classes lucky.BuildTest
    } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} else {
    Write-Output 'WebAssembly and build tool tests skipped: Node.js was not found on PATH.'
}
if (-not (Get-Command gcc -ErrorAction SilentlyContinue)) {
    Write-Output 'C integration tests skipped: GCC was not found on PATH.'
    exit 0
}
Push-Location $projectRoot
try {
    & java -cp $classes lucky.CTranspilerTest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & java -cp $classes lucky.AssemblerTranspilerTest
} finally { Pop-Location }
exit $LASTEXITCODE
