$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$classes = Join-Path $projectRoot 'launcher\build\core-tests'
New-Item -ItemType Directory -Force $classes | Out-Null
& (Join-Path $projectRoot '.tools\jdk\bin\javac.exe') -d $classes (Join-Path $projectRoot 'launcher\app\src\main\java\com\makha\cinematic\Navigation.java') (Join-Path $projectRoot 'launcher\tests\NavigationTest.java')
if($LASTEXITCODE -ne 0) {throw 'Core test compilation failed'}
& (Join-Path $projectRoot '.tools\jdk\bin\java.exe') -cp $classes com.makha.cinematic.NavigationTest
if($LASTEXITCODE -ne 0) {throw 'Core tests failed'}
