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
| `translations/<language>.json` | hand | resource name → text, or `{"one": …, "other": …}`: what the iOS catalog does not have |
| `same_as_english.json` | hand | texts that may be the same as in English, for all languages or for one |
| `REPORT.md` | the script | missing translations, Android wording not translated yet, dropped texts |

## Rules

- **Names.** A key that is an identifier keeps it (`now.widget.live` → `now_widget_live`). A key that is a sentence
  gives its first words, up to 40 characters. A name that is taken gets four letters of a hash. The catalogs of the
  widget and of the notifications have the prefixes `widget_` and `notification_`.
- **Arguments.** `%@` and `%lld` become `%1$s` and `%1$d`, always numbered. A translation whose arguments differ from
  English is dropped and reported.
- **Plurals** become `<plurals>`. A plural inside a longer text becomes a resource of its own
  (`<name>_<argument>`), passed as an argument: `UiText.of(Res.string.x, UiText.of(Res.plurals.x_total, 12))`.
- **Translations of this repository.** An entry of `translations/<language>.json` wins over the text of iOS and over
  `android_overrides.json`. It is written as in the app: `%1$s` and `%2$d`, with the numbers of English when the order
  changes. Correct a text of a language here, never in the generated file.
- **When an English text changes**, change its translations too: nothing detects a translation that is out of date.
- **Missing translations** are left out of the file of the language, so the app shows the English text. `--verify`
  fails when there is one.
- **iOS wording** (Face ID, Keychain, Lock Screen…) stops the conversion until the text has an Android wording in
  `android_overrides.json` or is listed in `reviewed.json`. An override replaces the text in all languages: a
  language it does not have takes the text of `translations/`, never the iOS wording.
- **Sentence case, English only.** iOS writes titles, buttons and menu items in Title Case, Material does not. A
  text whose words all start with a capital becomes sentence case, and texts that quote it follow. In
  `sentence_case.json`, `proper_names` keep their capitals, `texts` are written as given, and `not_quoted` are titles
  that other texts use as the name of something in another product. `--verify` fails for a label with any other capital
  inside: write it in sentence case, or add the name to `proper_names` (a phrase that quotes a button or a tab of
  this app: to `capitals`).

## The check

`convert.py --verify` runs in CI and with the unit tests, in less than a second. In every language, for the generated
texts and for `strings_android.xml`, it asks for:

- every text of English, and no other;
- the placeholders of English (`%1$s`, `{actor}`), of the same type. `one` may leave the number out, but not in Russian,
  where it is also used for 21 and 31;
- the plural forms of the language: `one`, `few`, `many` and `other` in Russian, `other` in Japanese, Korean and
  Chinese, `one` and `other` in the others;
- no empty text, and no text equal to the English one unless `same_as_english.json` has it.

It also fails when the files of `system_strings.py` are out of date.

## Languages

`en` is `values`, `pt-BR` is `values-pt-rBR`, `pt-PT` is `values-pt` (every other Portuguese), `es` is `values-es`,
`es-MX` is `values-es-rMX`. Compose resources cannot select by script, so `zh-Hant` is written to `zh-rTW`, `zh-rHK`
and `zh-rMO`. A new language also goes into `androidApp/src/main/res/xml/locales_config.xml`.

## A text that only Android has

Write it by hand in `values*/strings_android.xml`, next to the generated file, with a name that starts with
`android_`, in all the languages: `--verify` fails while one is missing. Take a text that nobody uses any more out of
all of them.
