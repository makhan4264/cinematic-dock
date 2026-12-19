$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$toolRoot = Join-Path $projectRoot '.tools'
$downloadRoot = Join-Path $projectRoot '.downloads'
New-Item -ItemType Directory -Force $toolRoot,$downloadRoot | Out-Null
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = 'SilentlyContinue'
function Get-VerifiedArchive($Url, $Name, $Hash) {
    $destination = Join-Path $downloadRoot $Name
    if (!(Test-Path $destination)) { Invoke-WebRequest -UseBasicParsing $Url -OutFile $destination }
    if ((Get-FileHash $destination -Algorithm SHA256).Hash -ne $Hash) { throw "Checksum mismatch: $Name" }
    return $destination
}
$metadata = Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse'
$package = $metadata[0].binary.package
$package | ConvertTo-Json | Set-Content (Join-Path $downloadRoot 'jdk-metadata.json')
Write-Output 'Downloading and verifying JDK 21'
$archive = Get-VerifiedArchive $package.link 'jdk.zip' $package.checksum
if (!(Test-Path (Join-Path $toolRoot 'jdk'))) {
    Expand-Archive $archive (Join-Path $toolRoot 'jdk-unpack') -Force
    $extracted = Get-ChildItem (Join-Path $toolRoot 'jdk-unpack') -Directory | Select-Object -First 1
    Move-Item -LiteralPath $extracted.FullName -Destination (Join-Path $toolRoot 'jdk')
}
Write-Output 'Downloading and verifying Gradle 8.9'
$hashResponse = (Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256').Content
if ($hashResponse -is [byte[]]) { $hashResponse = [Text.Encoding]::UTF8.GetString($hashResponse) }
$gradleHash = $hashResponse.Trim()
$archive = Get-VerifiedArchive 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' 'gradle.zip' $gradleHash
if (!(Test-Path (Join-Path $toolRoot 'gradle-8.9'))) { Expand-Archive $archive $toolRoot -Force }
Write-Output 'Downloading and verifying Android command-line tools'
$archive = Get-VerifiedArchive 'https://dl.google.com/android/repository/commandlinetools-win-15859902_latest.zip' 'android-cmdline.zip' '90ae805d20434428bffcb699c290860f19bb5f66a67e6b330067e3de801fb04a'
$sdk = Join-Path $toolRoot 'android-sdk'
if (!(Test-Path (Join-Path $sdk 'cmdline-tools\latest'))) {
    Expand-Archive $archive (Join-Path $toolRoot 'sdk-unpack') -Force
    New-Item -ItemType Directory -Force (Join-Path $sdk 'cmdline-tools') | Out-Null
    Move-Item -LiteralPath (Join-Path $toolRoot 'sdk-unpack\cmdline-tools') -Destination (Join-Path $sdk 'cmdline-tools\latest')
}
$env:JAVA_HOME = Join-Path $toolRoot 'jdk'
$env:ANDROID_USER_HOME = Join-Path $toolRoot 'android-user'
$env:ANDROID_HOME = $sdk
$env:GRADLE_USER_HOME = Join-Path $toolRoot 'gradle-cache'
$manager = Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
Write-Output 'Accepting SDK licenses as authorized by the user'
$ErrorActionPreference = 'Continue' # Windows PowerShell treats native stderr warnings as errors when redirected.
1..100 | ForEach-Object { 'y' } | & $manager "--sdk_root=$sdk" --licenses
if ($LASTEXITCODE -ne 0) { throw 'SDK license acceptance failed' }
& $manager "--sdk_root=$sdk" 'platforms;android-35' 'build-tools;34.0.0'
if ($LASTEXITCODE -ne 0) { throw 'SDK package installation failed' }
$ErrorActionPreference = 'Stop'
$sdkProperty = $sdk.Replace('\','/')
"sdk.dir=$sdkProperty" | Set-Content (Join-Path $projectRoot 'launcher\local.properties')
Write-Output 'Project-local toolchain ready'
