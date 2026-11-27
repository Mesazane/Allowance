# Releasing

Notes for whoever maintains the repo: how the APK and the web version get built and published.

## How it's wired

| File | What it does |
| --- | --- |
| `.github/workflows/android.yml` | Builds `allowance.apk` from `android/` on every push. A tag like `v2.0.1` also attaches it to a GitHub Release. |
| `.github/workflows/pages.yml` | Publishes `www/` to GitHub Pages on every push to `main`. |
| `android/` | The native app (Kotlin, Jetpack Compose). App id `com.allowance.budget`. |
| `www/` | The web app. `www/sw.js` is its offline cache. |
| `www/locales/` | All text, for both apps. `scripts/locales_to_android.py` turns it into Android `strings.xml`. |

## One-time setup

1. **Signing key secrets.** Repo → *Settings* → *Secrets and variables* → *Actions*:
   - `ANDROID_KEYSTORE_BASE64`: the keystore file encoded as text
   - `ANDROID_KEYSTORE_PASSWORD`: its password
   - `ANDROID_KEY_ALIAS` (optional): the key alias, `allowance` if left out

   Without them the workflow still builds, but signs with a throwaway debug key, so that APK can't update an existing install.
2. **Pages.** *Settings* → *Pages* → *Source*: **GitHub Actions**. The repo must be public on a free account. The site ends up at `https://<user>.github.io/Allowance/`.

## Shipping a new version

1. Make your changes. Text changes go in `www/locales/*.js`; run `python scripts/locales_to_android.py` afterwards.
2. If anything in `www/` changed, bump `VERSION` at the top of `www/sw.js` (`allowance-v2`, `allowance-v3`, …). Otherwise installed web copies keep showing the cached old app.
3. Commit and push to `main`. The web version updates within a minute.
4. On GitHub: *Releases* → *Draft a new release* → new tag `v2.0.1` → *Publish*. The workflow attaches `allowance.apk` to it a few minutes later, with the tag as its version name.

The APK's internal version number is the workflow run number, so every build counts as newer than the last.

## The signing key

Android only installs an update if it's signed with the same key as the installed app. Lose the key and every user has to uninstall (losing anything they haven't backed up) and reinstall.

- Never commit the `.jks` file (`.gitignore` blocks it).
- Keep a backup of it and its password outside your computer.

### Making your own key

On Windows, with the JDK that ships with Unity (or any JDK 17+ in `JAVA_HOME`):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\make-signing-key.ps1
```

It asks for a password, saves the key to `%USERPROFILE%\.allowance\allowance-release.jks` (outside the repo), puts the base64 text for `ANDROID_KEYSTORE_BASE64` on your clipboard and prints the `gh secret set` commands.

Elsewhere:

```bash
keytool -genkeypair -keystore allowance-release.jks -storetype PKCS12 -alias allowance \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Allowance"
base64 -w0 allowance-release.jks        # macOS: base64 -i allowance-release.jks
```

If you fork this, also change `applicationId` in `android/app/build.gradle.kts` so your app doesn't collide with this one.

## Building on your own PC

Needs a JDK 17+ and an Android SDK with platform 36 and build-tools 36.0.0. The ones inside Unity 6
(`<Unity>\Editor\Data\PlaybackEngines\AndroidPlayer\OpenJDK` and `...\SDK`) work:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build-apk.ps1
```

It uses `JAVA_HOME` / `ANDROID_HOME` if they're set (falling back to Unity's), signs with your key if
`%USERPROFILE%\.allowance\allowance-release.jks` exists (asking for its password), and writes `allowance.apk`
in the repo root. Install it with `adb install -r allowance.apk`, or copy it to the phone.

Or open the `android/` folder in Android Studio and press Run, or run `android\gradlew.bat assembleDebug`.
