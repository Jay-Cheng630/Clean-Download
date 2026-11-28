param([Parameter(Mandatory)][string]$Executable, [int]$Runs=5, [int]$IdleSeconds=10, [string]$Output="target/startup-metrics.json")
$ErrorActionPreference = 'Stop'
$executablePath = (Resolve-Path -LiteralPath $Executable).Path
$measurements = @()
for ($run = 1; $run -le $Runs; $run++) {
    $startInfo = [Diagnostics.ProcessStartInfo]::new($executablePath)
    $startInfo.UseShellExecute = $false
    # Child process only. No system environment is changed; Java must come from its bundle.
    $startInfo.Environment['JAVA_HOME'] = ''
    $startInfo.Environment['PATH'] = "$env:SystemRoot\System32;$env:SystemRoot"
    $watch = [Diagnostics.Stopwatch]::StartNew()
    $application = [Diagnostics.Process]::Start($startInfo)
    $gui = $null
    try {
        # jpackage may re-exec the same launcher as a child; measure that GUI process.
        do {
            $children = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($application.Id)" | Where-Object ExecutablePath -EQ $executablePath)
            $gui = if ($children.Count -eq 1) { Get-Process -Id $children[0].ProcessId } else { $application }
            $gui.Refresh()
            if ($gui.HasExited) { throw 'Application exited before showing window' }
            if ($watch.ElapsedMilliseconds -gt 15000) { throw 'Window timed out' }
            if ($gui.MainWindowHandle -eq 0) { Start-Sleep -Milliseconds 25 }
        } while ($gui.MainWindowHandle -eq 0)
        $startup = $watch.ElapsedMilliseconds
        $cpuStart=$gui.TotalProcessorTime.TotalMilliseconds; $rootCpuStart=$application.TotalProcessorTime.TotalMilliseconds; $idleWatch=[Diagnostics.Stopwatch]::StartNew(); Start-Sleep -Seconds $IdleSeconds
        $gui.Refresh(); $application.Refresh()
        $measurements += [pscustomobject]@{Run=$run;IdleCpuMs=($gui.TotalProcessorTime.TotalMilliseconds-$cpuStart);LauncherIdleCpuMs=($application.TotalProcessorTime.TotalMilliseconds-$rootCpuStart);IdleSampleMs=$idleWatch.ElapsedMilliseconds;Threads=$gui.Threads.Count;WindowReadyMs=$startup;WorkingSetBytes=$gui.WorkingSet64;PrivateBytes=$gui.PrivateMemorySize64;PeakWorkingSetBytes=$gui.PeakWorkingSet64;LauncherWorkingSetBytes=$application.WorkingSet64;JavaHomeInChild='empty';PathInChild='Windows system paths only'}
    } finally {
        if ($null -ne $gui -and $gui.Id -ne $application.Id -and -not $gui.HasExited) { Stop-Process -Id $gui.Id -ErrorAction SilentlyContinue; $gui.Dispose() }
        if (-not $application.HasExited) { Stop-Process -Id $application.Id -ErrorAction SilentlyContinue }; $application.Dispose()
    }
}
$measurements | ConvertTo-Json | Tee-Object -FilePath $Output
