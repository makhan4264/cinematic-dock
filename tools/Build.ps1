param([switch]$SkipLint,[switch]$IncludeInstrumentation,[switch]$RunTests)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$env:JAVA_HOME = Join-Path $projectRoot '.tools\jdk'
$env:ANDROID_HOME = Join-Path $projectRoot '.tools\android-sdk'
$env:ANDROID_USER_HOME = Join-Path $projectRoot '.tools\android-user'
$env:GRADLE_USER_HOME = Join-Path $projectRoot '.tools\gradle-cache'
$gradle = Join-Path $projectRoot '.tools\gradle-8.9\bin\gradle.bat'
if (!(Test-Path $gradle)) { throw 'Run the authorized Setup-Toolchain.ps1 first.' }
$tasks = @('assembleDebug')
if (!$SkipLint) { $tasks += 'lintDebug' }
if ($IncludeInstrumentation) { $tasks += 'assembleDebugAndroidTest' }
if ($RunTests) { $tasks += 'testDebugUnitTest' }
$ErrorActionPreference = 'Continue'
& $gradle -p (Join-Path $projectRoot 'launcher') @tasks --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Android build failed' }
