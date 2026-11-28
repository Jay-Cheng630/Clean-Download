param([string]$Maven = 'mvn', [string]$Commit = '', [int]$Limit = 0)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & $Maven -B -ntp test-compile dependency:build-classpath '-Dmdep.outputFile=target/catalog-classpath.txt' '-DincludeScope=test'
    if ($LASTEXITCODE -ne 0) { throw 'Catalog tool compilation failed' }
    $classpath = 'target/test-classes;target/classes;' + (Get-Content -Raw target/catalog-classpath.txt).Trim()
    $arguments = @('-cp', $classpath, 'com.cleanhub.CatalogGenerator')
    if ($Commit) { $arguments += $Commit }
    if ($Limit -gt 0) { if (-not $Commit) { throw 'Limit requires a pinned Commit' }; $arguments += $Limit.ToString() }
    & java @arguments
    if ($LASTEXITCODE -ne 0) { throw 'Catalog generation failed; existing snapshot retained' }
} finally { Pop-Location }
