# Optional maintenance check; needs PowerShell 7 for bounded parallel requests.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $catalog = Get-Content src/main/resources/catalog.json -Raw | ConvertFrom-Json
    $urls = @($catalog.software | ForEach-Object { $_.website; $_.downloadPage; $_.instructions } | Where-Object { $_ } | Sort-Object -Unique)
    $results = $urls | ForEach-Object -Parallel {
        try {
            $response = Invoke-WebRequest -Uri $_ -Method Head -TimeoutSec 20 -MaximumRedirection 5 -SkipHttpErrorCheck
            if ([int]$response.StatusCode -in @(404,405)) { $response = Invoke-WebRequest -Uri $_ -TimeoutSec 20 -MaximumRedirection 5 -SkipHttpErrorCheck }
            [pscustomobject]@{Url=$_;Status=[int]$response.StatusCode;Final=$response.BaseResponse.RequestMessage.RequestUri.AbsoluteUri}
        } catch { [pscustomobject]@{Url=$_;Status=0;Final=$_.Exception.Message} }
    } -ThrottleLimit 5
    New-Item -ItemType Directory -Path target -Force | Out-Null
    $results | ConvertTo-Json -Depth 3 | Set-Content target/official-link-check.json -Encoding utf8
    $results | Group-Object Status | Select-Object Name,Count
    $results | Where-Object { $_.Status -lt 200 -or $_.Status -ge 400 } | Format-Table -AutoSize
} finally { Pop-Location }
