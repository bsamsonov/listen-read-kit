# Changelog

Versions follow [Semantic Versioning](https://semver.org). Before 1.0 a minor version may change the API.

## 0.1.1 (2026-12-23)

- `docs/api/`: the classes and methods of each module, their contracts and examples.
- A TXT book in UTF-16 or UTF-32 with a byte order mark is read correctly.
- A book which declares no language is `ru` only if most of its letters are Cyrillic; before, one letter was enough.
- The dictionary finds abbreviations whose headword ends with a point, such as `etc.` and `et al.`.

## 0.1.0 (2026-12-23)

The first public version.

- `core`: word and phrase selection, base forms and common expressions, the offline dictionary, vocabulary entries,
  their TSV file and the shared settings.
- `text`: EPUB, FB2, HTML and TXT books with their table of contents.
- `anki`: cards in AnkiDroid.
- `ui`: the word card, settings, day and night themes, English and Russian interface.
- A Russian dictionary to bundle with an app; Ukrainian, German, French, Spanish and Polish dictionaries to download.
- `TranslationSource`: an app can add a translation source of its own to the word card and the settings.
- `TranslationLanguage`: the language in use, the one to offer on the first run and the screen to choose it.
- `Books.metadata`: the title and authors of a book without parsing its text.
- `tools/book_text.sh`: the text of a book as TSV.
- `WordCard.Config` with a builder; `SettingsSections.of`.
- The word card looks for AnkiDroid itself and saves on a thread apart from the dictionary.
- `example/`: an app with the word card and the settings.
- Android 10: the tests check that only `ui/Compat` uses newer APIs.
