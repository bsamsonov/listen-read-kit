# `core`: words, dictionary, cards

`core` finds the tapped word, its sentence and the expressions around it, looks them up in an offline
English dictionary, and describes vocabulary cards. The package is
`io.github.bsamsonov.listenreadkit.core`. It is plain Java: it needs no Android and no other module of the kit.
Add `core/src` to the source paths of the build, see [Using the kit](../../README.md#using-the-kit).

## At a glance

| Class | What it is for |
|---|---|
| `Words` | A word or a selection in a text, its sentence and possible expressions |
| `WordDict` | Offline lookup in a dictionary file, including inflected forms |
| `WordDict.Entry`, `WordDict.Sense` | A headword and its senses |
| `BookList`, `BookList.Sort` | Search and sort orders of a list of books |
| `Card` | One vocabulary card |
| `AnkiResult` | What happened when a card was sent to AnkiDroid |
| `WordTransfer` | Sends the saved words to AnkiDroid |
| `TargetLang` | Names of decks, note types and preference keys for a translation language |
| `SettingsSections` | The sections shown by the settings screen |

## `Words`

A `Words` is an immutable range of a `String`. The host gets one and passes it to the word card
(see [Connecting the word card](../../README.md#connecting-the-word-card)) or uses it directly.

| Field | Meaning |
|---|---|
| `text` | The whole text the range belongs to |
| `start` | First offset of the range |
| `end` | Offset after the last one |

All offsets are UTF-16 indexes, as in `String.substring`.

### What a word is

A word is a run of letters and digits with their combining marks. An apostrophe (`'` or `’`) or a hyphen-minus (`-`) is part of it only
between two letters or digits. So `dogs'` gives `dogs`.

Every other character ends a word. Currently this includes:

- other apostrophes such as `‘` or the full-width `＇`, and other hyphens such as U+2010;
- the soft hyphen;
- letters outside the Basic Multilingual Plane.

Remove soft hyphens from your own text first if it may contain them.

### Getting a range

| Method | Result |
|---|---|
| `next(text, from)` | The first word that ends after `from`. It may begin before `from`. `null` if there is none. |
| `at(text, offset)` | The word at `offset` or right before it, for a tap on the last half of a letter. `null` if there is none. |
| `heard(text, offset)` | The token at `offset`, with hyphenated words split: `well-fed` is `well` and `fed`. Outside a word, the next word. `null` if `offset` is outside the text or no word follows. |
| `range(text, start, end)` | A selection of one or more words. |

`heard` is meant for offsets that come from an audio sync map.

`range` throws `IndexOutOfBoundsException` if `start` is negative, `end` is past the text or before `start`.
It does not check the word edges: `start` must be the start of a word and `end` the end of a word, other values
give wrong results.

### Using a range

| Method | Result |
|---|---|
| `word()` | The text from `start` to `end` |
| `isPhrase()` | `true` if the range is longer than the word at `start` |
| `isName()` | `true` if the range starts with a capital, has a small letter and is not at the start of a sentence or of quoted speech |
| `sentence()` | A new `int[] {start, end}` of the sentence, without surrounding white space, `end` exclusive |
| `expressions()` | Dictionary queries around the range, see below. Never `null`. |
| `in(newer)` | The same word in a changed version of the text, or `null` |

`sentence()` uses the sentence `BreakIterator` for the US locale. A dot after `Mr`, `Mrs`, `Ms`, `Dr`, `St`,
`Jr`, `Sr` or `Prof` does not end a sentence.

`expressions()` returns lower-case strings without duplicates.

- For a single word: runs of three and then two words that contain it. The word itself is **not** in the list,
  so look it up separately. The first word of each run also appears in its possible base forms.
  These are guesses, and some are not real words.
  Neighbours count only if they are separated by ordinary spaces (U+0020). Punctuation, a line break or a
  no-break space stops the run. The list can be empty.
- For a phrase: the phrase with its white space collapsed, then the same phrase with base forms of its first word.

`in(newer)` is for text that is revised while a card is open, such as a live transcript. If `newer` equals
`text`, it returns the same object. Otherwise it looks for one word equal to `word()`, ignoring case and
treating `’` as `'`. Of several matches the one with the same neighbours wins, then the nearest to the old
`start`. It compares whole words, so when the text has changed it returns `null` for a selection of several
words and for a part of a hyphenated word such as `heard` gives.

```java
int offset = text.indexOf("ave up");                    // where the tap or the highlight is
Words word = Words.next(text, Math.max(0, offset - 1));
if (word == null) throw new AssertionError("no word");
int[] s = word.sentence();                              // {start, end}, end exclusive
String sentence = text.substring(s[0], s[1]);
List<String> expressions = word.expressions();          // "give up" is among them
```

Here `text` is `"Mr. Lee gave up. He didn’t look well-fed."`.

A selection and a revised text:

```java
int from = text.indexOf("gave");
Words selection = Words.range(text, from, from + "gave up".length());
```

```java
String newer = "Then Mr. Lee gave up. He didn’t look well-fed.";
Words moved = word.in(newer);                           // null if the word is gone
```

### Helpers

| Member | Meaning |
|---|---|
| `isEnglish(language)` | The language tag starts with `en`, in any case. `language` must not be `null`. |
| `strip(text)` | `text` without white space around it, as `String.strip` of Java 11, which Android has since version 13 only. `text` must not be `null` |
| `canTranslate(language, word)` | For a non-empty tag, `isEnglish(language)`. For an empty tag, `true` if `word` has a Latin letter. |
| `ABBREVIATION` | A `Pattern` for a text that ends with one of the abbreviations above and its dot |

## `WordDict`

`WordDict` reads the dictionary file built as described in [Dictionary](../../README.md#dictionary), or a
downloaded dictionary of another language ([Translation languages](../../README.md#translation-languages)).

| Constructor | Meaning |
|---|---|
| `WordDict(File tsv)` | For the built-in Russian dictionary |
| `WordDict(File tsv, String negation)` | `negation` is the prefix for translations made from an `un-` word, in the language of the file |

Both throw `IOException` if the file cannot be opened or mapped.

### File format

The file is UTF-8 with `\n` line ends and no header. Each line is one sense with five tab-separated fields:
key, headword, part of speech, gloss, translations. The key is the lower-case headword with straight
apostrophes and composed letters (NFC). Lines must be sorted by the unsigned bytes of the key, because the search is binary.
The order is not checked: in an unsorted file words are not found.

### `lookup(word)` and `lookup(word, name)`

`lookup(word)` is `lookup(word, false)`. Pass `name = true` for a word which is a name in its text, such as
`words.isName()` of a tapped word: then no translation is made up from an `un-` word (step 3 below), so `Unwin`
is not "not: win". A word in the dictionary is found as usual. The rule goes by capitals only: an `un-` word of
a title in title case is taken for a name too.

`lookup` first normalizes the query: composed letters (NFC), lower case, straight apostrophes, outer punctuation removed.
The query can be a word or an expression. It then returns:

1. the entry of the word as written, and entries of its possible base forms (plurals, verb forms,
   comparatives, irregular forms, some British spellings);
2. if there is nothing, the entry of the query with a point added (`etc.`, `et al.`);
3. if there is still nothing, and the query is a single word starting with `un`, one entry under that word, made
   from the word without `un`. Its translations get the `negation` prefix and its non-empty glosses get `not: `;
4. if there is still nothing, looser matches: stems of other parts of speech.

The order of entries and senses is adjusted by rules for English. For a verb form, verb senses come first.
For a few words such as `found` or `saw`, the base verb comes before the word as written. Do not assume that
the first entry has the query as its headword.

The result is never `null`. It is empty if nothing matches, and for a `null` or blank query. Do not modify the list:
currently it is unmodifiable in some cases. `lookup` throws `IOException` when it meets a broken line.

### `Entry`, `Sense` and `translated`

| Member | Meaning |
|---|---|
| `Entry.headword` | The headword with its original capitals |
| `Entry.senses` | An unmodifiable list, in display order |
| `Sense.pos` | Part of speech such as `noun`, `verb`, `adjective`; empty if unknown |
| `Sense.gloss` | English explanation of the sense; may be empty |
| `Sense.translations` | The translations as one string; in the kit's dictionary file they are separated by commas |
| `new Entry(headword, senses)` | Copies the list. The list and its elements must not be `null`. |
| `new Sense(pos, gloss, translations)` | Stores the values as given. Pass empty strings, not `null`. |
| `WordDict.translated(word, translation)` | An entry with one sense without `pos` and `gloss`. Trims both values and joins the lines of the translation. `null` if either is `null` or blank. |

`Entry` and `Sense` do not override `equals`.

### Example

This method searches for the expressions around a word and then for the word:

```java
static List<WordDict.Entry> find(WordDict dict, Words word) throws IOException {
    List<String> queries = new ArrayList<>(word.expressions());
    queries.add(word.word());
    Map<String, WordDict.Entry> found = new LinkedHashMap<>();
    for (String query : queries) {
        for (WordDict.Entry entry : dict.lookup(query)) found.putIfAbsent(entry.headword, entry);
    }
    return new ArrayList<>(found.values());
}
```

The word card also reorders the result by context. That step is internal to the kit.

An entry from your own translation source:

```java
WordDict.Entry own = WordDict.translated(" zebra ", "das\nZebra");
```

```java
WordDict.Entry made = new WordDict.Entry("zebra", List.of(new WordDict.Sense("noun", "", "Zebra")));
```

See [Translation extension](../../README.md#translation-extension) for where such entries go.

### Contracts

- The constructor and `lookup` read the disk. Do not call them on the main thread.
- The file is memory-mapped, so it is not loaded into the Java heap. A file must be smaller than 2 GB.
- There is no `close()`. The mapping is released when the object is garbage-collected.
- Do not rewrite or truncate the file while a `WordDict` uses it. To update it, write a new file, rename it
  over the old one and create a new `WordDict`.
- Currently `lookup` changes no shared state, so one instance can serve several threads.

## `OwnTranslations`

A separate UTF-8 TSV dictionary of the reader's translations. Create it with `new OwnTranslations(File)`.
Its first line is `own-translations\t1`, followed by the column names `word\tlang\tpos\ttranslations\tchanged`.
The last column holds an ISO date. Several rows of the same word and language hold its senses in file order.

| Member | Behavior |
|---|---|
| `find(String word, String lang)` | Returns a `WordDict.Entry` with empty glosses, or `null` if absent. Skips malformed rows |
| `put(String word, String lang, String translation, LocalDate changed)` | Replaces the senses with one untagged sense or adds a new word. Returns true if an earlier, different translation was replaced. Blank or unchanged translations leave the file intact |
| `remove(String word, String lang)` | Removes the senses of this word in this language |

Words are compared on one line, ignoring case and the difference between straight and typographic apostrophes.
The language is compared exactly. All three methods may throw `IOException`, including for an unknown file version.
They perform disk I/O under a class-wide lock. Mutations preserve the bytes of other rows and replace the file atomically.

## `Card`

One vocabulary card, plain text without HTML. All fields are public and final:
`word`, `ipa`, `translation`, `example`, `source` and `lang`, the language of the translation.

| Constructor | Meaning |
|---|---|
| `Card(word, ipa, translation, example, source)` | `lang` is `ru` |
| `Card(word, ipa, translation, example, source, lang)` | `lang` is two or three lower-case Latin letters |

The six-argument constructor throws `IllegalArgumentException` for another `lang`, including `null` and tags
such as `de-DE`. The other fields are not checked; use an empty string for a value you do not have.
AnkiDroid does not accept a card with a blank word or translation.

`Card` does not override `equals`. For sending cards see [the `anki` module](anki.md) and
[Data the kit keeps](../../README.md#data-the-kit-keeps).

## `AnkiResult`

The result of adding a card with `AnkiDroid.add` of the `anki` module.

| Value | Meaning |
|---|---|
| `ADDED` | The note was added |
| `DUPLICATE` | The note type already has this word, ignoring case, the kind of apostrophe and extra spaces |
| `NO_ANKIDROID` | AnkiDroid is not available to the app |
| `NO_PERMISSION` | The app does not have the AnkiDroid permission |
| `FAILED` | Any other failure, for example a blank translation |
| `NOTE_TYPE_CHANGED` | The note type lacks a field or a card template of the kit |

```java
static String report(AnkiResult result) {
    return switch (result) {
        case ADDED -> "Added";
        case DUPLICATE -> "Already in Anki";
        case NO_ANKIDROID -> "AnkiDroid is not installed";
        case NO_PERMISSION -> "No access to AnkiDroid";
        case FAILED -> "AnkiDroid did not take the card";
        case NOTE_TYPE_CHANGED -> "The note type was changed in AnkiDroid";
    };
}
```

## `WordTransfer`

`WordTransfer.toAnki(File words, Function<Card, AnkiResult> add)` reads `words.tsv` and calls `add` for each word with a translation.
It blocks, so call it on a background thread; `add` usually calls `AnkiDroid.add`. A missing file has no words, a failure to read
it throws `IOException`. It returns `Counts`:

| Component | Meaning |
|---|---|
| `added()`, `duplicates()` | Answers `ADDED` and `DUPLICATE` |
| `skipped()` | Words without a translation and lines which cannot be read |
| `stopped()` | `true` if `add` gave any other answer: the rest was not tried, since it would fail the same way |

## `TargetLang`

Static helpers for the language of the translations. A language is a code such as `ru`, `de` or `uk`.
Russian is built in and its names have no suffix. The stored keys and names are a compatibility contract, see
[Data the kit keeps](../../README.md#data-the-kit-keeps).

| Member | Meaning |
|---|---|
| `BUILT_IN`, `BUILT_IN_NAME` | `ru` and the name of Russian in Russian |
| `PREF`, `PREF_DECK` | Preference keys `dict_lang` and `deck` |
| `isBuiltIn(lang)` | `lang` is `ru`; `false` for `null` |
| `suggested(phone, downloadable)` | The first code of `phone` that is `ru` or is in `downloadable`; `null` if none |
| `deckKey(lang)` | `deck`, or `deck_<lang>` |
| `isDeckKey(key)` | `key` is `deck` or starts with `deck_` |
| `defaultDeck(base, lang)` | `base`, or `base (German)` and the like |
| `deck(settings, base, lang)` | The stored deck name if there is one, else the default. A stored value must be a `String`. |
| `model(base, lang)` | The note type name, built like the default deck |
| `templates(lang)` | A new array with the two card template names, `EN -> DE` and `DE -> EN` for `de` |
| `english(lang)` | The English name of the language, from `java.util.Locale` |

`lang` is not validated here. Pass the codes used by `Card`.

A host that sends cards itself uses the same names as the kit:

```java
Card card = new Card("give up", "", "aufgeben", "She gave up.", "Book, chapter 1", "de");
Map<String, ?> settings = Map.of();                        // on Android: preferences.getAll()
String deck = TargetLang.deck(settings, "Reading", card.lang);   // "Reading (German)"
String model = TargetLang.model("My notes", card.lang);          // "My notes (German)"
```

The preferences are the file named by `WordCard.PREFS`.

## `SettingsSections`

Returned by `sections()` of a `ui.SettingsActivity` subclass to say which sections the screen has.

| Member | Meaning |
|---|---|
| `of(Section... sections)` | The enabled sections. Duplicates are ignored, an empty set is allowed, `null` throws `NullPointerException`. |
| `visible()` | An unmodifiable list of them in screen order, the order of the enum |

| `Section` | On the screen |
|---|---|
| `APPEARANCE` | Theme and text size |
| `CUSTOM` | Whatever the subclass adds in `addCustomSection` |
| `TRANSLATOR` | Translation settings, see [when it is hidden](../../README.md#translation-buttons-and-missing-entries) |
| `ANKI` | AnkiDroid and saved words |

`example/src/com/example/reader/SettingsActivity.java` enables three of them:

```java
return SettingsSections.of(SettingsSections.Section.APPEARANCE, SettingsSections.Section.TRANSLATOR,
        SettingsSections.Section.ANKI);
```

## `BookList`

| Member | Behavior |
|---|---|
| `Sort` | The orders a list of books can offer: `NEW` (never opened first, then the last opened), `OPENED` (the last opened first), `TITLE`, `AUTHOR`, `FOLDER`, `ADDED`. The app sorts, the names are only for the menu and the settings |
| `Sort.of(saved, other)` | The order whose `name()` was kept in the settings; `other` for `null` or an unknown name |
| `names()` | A comparator of names by the rules of the language: numbers by value, without case, empty and `null` last. Not thread safe, take a new one |
| `visible(books, query, text, current, order)` | The books whose text has every word of the query, the current one first |

## Thread safety of the value classes

`Words`, `Card`, `Entry` and `SettingsSections` currently hold no state that changes after construction.
The methods of `TargetLang` keep no state. `deck` reads the map you pass to it.

## Internal classes

The classes marked `@Internal` are public only for the other modules of the kit and are not part of the API, their nested
types included. The list is in [Public API and versions](../../README.md#public-api-and-versions).
