$ErrorActionPreference='Stop'
$projectRoot=Split-Path $PSScriptRoot -Parent
$sdkRoot=Join-Path $projectRoot '.tools\android-sdk'
$env:JAVA_HOME=Join-Path $projectRoot '.tools\jdk'
$env:ANDROID_USER_HOME=Join-Path $projectRoot '.tools\android-user'
$env:ANDROID_AVD_HOME=Join-Path $projectRoot '.tools\avd'
New-Item -ItemType Directory -Force $env:ANDROID_AVD_HOME | Out-Null
$ErrorActionPreference='Continue'
if(!(Test-Path (Join-Path $env:ANDROID_AVD_HOME 'cinematic-api28.ini'))) {
    'no' | & "$sdkRoot\cmdline-tools\latest\bin\avdmanager.bat" create avd -n cinematic-api28 -k 'system-images;android-28;android-tv;x86' -d 'tv_1080p' --force
    if($LASTEXITCODE -ne 0){throw 'AVD creation failed'}
}
# Local software rendering only: no driver installation or system feature changes.
Write-Output 'Starting local emulator on explicit serial emulator-5580; this host currently fails before Android boot.'
$emulatorProcess=Start-Process -FilePath "$sdkRoot\emulator\emulator.exe" -ArgumentList @('-avd','cinematic-api28','-port','5580','-no-accel','-no-window','-no-audio','-no-boot-anim','-gpu','swiftshader_indirect','-feature','-Vulkan','-memory','1024','-cores','1','-no-snapshot','-no-metrics') -WindowStyle Hidden -RedirectStandardOutput (Join-Path $projectRoot 'build-logs\emulator-stdout.log') -RedirectStandardError (Join-Path $projectRoot 'build-logs\emulator-stderr.log') -Wait -PassThru
if($emulatorProcess.ExitCode -ne 0){throw "Emulator exited with code $($emulatorProcess.ExitCode)"}
