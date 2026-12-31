$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
$apps = foreach ($scope in 'CurrentUser','LocalMachine') {
    foreach ($view in 'Registry64','Registry32') {
        $hive = [Microsoft.Win32.RegistryKey]::OpenBaseKey($scope,$view)
        try {
            $root = $hive.OpenSubKey('SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall',$false)
            if (!$root) { continue }
            try {
                foreach ($id in $root.GetSubKeyNames()) {
                    $app = $root.OpenSubKey($id,$false)
                    if (!$app) { continue }
                    try {
                        $name = $app.GetValue('DisplayName')
                        if (!$name -or $app.GetValue('SystemComponent') -eq 1) { continue }
                        [pscustomobject]@{
                            name = [string]$name
                            publisher = [string]$app.GetValue('Publisher')
                            version = [string]$app.GetValue('DisplayVersion')
                            product = $id
                            packageId = [string]$app.GetValue('WinGetPackageIdentifier')
                        }
                    } finally { $app.Dispose() }
                }
            } finally { $root.Dispose() }
        } finally { $hive.Dispose() }
    }
}
ConvertTo-Json -InputObject @($apps) -Compress
