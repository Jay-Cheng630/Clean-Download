param([string]$Maven = 'mvn', [string]$Commit = '', [int]$Limit = 0, [string]$Output = '', [string]$MavenRepository = '')
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $buildArgs = @('-B','-ntp','test-compile','dependency:build-classpath','-Dmdep.outputFile=target/catalog-classpath.txt','-DincludeScope=test')
    if ($MavenRepository) { $buildArgs += "-Dmaven.repo.local=$MavenRepository" }
    & $Maven @buildArgs
    if ($LASTEXITCODE -ne 0) { throw 'Catalog tool compilation failed' }
    $classpath = 'target/test-classes;target/classes;' + (Get-Content -Raw target/catalog-classpath.txt).Trim()
    $arguments = @('-cp', $classpath, 'com.cleanhub.CatalogGenerator')
    if ($Limit -gt 0 -and -not $Commit) { throw 'Limit requires a pinned Commit' }
    if (-not $Commit -and $Output) {
        $Commit = (Invoke-RestMethod 'https://api.github.com/repos/microsoft/winget-pkgs/commits/master').sha
    }
    if ($Commit) { $arguments += $Commit }
    if ($Limit -gt 0 -or $Output) { $arguments += $Limit.ToString() }
    if ($Output) { $arguments += $Output }
    & java @arguments
    if ($LASTEXITCODE -ne 0) { throw 'Catalog generation failed; existing snapshot retained' }
} finally { Pop-Location }
