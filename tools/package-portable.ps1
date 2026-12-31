param([string]$Maven = 'mvn', [string]$JdkHome = $env:JAVA_HOME, [string]$MavenRepository = '', [string]$Locales = 'en,zh')
$ErrorActionPreference = 'Stop'
if (-not $JdkHome) { throw 'Set JAVA_HOME to an existing JDK 17, or pass -JdkHome. No system settings are changed.' }
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $mavenArgs = @('-B','-ntp','verify')
    if ($MavenRepository) { $mavenArgs += "-Dmaven.repo.local=$MavenRepository" }
    & $Maven @mavenArgs
    if ($LASTEXITCODE -ne 0) { throw 'Build/tests failed' }
    $version = ([xml](Get-Content pom.xml)).project.version
    $build = Join-Path (Get-Location) ('target/portable-' + [guid]::NewGuid().ToString('N').Substring(0,8))
    $staging = Join-Path $build 'input'
    New-Item -ItemType Directory -Path $staging | Out-Null
    Copy-Item -LiteralPath "target/cleanhub-$version.jar" -Destination $staging
    # Resolve into a fresh directory; stale target/lib files must never enter a release.
    $copyArgs = @('-B','-ntp','dependency:copy-dependencies','-DincludeScope=runtime',"-DoutputDirectory=$staging/lib")
    if ($MavenRepository) { $copyArgs += "-Dmaven.repo.local=$MavenRepository" }
    & $Maven @copyArgs
    if ($LASTEXITCODE -ne 0) { throw 'Runtime dependency staging failed' }
    $modules = & "$JdkHome/bin/jdeps.exe" --multi-release 17 --ignore-missing-deps --print-module-deps --class-path "$staging/lib/*" "$staging/cleanhub-$version.jar"
    if ($LASTEXITCODE -ne 0) { throw 'jdeps failed' }
    # EC is needed for TLS; charsets/locale are discovered dynamically and not reliably by jdeps.
    $modules = (($modules.Trim().Split(',') + @('jdk.crypto.ec','jdk.charsets','jdk.localedata')) | Sort-Object -Unique) -join ','
    & "$JdkHome/bin/jlink.exe" --add-modules $modules --include-locales $Locales --strip-debug --no-header-files --no-man-pages --compress=2 --output "$build/runtime"
    if ($LASTEXITCODE -ne 0) { throw 'jlink failed' }
    & "$JdkHome/bin/jpackage.exe" --type app-image --name Clean-Download --app-version $version --input $staging --main-jar "cleanhub-$version.jar" --main-class com.cleanhub.MainApp --icon "src/main/resources/icon.ico" --runtime-image "$build/runtime" --dest "$build/image" --java-options '-Xms16m' --java-options '-Xmx128m' --java-options '-XX:+UseSerialGC' --java-options '-Dfile.encoding=UTF-8' --java-options '-Djava.net.useSystemProxies=true'
    if ($LASTEXITCODE -ne 0) { throw 'jpackage failed' }
    $app = "$build/image/Clean-Download"
    Copy-Item -LiteralPath "$JdkHome/release" -Destination "$app/runtime/JDK-BUILD-INFO.txt"
    Copy-Item -LiteralPath 'LICENSE','CHANGELOG.md','README.md','SECURITY.md','THIRD-PARTY-NOTICES.md' -Destination $app
    Copy-Item -LiteralPath 'licenses' -Destination $app -Recurse
    # Screenshots are captured from the packaged EXE and linked by tag.
    New-Item -ItemType Directory -Path "$app/docs" | Out-Null
    Copy-Item -Path 'docs/*.md' -Destination "$app/docs"
    $zip = "$build/Clean-Download-$version-windows-x64.zip"
    Compress-Archive -LiteralPath $app -DestinationPath $zip -CompressionLevel Optimal
    $hash = (Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLower()
    "$hash  $([IO.Path]::GetFileName($zip))" | Set-Content -LiteralPath "$zip.sha256" -Encoding ascii
    [pscustomobject]@{Zip=$zip;App=$app;Modules=$modules;Locales=$Locales;JarBytes=(Get-Item "$app/app/cleanhub-$version.jar").Length;DependencyBytes=(Get-ChildItem "$app/app/lib" -File | Measure-Object Length -Sum).Sum;RuntimeBytes=(Get-ChildItem "$app/runtime" -File -Recurse | Measure-Object Length -Sum).Sum;ExpandedBytes=(Get-ChildItem $app -File -Recurse | Measure-Object Length -Sum).Sum;ZipBytes=(Get-Item $zip).Length} | ConvertTo-Json | Tee-Object -FilePath "$build/package-metrics.json"
} finally { Pop-Location }
