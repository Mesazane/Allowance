# Makes the release signing key for the Android app, with the JDK that ships with Unity
# (any JDK 17+ works: set $env:JAVA_HOME to it).
#
#   powershell -ExecutionPolicy Bypass -File scripts\make-signing-key.ps1
#
# keytool asks you for a password. Remember it: you need it for every release, and if the key or the
# password is lost, phones can't update the app any more (they'd have to uninstall it first).
# The key is saved OUTSIDE the repo, in %USERPROFILE%\.allowance\allowance-release.jks. Back it up.

param(
    [string]$Out = "$env:USERPROFILE\.allowance\allowance-release.jks",
    [string]$Alias = 'allowance'
)
$ErrorActionPreference = 'Stop'

$javaHome = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Unity\Hub\Editor\6000.6.0f1\Editor\Data\PlaybackEngines\AndroidPlayer\OpenJDK' }
$keytool = Join-Path $javaHome 'bin\keytool.exe'
if (-not (Test-Path $keytool)) { throw "keytool not found at $keytool. Set JAVA_HOME to a JDK 17+." }
if (Test-Path $Out) { throw "$Out already exists. Delete or move it first if you really want a new key (a new key can't update installs signed with the old one)." }

New-Item -ItemType Directory -Force (Split-Path $Out) | Out-Null
& $keytool -genkeypair -keystore $Out -storetype PKCS12 -alias $Alias -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Allowance'
if ($LASTEXITCODE -ne 0) { throw 'keytool failed.' }

Write-Host ""
Write-Host "Key saved to $Out (alias: $Alias). Back this file up somewhere safe."
Write-Host ""
Write-Host "For GitHub Actions, add these repository secrets (Settings > Secrets and variables > Actions):"
Write-Host "  ANDROID_KEYSTORE_BASE64   the key as text; it's on your clipboard now"
Write-Host "  ANDROID_KEYSTORE_PASSWORD the password you just typed"
Write-Host "  ANDROID_KEY_ALIAS         $Alias"
[Convert]::ToBase64String([IO.File]::ReadAllBytes($Out)) | Set-Clipboard
Write-Host ""
Write-Host "Or with the GitHub CLI (it asks for the password itself):"
Write-Host "  [Convert]::ToBase64String([IO.File]::ReadAllBytes('$Out')) | gh secret set ANDROID_KEYSTORE_BASE64"
Write-Host "  gh secret set ANDROID_KEYSTORE_PASSWORD"
Write-Host "  gh secret set ANDROID_KEY_ALIAS --body $Alias"
