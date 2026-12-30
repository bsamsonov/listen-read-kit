# Changelog

Versions follow [Semantic Versioning](https://semver.org). Before 1.0 a minor version may change the API.

## 0.17.0 (unreleased)

- A translation given with `AiQuestion.answer` is marked on the card, "Added from ChatGPT", and Undo beside it removes it with one tap.
  If the word has an own translation already, the line under the field tells what it was.

### What an app has to do

- Nothing: only strings are new.

## 0.16.0 (2026-12-30)

- `WordCard.setOnAiQuestion` tells the app that the reader has taken a word to ChatGPT, and `AiQuestion.answer` puts a translation on
  the card as the reader's own, while the card still shows that word. An own translation made earlier is not replaced without a question.

### What an app has to do

- Nothing: without the call the card works as before. The card does not look at the clipboard.

## 0.15.1 (2026-12-29)

- Inside the word card only: the senses chosen, the word on its way to AnkiDroid and the late answers are followed by classes of their
  own, with tests which need no device. The card looks and works as before, and the API is the same.

### What an app has to do

- Nothing.

## 0.15.0 (2026-12-27)

- `Books.beginning(stream, fileName, characters)` reads a book with only the beginning of its text: a list of many books can tell what
  each of them is like without waiting for all of its text.

### What an app has to do

- Nothing: this is an addition.

## 0.14.0 (2026-12-26)

- Words are saved to AnkiDroid only. The words file `words.tsv` and its copy in Downloads are no longer written. The reader's own
  translations and their copy (`ownExportName`) stay as they are.
- `WordCard.Config.exportName`, `WordCard.wordsFile` and `WordTransfer` are removed, and with them the texts of the kit about the file.
- The word card has one button to save, "To Anki". Without AnkiDroid it is not there, and the close button takes its
  room and is filled; with AnkiDroid it is disabled until there is a
  translation. After a refused permission or an error it can be tapped again, and each tap without the permission asks for it.
  Android does not ask again after two refusals; then the card says where to allow it (`kit_no_permission_asked`).
  If the card has gone on to another word by the time AnkiDroid refuses one, a short message over the screen names the word and the reason.
- The Anki section of the settings has the row "Deck", or without AnkiDroid the row "Save words to Anki", which offers to install it.
  The number of words in the file and "Transfer to Anki" are gone.

### What an app has to do

- Remove the call of `exportName`, and any use of `WordCard.wordsFile`, `WordTransfer` or the removed texts.
- Tell the reader, where the app speaks of the words file, that words go to AnkiDroid only. The library does not remove the old
  words file or its copy in Downloads; the reader can import it into AnkiDroid by hand.

## 0.13.1 (2026-12-26)

- The question of the word card to ChatGPT asks for up to four main translations to copy, the one that fits the sentence first, instead of one:
  a single word was right for the sentence but did not give the whole meaning.

### What an app has to do

- Nothing.

## 0.13.0 (2026-12-26)

- `WordCard.setInsertsCopied` is removed, and with it the translation from ChatGPT that came to the card by itself. The card never looks at the
  clipboard again. The ChatGPT button stays, and so does the short translation to copy in its answer: paste it with the pencil.
  Own translations made that way before stay.
- The question of the word card to ChatGPT is half as long: two sentences a reader takes in at a glance.

### What an app has to do

- Remove the call of `setInsertsCopied`, its setting, and the clipboard from the privacy text.

## 0.12.0 (2026-12-26)

- `WordCard.setInsertsCopied(true)`: the short translation copied in ChatGPT is on the word card when the reader comes back: kept as the own translation, first and chosen,
  with Undo beside it. The card reads the clipboard only after a tap on its ChatGPT button, and takes only a text copied after it that
  looks like a translation. Off at first: without the call the card never looks at the clipboard.
- `BookListView.setFolderAction` is removed: no app used it.

### What an app has to do

- Nothing, if it does not want the translation from ChatGPT on the card. Otherwise call `setInsertsCopied`, with a setting for the reader,
  and mention the clipboard in its privacy text.
- Remove calls of `BookListView.setFolderAction`, if there are any.

## 0.11.1 (2026-12-26)

- The question of the word card to ChatGPT also asks for the short translation alone in a code block at the end: it has its own button
  to copy it, for the translation of the reader. The rest of the question is as before.

### What an app has to do

- Nothing.

## 0.11.0 (2026-12-26)

- `BookListView.setFolderAction` makes the folder above the books a row to tap, with an icon and the label of the action, in place of an
  icon without words in the header. Without the call the screen is as before.

### What an app has to do

- Nothing.

## 0.10.0 (2026-12-25)

- `tools/check_app.py` checks the sources of an app: it uses no internal class of the kit and forwards to the word card what the card
  has to know of.
- What apps took from internal classes is public: `TranslationSource.Request.onlineText()`, `MyMemorySource.SETTING`,
  `WordTransfer.toAnki` and `Words.strip`. The internal classes are as before.
- A translation corrected while AnkiDroid still takes the word is no longer followed by "Added": the earlier translation went there.
  A refusal of AnkiDroid is told as before.
- Each version says here what an app has to do when it moves to it, from 0.8.0 on.

### What an app has to do

- Run `python3 kit/tools/check_app.py` with all source folders of the app in its tests.
- In place of `OnlineAnswers.question` and `phrase` take `request.onlineText()`, of `Whitespace.strip` `Words.strip`, of
  `WordActions.transfer` with `WordsTsv` `WordTransfer.toAnki`, of the text `"mymemory"` `MyMemorySource.SETTING`.

## 0.9.0 (2026-12-25)

- While a translation is edited, the word card has only Cancel and Done below, in place of the save, close and translate buttons.
  Cancel brings the card and the reader's dictionary back to what they were before the edit, even if the app was left during it.
  Done and Back keep what was typed. The word is saved from the card, after the edit.
- `WordCard.onBack()` leaves an empty field the reader has tapped and returns `true`; before, the host closed the card.

### What an app has to do

- Nothing, if it calls `WordCard.onBack()` as 0.8.0 asks.

## 0.8.0 (2026-12-25)

- An own translation which could not be written, for example on a full phone, is no longer lost with its field: the card shows it
  again, and it is written when there is room.
- A note whose word was changed in the editor of Anki (`give&nbsp;up`, `don&#8217;t`) is recognized as the same word.
- What the card says when a file or the dictionary fails is in the language of the app, without the text of the exception, and
  the log has the exception without its message.
- The pencil in the word card opens the selected translation for editing and copying. It also lets the reader delete an own
  translation. The card finds own translations under dictionary headwords and offers an empty field when it has no translation.
- Done keeps the edit in the reader's dictionary. The save button sends the resulting selection to AnkiDroid or to the file.
  Hosts should call `WordCard.onBack()` before closing the card on Back and consume the event when it returns `true`.
- `WordCard.setLowRoom` returns `true` only while the translation field has focus; before, all the time it was open.

### What an app has to do

- On Back call `if (!card.onBack()) card.close();` in place of `card.close()`. To try: the pencil, Back, the card is still there, Back,
  the text.

## 0.7.1 (2026-12-24)

- An answer of `TranslationSource.translate` no longer closes the Own translation field when something is typed there. It may have been
  asked for before the field was opened, and with the question about AnkiDroid on the screen it was saved instead of the typed text.
- A word is recognized among the saved ones with either apostrophe (`don’t`, `don't`) and with any number of spaces inside a phrase:
  in `words.tsv`, in AnkiDroid and in the reader's own translations. The answer of MyMemory and the reader's correction of it were
  two notes before.

## 0.7.0 (2026-12-24)

- The "Own translation" button stands under the answer of a `TranslationSource` too, for a word or a phrase the dictionary lacks:
  the answer may be wrong. The reader's own translation is then shown instead, and the source is not asked again.
- `WordCard` takes its colors once, when it is created. In an activity that handles `uiMode` itself, a row added to an open card
  after a change between day and night had the colors of the new theme on the background of the old one, and could not be read.

## 0.6.0 (2026-12-24)

- `WordCard.Config.Builder.saveIsMain(true)` makes the save button of the card the filled and wide one, and the close button the
  pale and narrow one. When no translation has been found, only the translate button is filled. Without it the card is as before.
- `Words.at` is public: the word at a place in the text, or none.
- `TranslationLanguage.code` gives the code of the translation language in use, and `isInstalled` tells whether a language has
  its dictionary on the phone.
- The documentation says that the function of `modelNames` is called on worker threads, and that a host takes the note type of the
  card from `Config.modelName(lang)`.

## 0.5.0 (2026-12-24)

- `WordCard.Config.Builder.modelNames` gives the Anki note types of the translation languages names of the app's own, and
  `Config.modelName(lang)` returns the one in use. An app that moves to the kit keeps the note types its readers have, and the
  check for duplicates sees their old notes. Without it the names are as before.

## 0.4.1 (2026-12-24)

- The translation buttons open the small window of the Google Translate app with the text for every language of the reader. For a
  language other than Russian the app used to open empty. The window keeps its own languages: the reader chooses them there.

## 0.4.0 (2026-12-24)

- `MyMemorySource` hides fewer right answers. A line of the shared memory is shown when another line has the same stem, and a
  scientific word such as `protomolecule` or `spectrographic` when the dictionary or the memory supports its Russian or
  Ukrainian copy.
- A single line of the memory which nothing supports is shown apart, "nobody has checked it": none is chosen, and the word is saved
  without it unless the reader taps it. Indecent lines of the memory are dropped.
- `TranslationSource.Result` has `doubtful` for such translations. The constructor with two arguments stays.

## 0.3.0 (2026-12-24)

- `ui.MyMemorySource`: a ready `TranslationSource` that looks up words the dictionary lacks and selected phrases in the free online service
  MyMemory, and a switch for the settings screen. Nothing changes for an app that does not use it.
- The card of a word the dictionary lacks shows the parts of the word: `shirt` and `-less` for `shirtless`, `calorie` and
  `starve` for `calorie-starved`. A sense of a part can be chosen and saved.
- The dictionary finds more words written another way: `lookin'` as `look`, `aluminum` as `aluminium`.
- A plain text or an HTML book in windows-1252 that does not name its encoding keeps its accented letters: `café` was read
  with a Cyrillic letter at the end.
- `tools/get_dict.sh` checks the SHA-256 of the dictionary it downloads.
- `docs/api/signatures.txt` lists the public API, and the tests compare it with the code. Internal classes are marked
  `@Internal`; `tools/check_internal.py` finds their uses in an app.
- `docs/getting-started.md`: from an empty folder to the card of a tapped word. `example/build.sh` builds an APK.
- The documentation describes `WordCard.setLowRoom`, the theme an app needs and the members of `BookListView`; the example
  gives the card more room while a translation is typed.
- The examples of `docs/api` are whole files in `docs/api/examples`; the tests compile and run them. The example which sent the
  words file to AnkiDroid is gone: it used internal classes.

## 0.2.1 (2026-12-23)

- An old plain text whose lines end with a vertical tab opens again. A damaged file named `.html` is refused, also when
  its bytes happen to look like a tag.

## 0.2.0 (2026-12-23)

- `core.BookList`: the search and the sort orders of a list of books.
- `ui.BookListView`: the screen of a list of books with a sort menu and a search. `Ui.iconButton` and the icons
  `kit_ic_sort`, `kit_ic_refresh`, `kit_ic_folder` and `kit_ic_clear` are new. `Ui.header` takes `null` for no Back
  button, and its title stays on one line.
- The word card takes a translation of the reader's own where it has none (a phrase, a word which is not in the
  dictionary): "Own translation" opens a field, and the text goes to the file and to Anki as a translation of the
  dictionary does. So a phrase can now be saved.
- `WordActions.ownTranslation`, `WordActions.line`, `WordActions.canSave` and `WordCard.setLowRoom` are new. A host should use
  `android:windowSoftInputMode="adjustResize"` and call `setLowRoom` from its layout.
- The reader's translations are kept in `own_translations.tsv` even when the card is closed without saving a word.
  They appear first on the next tap and can be edited or deleted. `WordCard.ownFile(Context)`, `OwnTranslations`
  and the optional `WordCard.Config.Builder.ownExportName(String)` for a copy in Downloads are new.
- `Books.open` and `Books.metadata` throw `IOException` for a damaged EPUB which is no longer a ZIP, instead of showing
  its bytes as text.

## 0.1.4 (2026-12-23)

- All character names of HTML 4, such as `&oacute;` and `&Ouml;`, are read; before, only the most common ones were. The
  text of a book with the other names changes, and with it the number of its words.

## 0.1.3 (2026-12-23)

- `Books.supported` and `TocTree.Node.parent` are public. `TocTree.Node.hasChildren` can no longer be written.
- The word card no longer makes up a "not: ..." translation for a name such as `Unwin`: a capitalized word inside
  a sentence. `WordDict.lookup(word, name)` and `Words.isName` are new.
- `Words.range` throws `IndexOutOfBoundsException` at once for offsets outside the text.
- Anki: extra fields and card templates in the note type no longer stop saving, and the values go to the fields by
  name. Templates left unwritten by a failed creation are written again. A changed note type gives the new
  `AnkiResult.NOTE_TYPE_CHANGED`, and the card names the type and says what to do. A `switch` expression over
  `AnkiResult` without `default` needs the new case.
- Android 12 and later: a saved Day or Night choice, restored with a backup on a new phone, is applied again.
- `AnkiDroid.add` names the card templates after the language of the card; the `lang` of the constructor is not used.
- The settings screen ignores an answer to a permission request which it did not make.
- `TranslationSource.destroy()` is new: the word card calls it in `onDestroy` after `close()`.

## 0.1.2 (2026-12-23)

- HTML without an `<html>` tag is read as HTML when it starts with `<!DOCTYPE html>` or is named `.htm` or `.html`.
- An HTML book in windows-1251 which does not name its encoding is read correctly.
- A few broken characters no longer turn a whole UTF-8 text into windows-1251.
- `Books.open` and `Books.metadata` throw `IOException` for a PDF or another binary file instead of showing it as text.
- `TocTree.current` is right when the contents are not in the order of the text.
- A letter with a separate combining accent no longer splits a word, and the dictionary finds such a word.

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
