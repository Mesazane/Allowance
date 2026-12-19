// Adds the Jatah. home screen widgets to the generated Android project.
// Runs automatically after `npx cap sync` (see "capacitor:sync:after" in package.json). Safe to run more than once.
//
// Source files live in native/android/:
//   java/  copied into the app's package folder (package line set from capacitor.config.json)
//   res/   copied into android/app/src/main/res
// It also registers the two widgets in AndroidManifest.xml and adds the jatah://add link
// that the widget's + button uses to open Add spending.
import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync, copyFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

const main = join('android', 'app', 'src', 'main');
const manifestPath = join(main, 'AndroidManifest.xml');
if (!existsSync(manifestPath)) {
  console.log('[jatah] No Android project yet, skipping widget.');
  process.exit(0);
}
const src = join('native', 'android');
const appId = JSON.parse(readFileSync('capacitor.config.json', 'utf8')).appId;

function copyDir(from, to, transform) {
  mkdirSync(to, { recursive: true });
  for (const name of readdirSync(from)) {
    const a = join(from, name), b = join(to, name);
    if (statSync(a).isDirectory()) copyDir(a, b, transform);
    else if (transform) writeFileSync(b, transform(readFileSync(a, 'utf8')));
    else copyFileSync(a, b);
  }
}

copyDir(join(src, 'res'), join(main, 'res'));
copyDir(join(src, 'java'), join(main, 'java', ...appId.split('.')),
  code => code.replace(/^package [\w.]+;/m, `package ${appId};`));

let m = readFileSync(manifestPath, 'utf8');
if (!m.includes('JatahWidgetSmall')) {
  const receiver = (name, xml, extra = '') => `
        <receiver android:name=".${name}" android:exported="true" android:label="Jatah.">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />${extra}
            </intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/${xml}" />
        </receiver>`;
  const clock = `
                <action android:name="android.intent.action.TIME_SET" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />`;
  m = m.replace('</application>',
    receiver('JatahWidgetSmall', 'jatah_widget_small', clock) + receiver('JatahWidgetWide', 'jatah_widget_wide') + '\n    </application>');
  const link = `
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="jatah" />
            </intent-filter>
        `;
  m = m.replace(/(<activity[\s\S]*?)(<\/activity>)/, (_, body, close) => body.trimEnd() + '\n' + link + close);
  writeFileSync(manifestPath, m);
}
console.log('[jatah] Home screen widgets installed.');
