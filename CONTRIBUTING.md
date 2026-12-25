# Contributing

## Translations

Koler and Kontacts share one set of texts:

- English: [`chooloolib/src/main/res/values/strings.xml`](chooloolib/src/main/res/values/strings.xml)
- Your language: `chooloolib/src/main/res/values-<language>/strings.xml`, for example `values-it` for Italian or `values-pt-rBR` for Brazilian Portuguese

### Find what is missing

Any `name` that is in the English file and not in your language's file shows in English in the app. Skip entries marked `translatable="false"`.

In Android Studio, right-click the English `strings.xml` and choose **Open Translations Editor** to see the gaps.

### Translate

1. Copy the missing entry from the English file into your language's file, before `</resources>`.
2. Change only the text between the tags. Keep `name` as it is.
3. Keep `%d` and `#31#` exactly as they are. `%d` becomes a number.
4. Write an apostrophe as `\'`, for example `l\'elenco`.
5. Keep brand names such as WhatsApp, Signal and Telegram.
6. In `<plurals>`, use the [plural forms of your language](https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html). Russian, for example, needs `one`, `few`, `many` and `other`. If `one` also covers numbers such as 21, keep `%d` in it.

Corrections to existing translations are welcome too.

### Send it

- With GitHub: open the file, press the pencil icon, edit it, and open a pull request. Use one pull request per language.
- Without GitHub: email the edited file to choolookulu@gmail.com with the language name in the subject.
