# Allowance.

A budget tracker with just what you need, nothing more, nothing less. No accounts, no bank links, and your data never leaves your phone.

A fork of [d4nzk/jatah](https://github.com/d4nzk/jatah), with a native Android app, a Liquid Glass look, colour themes and English / Bahasa Indonesia. It installs next to Jatah (its own app id, `com.allowance.budget`), so you can compare the two. The screenshots below are from Jatah; the layout is the same.

<p align="center">
  <img src="docs/screenshots/today-safe.png" width="200" alt="Today screen with money left for today, marked Safe">
  <img src="docs/screenshots/today-low.png" width="200" alt="Today screen with little money left, marked Running low">
  <img src="docs/screenshots/today-debt.png" width="200" alt="Today screen below zero, marked In debt">
</p>
<p align="center">
  <img src="docs/screenshots/history.png" width="200" alt="History screen listing each day's spending and balance">
  <img src="docs/screenshots/add.png" width="200" alt="Add spending sheet with the number keypad open">
  <img src="docs/screenshots/today-dark.png" width="200" alt="Today screen in dark mode">
</p>

## How it works

You give yourself an allowance every day, and whatever you don't spend carries over.

- **Budget**: what you live on, per month, per semester or per year. Rp6.000.000 every 6 months becomes Rp1.000.000 a month.
- **Recurring payments**: subscriptions and bills. Monthly ones come out on the 1st. Longer ones are spread out by default, so a Rp180.000 yearly fee sets aside Rp15.000 every month (or take it all at once in the month it's due, if you prefer).
- **Daily budget**: what you get each day, say Rp20.000. Skip spending for 3 days and you have Rp60.000.
- **Available today**: everything you've been given so far this month, minus everything you've spent.
- **Overspend?** You go negative, and tomorrow's allowance pays it back first.
- **Starting mid-month?** Tell it how much you have left, and it plans the rest of the month around that. Your normal budget starts on the 1st.
- **Got extra money?** Add it under *Money in* and choose: spread it over the rest of the month, or put it all on today (it pays back any debt first).
- **Changed your daily budget?** It counts from today. Days that already happened keep the budget they had.
- **Made a mistake?** *Setup → Recent changes* lets you undo any of your last 20 changes.

The app also suggests a daily budget (what's left after recurring payments ÷ days in the month, rounded down to the thousand), and the 🔔 bell lets you know when payments come out, when something's due next month, when your daily budget won't fit, and when it's time for a backup.

The thin inner ring shows how much of the month's budget is left. The thick outer ring shows today's money (what you carried over plus today's allowance). It starts each day full and empties as you spend:

| | |
| --- | --- |
| 🟢 **Safe** | More than a third of today's money is left. |
| 🟠 **Running low** | Less than a third of today's money left (or less than a third of a day's budget). |
| 🔴 **In debt** | You're below zero. The ring shows how much of tomorrow you've already used. |

## Get it

**Android**: download `allowance.apk` from the [latest release](https://github.com/Mesazane/Allowance/releases/latest) on your phone and open it. Android will ask you to allow installing apps from your browser the first time. New versions install over the old one and keep your data.

**iPhone, or any phone**: open **[mesazane.github.io/Allowance](https://mesazane.github.io/Allowance/)**.
- iPhone: in Safari, tap *Share* → *Add to Home Screen*.
- Android: in Chrome, tap *⋮* → *Install app*.

It gets its own icon, opens full screen and works offline.

## Make it yours

*Setup → Appearance* (also a step in the first-time setup):

- **App style**: *Material* or *Liquid Glass*. Liquid Glass turns the tab bar into a floating glass capsule and makes cards, sheets, the keypad, dialogs and notifications translucent glass over a soft colour field. Where it can, the glass also bends what's behind its edges like a lens:
  - Android app: full effect on Android 13+ (refraction, colour fringes, rim light, blur), blur only on Android 12, a frosted tint on older phones.
  - Web: refraction in Chrome and other Chromium browsers, frosted blur in Safari and Firefox.
- **Colors**: the Android app follows your wallpaper (Material You, Android 12+) or uses the original Latte palette. The web version has six colour themes plus a custom colour picker.
- **Language**: English or Bahasa Indonesia, or follow the phone.

## Your data

- Everything is stored on your phone only. There's no server, no account, no analytics, and nothing is sent anywhere.
- Because of that, nobody can recover your data for you. Use **Setup → Copy backup** now and then and keep the text somewhere safe. **Restore backup** brings it back on any phone.
- The Android app and the web version keep separate data. Backups work in both directions, so use backup and restore to move between them (a Jatah backup restores here too).

## Built with

- **Android** (`android/`): Kotlin and Jetpack Compose with Material 3, no WebView. The Liquid Glass effect is an AGSL shader drawn over a recording of what's behind each glass piece (`ui/Glass.kt`), following the technique of [QWEA0/Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android).
- **Web** (`www/`): plain HTML, CSS and JavaScript in a single file (`www/index.html`), with no framework and no build step. Liquid Glass there is CSS `backdrop-filter` plus an SVG displacement filter.
- GitHub Actions builds the APK and publishes the web version.

## Languages

All text lives in `www/locales/<language>.js`, shared by both apps. To add a language:

1. Copy `www/locales/en.js` to `www/locales/<code>.js` and translate the values (keep the `{placeholders}`).
2. Web: add a `<script src="locales/<code>.js">` line in `www/index.html` and the file to `SHELL` in `www/sw.js`.
3. Android: run `python scripts/locales_to_android.py`. It writes `android/app/src/main/res/values-<code>/strings.xml`, and the language shows up in the picker on the next build.

## Running it yourself

- Web: open `www/index.html` through any local web server (for example `python -m http.server --directory www`).
- Android: open the `android/` folder in Android Studio and press Run.

If you fork this and want your own APK, you'll need your own signing key. See [docs/RELEASING.md](docs/RELEASING.md).

## AI Usage Transparency

This project was fully built by Claude with my own prompts. I didn't build any of the code, but i take all of the responsibility for the app and bugs inside the app.