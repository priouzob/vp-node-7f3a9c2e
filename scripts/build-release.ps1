param(
    [string]$VersionCode = "1001",
    [string]$VersionName = "1.0.1-local"
)

$ErrorActionPreference = "Stop"
$projRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projRoot

$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"

$jksPath = Join-Path $projRoot "release_secrets\vitalpulse-release.jks"
$passFile = Join-Path $projRoot "release_secrets\keystore-password.txt"

if ((Test-Path $jksPath) -and (Test-Path $passFile)) {
    $pass = Get-Content -Path $passFile -Raw
    $env:VP_KEYSTORE_PATH = $jksPath
    $env:VP_KEYSTORE_PASSWORD = $pass
    $env:VP_KEY_ALIAS = "vitalpulse"
    $env:VP_KEY_PASSWORD = $pass
    Write-Host "Signature avec keystore persistant release_secrets\vitalpulse-release.jks" -ForegroundColor Green
} else {
    Write-Host "Aucun keystore release trouvé ; utilisation de la signature debug pour test local." -ForegroundColor Yellow
}

$env:VP_VERSION_CODE = $VersionCode
$env:VP_VERSION_NAME = $VersionName
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon

$apk = Get-ChildItem "app\build\outputs\apk\release" -Filter "*.apk" | Select-Object -First 1
if ($apk) {
    Write-Host "APK Release prêt : $($apk.FullName)" -ForegroundColor Cyan
}
