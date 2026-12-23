# Localization

The texts of the app come from the String Catalogs of the iOS app. `convert.py` turns them into Compose Multiplatform
resources in `shared/core/resources`, in 14 languages.

```bash
python3 tools/localization/convert.py            # needs the iOS repository next to this one, or --ios-repo <path>
python3 tools/localization/convert.py --check    # fails if the committed files are out of date
python3 tools/localization/convert.py --verify   # checks the committed files alone (CI)
python3 -m unittest discover -s tools/localization
```

Running it twice changes nothing. Never edit a generated `strings.xml`.

`system_strings.py` then copies the few texts that Android itself shows, in the launcher and in the widget picker, to
Android resources: the system cannot read Compose resources.

## Files

| File | Written by | What it holds |
|---|---|---|
| `keys.json` | the script | iOS key → resource name. A name never changes once it is here, even if its key disappears |
| `android_overrides.json` | hand | iOS key → Android wording per language, or `null` to leave the key out |
| `reviewed.json` | hand | keys that may keep a word of the iOS world, because they are about an Apple product |
| `sentence_case.json` | hand | exceptions of the sentence case rule |
| `REPORT.md` | the script | missing translations, Android wording not translated yet, dropped texts |

## Rules

- **Names.** A key that is an identifier keeps it (`now.widget.live` → `now_widget_live`). A key that is a sentence
  gives its first words, up to 40 characters. A name that is taken gets four letters of a hash. The catalogs of the
  widget and of the notifications have the prefixes `widget_` and `notification_`.
- **Arguments.** `%@` and `%lld` become `%1$s` and `%1$d`, always numbered. A translation whose arguments differ from
  English is dropped and reported.
- **Plurals** become `<plurals>`. A plural inside a longer text becomes a resource of its own
  (`<name>_<argument>`), passed as an argument: `UiText.of(Res.string.x, UiText.of(Res.plurals.x_total, 12))`.
- **Missing translations** are left out of the file of the language, so the app shows the English text.
- **iOS wording** (Face ID, Keychain, Lock Screen…) stops the conversion until the text has an Android wording in
  `android_overrides.json` or is listed in `reviewed.json`. An override replaces the text in all languages: a
  language it does not have shows English, never the iOS wording.
- **Sentence case, English only.** iOS writes titles, buttons and menu items in Title Case, Material does not. A
  text whose words all start with a capital becomes sentence case, and texts that quote it follow. In
  `sentence_case.json`, `proper_names` keep their capitals, `texts` are written as given, and `not_quoted` are titles
  that other texts use as the name of something in another product.

## Languages

`en` is `values`, `pt-BR` is `values-pt-rBR`, `pt-PT` is `values-pt` (every other Portuguese), `es` is `values-es`,
`es-MX` is `values-es-rMX`. Compose resources cannot select by script, so `zh-Hant` is written to `zh-rTW`, `zh-rHK`
and `zh-rMO`. A new language also goes into `androidApp/src/main/res/xml/locales_config.xml`.

## A text that only Android has

Write it by hand in `values*/strings_android.xml`, next to the generated file, with a name that starts with
`android_`. `--verify` checks these files too.
