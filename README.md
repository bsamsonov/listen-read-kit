# Listen Read Kit

A Java toolkit for reading and listening apps with book parsing, English–Russian dictionary lookup,
vocabulary cards and AnkiDroid integration. It is built with JDK 17 and the Android SDK tools.

| Module | Contents | Android | Depends on |
|---|---|---|---|
| `core` | Word and phrase selection, lemmatization, dictionary, cards, book list search and sorting, TSV and shared settings logic | No | — |
| `text` | EPUB, FB2, HTML and TXT parsing, table of contents | No | `core` |
| `anki` | AnkiDroid content provider integration | Yes | `core` |
| `ui` | Word card, book list view, settings, theme and UI helpers | Yes | `core`, `anki` |

Packages are named `io.github.bsamsonov.listenreadkit.<module>`.

- [Getting started](docs/getting-started.md): from an empty folder to the card of a tapped word.
- [API documentation](docs/api/README.md): the classes and methods of each module.
- [`example/`](example): the smallest app, with its [build script](example/build.sh).

## Using the kit

From the application repository root, add the kit as a submodule.

```sh
git submodule add https://github.com/bsamsonov/listen-read-kit.git kit
git -C kit checkout v0.12.0
git add .gitmodules kit
```

The application stays on the commit it has recorded, whatever happens in the kit later. To move it to another version:

```sh
git -C kit fetch --tags
git -C kit checkout v0.12.0   # the version you need
git add kit
```

Do what the [changelog](CHANGELOG.md) of each version in between says under "What an app has to do", build and test the application, then commit.

Clone the application with `git clone --recursive`.
The dictionary and the build output inside `kit/` are ignored by the kit's own `.gitignore`.

For an Android app with its build script in `app/`, include the modules you need in its source paths.

```bash
SOURCES=(src ../kit/core/src ../kit/text/src ../kit/anki/src ../kit/ui/src)
```

Compile `../kit/ui/res` with `aapt2 compile --dir` and include the resulting ZIP alongside
the app resources in `aapt2 link`. Pass `--extra-packages io.github.bsamsonov.listenreadkit.ui`
to generate the kit's `R` class. All kit resource names start with `kit_`.
The Android modules target API 35 and support Android 10 (API 29) and later. [`example/build.sh`](example/build.sh) has
all the commands from the sources to a signed APK.

## Dictionary

The English–Russian WikDict data (from Wiktionary via DBnary, CC BY-SA 4.0) is downloaded and converted locally.
The download is 20 MB and needs `curl`; `dict.tsv` is 10 MB, about 3 MB in the APK.
The SQLite database and generated TSV are excluded from version control. From the application repository root, run:

```sh
bash kit/tools/get_dict.sh
mkdir -p kit/assets
python3 kit/tools/build_dict.py kit/dict/en-ru.sqlite3 kit/assets/dict.tsv
```

The application should run these steps when the dictionary is missing or needs rebuilding.
Link `../kit/assets` and `../kit/notices` with `aapt2 link -A` from `app/` to package the
dictionary as `assets/dict.tsv` and include its [license and attribution](notices/NOTICE.txt).

## Translation languages

Russian is built in. The catalog `dicts/dicts.tsv` lists downloadable English dictionaries for Ukrainian,
German, French, Spanish and Polish, with their versions, sizes and SHA-256 digests. The compressed files
are at https://github.com/bsamsonov/listen-read-kit/releases/download/dicts/.
Installed apps download from this address by file name: a new version gets a new name, a published file is never
changed or deleted.
To enable translation languages in a host app, add `-A ../kit/dicts` to `aapt2 link` so that
`assets/dicts.tsv` ships alongside `assets/dict.tsv`. Declare the Internet permission and the language
screen in the app manifest:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<!-- Inside application: -->
<activity android:name="io.github.bsamsonov.listenreadkit.ui.LanguageActivity"
    android:exported="false" />
```

The Translation section of settings then has a language row for choosing, downloading, updating and
deleting dictionaries. Without the catalog the kit uses Russian only. Each language has its own
Anki deck and note type, and transfer from the words file uses the language of each saved word.

## Translation buttons and missing entries

With the three-argument `WordCard(Activity, Runnable, Config)` constructor, dictionary entries are shown
with their selectable senses. If a word is absent, the card immediately shows "Not in the dictionary"
after the offline lookup, with the parts of the word if it has any (`shirt` and `-less` for `shirtless`), highlights **Translate word**, and allows saving to the words file with an
empty translation. An unknown phrase cannot be saved until it has a translation. **Translate word**,
**Translate phrase** and **Translate sentence** open the Google Translate app, or its website if the
app is unavailable. External translations do not populate the card.

The Translation settings section appears when the `sections()` of the host include
`SettingsSections.Section.TRANSLATOR`. It shows the dictionary language row when a catalog is available,
and the additional controls of `translationSettings()`. Without both the section is hidden.

`WordCard` also has a ChatGPT button that hands the tapped word or phrase and its sentence to the
ChatGPT app (falling back to `https://chatgpt.com/` in a browser); only the prompt text leaves the
device, and only on the user's tap. The question ends with a request for the short translation alone in a code
block, which ChatGPT shows with a button to copy it. With `setInsertsCopied(true)` the
translation copied there is on the card when the reader comes back, with Undo beside it; the card reads the clipboard only after a tap
on this button, and never without that call.

## Connecting the word card

[`example/`](example) is the smallest app with the card and the settings screen: a manifest, a reading
activity and a settings activity. `bash test.sh` builds it with [`example/build.sh`](example/build.sh).

| The host must | Otherwise |
|---|---|
| Build the configuration with `WordCard.Config.builder()`, every value set but the optional `ownExportName` | `build()` throws `IllegalStateException` |
| Put the card into the layout, and `card.buttons` (height `WRAP_CONTENT`) at the bottom of the screen | No save, close or translate buttons |
| Forward `onStart()`, `onStop()`, `onDestroy()` | A translation source is not resumed, closed or destroyed, lookups are not cancelled |
| Forward `onRequestPermissionsResult(requestCode)`; the card takes only `REQ_ANKI` | The word is not saved after the answer to the AnkiDroid question |
| On Back call `card.onBack()` and close an open card only when it returns `false` | Back leaves the screen, or closes the card while the reader edits a translation |
| Set `android:windowSoftInputMode="adjustResize"` and call `setLowRoom` from the layout, see [The keyboard](docs/api/ui.md#the-keyboard) | While a translation is typed, little of the card is seen on a small screen |
| Use a platform theme such as `@android:style/Theme.DeviceDefault.DayNight` | Dialogs and text fields do not match the day or night colors of the kit |
| Declare `com.ichi2.anki.permission.READ_WRITE_DATABASE` | Words go to the file only |
| Declare `<queries>` with the provider `com.ichi2.anki.flashcards` | On Android 11 and later AnkiDroid is not seen: words go to the file only |
| Declare `android.permission.INTERNET` | Dictionaries of other languages cannot be downloaded, `MyMemorySource` gives nothing |
| Declare `ui.LanguageActivity` | The language row of the settings crashes the app |
| Package `assets/dict.tsv` (see Dictionary) | The card shows an error instead of senses |

The card looks for AnkiDroid itself. `WordCard.prepare(context)` unpacks the dictionary before the first tap.
`Words.next`, `Words.heard` and `Words.range` give the `Words` for `card.open(words, source)`;
`source` is saved with the word.

For the settings screen, extend `ui.SettingsActivity`, implement `sections()`, `textSizeSp()`, `setTextSizeSp(float)`
and `wordCardConfig()`, and declare the subclass in the manifest. Other activities extend `ui.ThemedActivity` and
call `if (themeOverrideChanged()) recreate();` in `onResume()`: on Android 10 and 11 they do not follow a change of
the theme in the settings without it.

The `text` module reads a book with `Books.open(file)` or `Books.open(stream, fileName)`, and only its title and authors
with `Books.metadata(stream, fileName)`; the caller closes the stream.

## Data the kit keeps

Updates of an app must go on reading this data, and so must an older version of the app.

The preferences file `settings` (`WordCard.PREFS`):

| Key | Value |
|---|---|
| `deck`, `deck_<lang>` | The Anki deck named by the user, for Russian and for another language |
| `night` | `true` night, `false` day; absent: as the system |
| `dict_lang` | The chosen language of the translations; absent: `ru` |
| `dict` | When the app was installed or updated, as of the last unpacking of `dict.tsv` |

The preferences file `listen_read_kit_anki` has a key `unfinished_note_type_<id>` for each note type whose
templates could not be written. It is there only until they are.

`words.tsv` in the external files directory of the app is UTF-8, separated by tabs, with the header
`word ipa translation example source added status`. A row for Russian has these seven columns; a row for
another language has an eighth, the language code. Tabs and line breaks inside a value become spaces, `added`
is a date as `2026-01-31`, `status` is written as `new`. A duplicate is the same word, ignoring case,
the kind of apostrophe and extra spaces, in the same language: its row is not added again, an empty translation
is filled in, another one is left as it is.
Rows with other numbers of columns are not read, so columns cannot be added or moved.

After each save the file is copied to Downloads under the export name of the configuration, and the
earlier copies made by this installation of the app (also `name (1).tsv`) are removed. Copies that were renamed
or moved, and those of an earlier installation, are left.

The no-backup directory of the app holds `dict.tsv`, unpacked from the assets, and the downloaded dictionaries:
`dicts/en-<lang>.tsv` with `dicts/en-<lang>.info`. They can be made again and are not part of a backup.

Anki note types are named by `modelName` for Russian and `modelName (German)` and the like for other
languages; default decks follow the same rule with `defaultDeck`. The fields are `Word`, `IPA`, `Translation`,
`Example`, `Source`, the card templates `EN -> RU` and `RU -> EN` (with the code of the language). Renaming
any of them in a new version leaves the notes of earlier versions behind. In AnkiDroid the reader may add
fields and card templates; a note type without one of these names is not written to, and the card says so.

The built-in language is Russian: it needs no download and its names have no suffix.

## Public API and versions

The public API is what [docs/api/signatures.txt](docs/api/signatures.txt) lists: the public and protected members of the
classes, and the names of the resources. A test compares it with the code. To see what changed in the API between two versions:

```sh
git -C kit diff <old tag> <new tag> -- docs/api/signatures.txt   # versions after 0.2.1 have the file
```

Classes marked `@Internal` are public only because another module of the kit uses them. They may change or go in any version:

- `core`: `AnkiFormat`, `CardTranslations`, `CopiedTranslation`, `DictDownload`, `DictException`, `DictInfo`, `DictManifest`,
  `DictStore`, `DictVersion`, `DownloadsCopy`, `EntryOrder`, `OnlineAnswers`, `OnlineVariants`, `Progress`, `Retry`,
  `SaveTrouble`, `SenseGroups`, `SenseHint`, `TextSize`, `Trace`, `TranslationEdit`, `UnsavedTranslations`, `Whitespace`,
  `WordActions`, `WordParts`, `WordsTsv`.

`python3 kit/tools/check_app.py app/src` fails if your app uses one of these classes, or does not forward to the word card what
[the card has to know of](#connecting-the-word-card). Run it in the tests of the app, with all its source folders: the compiler
sees neither.

| | Patch version, 0.3.1 | Minor version before 1.0, 0.4.0 |
|---|---|---|
| Signatures | Do not change | May change; the changelog says what to do |
| Behavior in `docs/api` | Only corrections of errors | May change; in the changelog |
| Behavior called "currently" there, and internal classes | May change | May change |
| Data of installed apps, see above | Stays readable | Stays readable |

What is to be removed or renamed is first marked `@Deprecated`, with its replacement in the comment and in the changelog,
and goes no earlier than in the next minor version. New constants of an enum may appear in a minor version, so give a
`switch` a `default`.

Every version has a tag, `v0.1.0` and so on, and stays available: version tags are not moved or deleted, and the history of
`main` is not rewritten. Between versions `main` may change in any way, so take a version. The `dicts` tag holds the
dictionaries to download, it is not a version of the kit.

## Translation extension

The kit has one ready source, [`MyMemorySource`](docs/api/ui.md#mymemorysource): it looks up missing words and selected phrases in the free
online service MyMemory. No source is used unless the host passes it to the card.

A host can supply a source per reading activity using
`WordCard(Activity, Runnable, Config, TranslationSource)`. Implement the public interfaces
in `io.github.bsamsonov.listenreadkit.ui`:

- `TranslationSource.lookup(Request, Consumer<Result>)` optionally fills missing dictionary entries.
  The source returns a cancellable lookup with a loading message. Cached results can arrive immediately.
- `TranslationSource.translate(Request, Runnable, Consumer<Result>, Consumer<String>)` handles an
  explicit translation action, optionally supplying supplementary senses or a sentence translation for
  sense selection. Returning false delegates to the external translator.
- `TranslationSource.onStart()`, `onStop()`, `close()` and `destroy()` do nothing by default.
- Forward the activity's `onStart()`, `onStop()` and `onDestroy()` to the card. The card forwards
  lifecycle events, cancels outstanding lookups and dismisses translation UI when it closes or changes.
- Override `protected TranslationSettings translationSettings()` in the settings subclass to add
  controls to the Translation section. Its `create(Activity, SharedPreferences, RowFactory)` builds
  controls using the host's row style, and `refresh(String lang)` updates them on resume and language changes.
  The default hook returns null.

The interfaces document the main-thread callback and cancellation contracts. Sources can create
entries with `new WordDict.Entry(headword, senses)` and `new WordDict.Sense(pos, gloss, translations)`,
or use `WordDict.translated(word, translation)` for a single untagged sense.

## Book text for tools

`bash tools/book_text.sh <book>` prints the blocks of a book as TSV; the format is described in
`text/cli`, class `BookText`.

## Tests and license

Run `bash test.sh` with JDK 17 and Python 3. When the Android SDK is installed it also compiles the
Android modules with SDK Platform 35 and Build Tools 35.0.0 and checks against SDK Platform 29 that
only `ui/Compat` uses anything newer than Android 10.

Code is licensed under the [MIT License](LICENSE).
