"""Turn the web language files (www/locales/<lang>.js) into Android string resources.

The web app and the Android app share one set of texts. Edit or add www/locales/<lang>.js, then run

    python scripts/locales_to_android.py

and commit the res/values*/strings.xml files it writes. A new language shows up in the Android
language picker on the next build.

Keys keep their {placeholders}; the app fills them in itself (see Strings.kt), so translators never
deal with %1$s. Dots in keys become underscores: 'today.subDebt' -> R.string.today_subDebt.
"""
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / 'www' / 'locales'
RES = ROOT / 'android' / 'app' / 'src' / 'main' / 'res'
# Android still uses a few old language codes for its resource folders.
FOLDER_CODE = {'id': 'in', 'he': 'iw', 'yi': 'ji'}
ENTRY = re.compile(r"'([\w.]+)':\s*'((?:[^'\\]|\\.)*)'")


def read(path):
    text = path.read_text(encoding='utf-8')
    body = text[text.index('s: {'):]
    return {k: re.sub(r"\\(.)", r"\1", v) for k, v in ENTRY.findall(body)}


def xml_value(s):
    s = s.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
    s = s.replace('\\', '\\\\').replace("'", "\\'").replace('"', '\\"')
    if s[:1] in ('@', '?'):
        s = '\\' + s
    return s


def write(lang, strings):
    folder = 'values' if lang == 'en' else 'values-' + FOLDER_CODE.get(lang, lang)
    out = RES / folder / 'strings.xml'
    out.parent.mkdir(parents=True, exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             f'<!-- Generated from www/locales/{lang}.js by scripts/locales_to_android.py. Edit that file, not this one. -->',
             '<resources>']
    if lang == 'en':
        lines.append('    <string name="app_name" translatable="false">Allowance.</string>')
    for k, v in strings.items():
        fmt = ' formatted="false"' if '%' in v else ''
        lines.append(f'    <string name="{k.replace(".", "_")}"{fmt}>{xml_value(v)}</string>')
    lines.append('</resources>')
    out.write_text('\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    print('wrote', out.relative_to(ROOT), f'({len(strings)} strings)')


def main():
    base = read(SRC / 'en.js')
    write('en', base)
    for path in sorted(SRC.glob('*.js')):
        if path.stem == 'en':
            continue
        strings = read(path)
        # Only keys English has; anything untranslated falls back to English at runtime.
        write(path.stem, {k: v for k, v in strings.items() if k in base})


if __name__ == '__main__':
    main()
