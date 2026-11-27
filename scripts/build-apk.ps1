# Builds allowance.apk on this PC with the JDK and Android SDK that ship with Unity.
#
#   powershell -ExecutionPolicy Bypass -File scripts\build-apk.ps1
#
# With a key from scripts\make-signing-key.ps1 it asks for the key's password and signs with it,
# so the APK installs over earlier releases. Without one it signs with the debug key.
# The first build downloads Gradle and the libraries (a few hundred MB), later ones are quick.

param(
    [string]$Unity = 'C:\Program Files\Unity\Hub\Editor\6000.6.0f1\Editor\Data\PlaybackEngines\AndroidPlayer',
    [string]$Key = "$env:USERPROFILE\.allowance\allowance-release.jks",
    [string]$Alias = 'allowance'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) { $env:JAVA_HOME = "$Unity\OpenJDK" }
if (-not $env:ANDROID_HOME -or -not (Test-Path $env:ANDROID_HOME)) { $env:ANDROID_HOME = "$Unity\SDK" }
Write-Host "JDK: $env:JAVA_HOME"
Write-Host "SDK: $env:ANDROID_HOME"

if (Test-Path $Key) {
    $pw = Read-Host "Password for $Key" -AsSecureString
    $env:KEYSTORE_FILE = $Key
    $env:KEY_ALIAS = $Alias
    $env:KEYSTORE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($pw))
} else {
    Write-Host "No key at ${Key}: signing with the debug key (can't update a release install)."
}

try {
    Push-Location "$root\android"
    & .\gradlew.bat assembleRelease
    if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }
    Copy-Item 'app\build\outputs\apk\release\app-release.apk' "$root\allowance.apk" -Force
    Write-Host ""
    Write-Host "Done: $root\allowance.apk"
    Write-Host "Install on a phone connected over USB (USB debugging on): adb install -r `"$root\allowance.apk`""
} finally {
    Pop-Location
    Remove-Item Env:KEYSTORE_PASSWORD, Env:KEYSTORE_FILE -ErrorAction SilentlyContinue
}
