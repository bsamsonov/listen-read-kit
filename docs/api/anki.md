# anki: cards in AnkiDroid

The `anki` module adds vocabulary cards to AnkiDroid through its content provider. The package is
`io.github.bsamsonov.listenreadkit.anki`. It needs Android (API 29 or later) and depends on [`core`](core.md).
Add the source paths of `anki` and `core` to your build, see [Using the kit](../../README.md#using-the-kit).
The module has no resources. If you use the word card of `ui`, it calls this module itself, see
[Connecting the word card](../../README.md#connecting-the-word-card).

## At a glance

| Type | What it is for |
|---|---|
| `AnkiDroid` | Check that AnkiDroid can be used and add one card |
| `Card` (`core`) | The text of one vocabulary card |
| `AnkiResult` (`core`) | The outcome of adding a card |

## Manifest and permission

The host manifest needs both entries:

```xml
<uses-permission android:name="com.ichi2.anki.permission.READ_WRITE_DATABASE" />
<queries>
    <provider android:authorities="com.ichi2.anki.flashcards" />
</queries>
```

Without `<queries>`, Android 11 and later hide AnkiDroid from the app: `isAvailable` returns `false` and
`add` returns `NO_ANKIDROID`. The permission must also be granted at run time. The module never asks for it.
Request `AnkiDroid.PERMISSION` from your activity.

## AnkiDroid

`public final class AnkiDroid`

| Member | Behaviour |
|---|---|
| `String PERMISSION` | The name of the AnkiDroid permission, for `requestPermissions` |
| `AnkiDroid(Context context, String deckName, String modelName, String tags)` | Same as below with the language `ru` |
| `AnkiDroid(Context context, String deckName, String modelName, String tags, String lang)` | Sets the target of `add`. Does not contact AnkiDroid. `lang` is not used |
| `static boolean isAvailable(Context context)` | `true` if the app can see the provider of AnkiDroid. It says nothing about the permission |
| `static boolean hasPermission(Context context)` | `true` if `PERMISSION` is granted to the app |
| `AnkiResult add(Card card)` | Adds one note. Blocking |

Constructor arguments:

- `context`: only its application context is kept, so an activity is safe to pass.
- `deckName`: the deck for new cards. An existing deck is matched ignoring case.
- `modelName`: the name of the note type. It is matched exactly.
- `tags`: the tags of each new note, separated by spaces.
- `lang`: not used, kept for compatibility. The templates are named after `card.lang`.

The constructors do not check the names. Pass non-null strings.

`add` names the two card templates after `card.lang`, `EN -> DE` and `DE -> EN` for `de`. `deckName` and
`modelName` are yours to choose: a note type with notes of another language gives `NOTE_TYPE_CHANGED`. The word card
of the kit derives the names with `TargetLang.deck` and `TargetLang.model` (see [core.md](core.md)). Do the same to
share its decks and note types:

```java
public static AnkiDroid forCard(Context context, WordCard.Config config, Card card) {
    SharedPreferences settings = context.getSharedPreferences(WordCard.PREFS, Context.MODE_PRIVATE);
    String deck = TargetLang.deck(settings.getAll(), config.defaultDeck(), card.lang);
    String noteType = TargetLang.model(config.modelName(), card.lang);
    return new AnkiDroid(context, deck, noteType, config.tags(), card.lang);
}
```

## Card

`Card` is a class of `core` with the final fields `word`, `ipa`, `translation`, `example`, `source` and `lang`.
The constructor with five strings uses the language `ru`; the sixth argument sets another one. It throws
`IllegalArgumentException` if `lang` is `null` or is not two or three lowercase Latin letters. The other
values are not checked by the constructor. See [core.md](core.md).

Pass plain text. `add` escapes HTML characters, so markup is shown as text. A `null` `ipa`, `example` or
`source` becomes an empty field. `word` is required. `translation` is required for a new note.

## What a save creates

`add` creates only what is missing.

| Object | When it is created | Details |
|---|---|---|
| Deck `deckName` | No deck has this name | An existing filtered deck of this name gives `FAILED` |
| Note type `modelName` | No note type has this name | Fields `Word`, `IPA`, `Translation`, `Example`, `Source`; its own CSS; the deck of this save as its default deck |
| Two card templates | Together with the note type | Named `EN -> RU` and `RU -> EN`, with the code of `card.lang` |
| One note | Every `ADDED` | The five fields and `tags`; its cards go to `deckName` |

The first template asks with the word, the IPA and the example, and speaks the word with the `en_US` text to speech
of AnkiDroid. The answer adds the translation and the source. The second template asks with the translation and
answers with the word, the IPA, the example and the source.

An existing note type with notes is not modified. The user may change the look of the cards, reorder the fields,
add fields and card templates. `add` requires:

- the five fields above, found by name; other fields stay empty;
- the two card templates above, found by name.

A type which has no notes, the five fields and exactly two templates with other names is what an interrupted
creation leaves: `add` writes both templates again. Otherwise every save returns `NOTE_TYPE_CHANGED` and writes
nothing. The kit never deletes a note type: the user has to restore the fields and templates or rename the type
in AnkiDroid. A renamed note type is not found, and the next save creates a new one.

## Duplicates

A duplicate is a note of the same note type whose field `Word` equals `card.word`, ignoring case.

- All decks are covered, because the search is by note type, not by deck.
- Notes of other note types are not seen. With the naming of `TargetLang.model`, each language is separate.
- The stored field is compared after decoding the HTML escapes that the kit writes. Other markup, extra spaces
  and other entities make the words differ. `card.word` is not trimmed.
- Translation, example and source are not compared. The existing note is left as it is.

The check reads the fields of all notes of the note type on every save.

## AnkiResult

`add` reports failures in its result. It checks the visibility of AnkiDroid first and the permission second.

| Value | When |
|---|---|
| `NO_ANKIDROID` | The provider of AnkiDroid is not visible: not installed, or `<queries>` is missing |
| `NO_PERMISSION` | The permission is not granted |
| `DUPLICATE` | The note type exists and has a note with this word. Nothing is written |
| `ADDED` | The note was inserted |
| `NOTE_TYPE_CHANGED` | The note type lacks a field or a template of the kit, see above. Nothing is written |
| `FAILED` | Anything else, see below |

`FAILED` covers:

- `card` is `null`, or `word` is `null` or blank;
- `translation` is `null` or blank (a word that is already there still gives `DUPLICATE`);
- the target deck is filtered;
- AnkiDroid returned nothing, or threw a runtime exception, in both attempts.

The result carries no reason. Currently the module logs a warning with the tag `AnkiDroid`. Note fields are not
logged by the module.

## Contracts

**Threads.** `add` calls another app and may sleep. Call it on a background thread, not on the main thread. It
returns the result on the calling thread; there are no callbacks. `isAvailable` and `hasPermission` do not wait
for a running `add`.

**Locking.** Currently each attempt of `add` holds a lock on `AnkiDroid.class`. All instances in the process take
turns, so two threads cannot create the same deck or note type twice, or both pass the duplicate check. A slow
AnkiDroid therefore delays all other saves. The lock does not cover other apps, other processes or the user.

**Retry.** Currently `add` makes at most two attempts, 1.5 seconds apart. The second one follows a runtime
exception from the provider, or an empty answer (no cursor, a failed insert), which a starting AnkiDroid can give.
It runs all checks again. A changed note type, a filtered deck or a missing word or translation is not retried.
If the thread is interrupted during the pause, `add` returns `FAILED` and keeps the interrupt flag.

**Partial results.** `FAILED` does not roll back. A deck or a note type created before the failure stays.

**Resources.** There is nothing to close. The module writes no files and keeps no state of its own on disk.
Deck, note type and template names are user data, see [Data the kit keeps](../../README.md#data-the-kit-keeps).

## Examples

### Ask for the permission and save a word

The request and its answer:

```java
@Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (!AnkiDroid.isAvailable(this)) {
        show("AnkiDroid is not installed");
    } else if (!AnkiDroid.hasPermission(this)) {
        requestPermissions(new String[]{AnkiDroid.PERMISSION}, REQUEST_ANKI);
    } else {
        save();
    }
}
```

```java
@Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
    super.onRequestPermissionsResult(request, permissions, grants);
    if (request != REQUEST_ANKI) return;
    if (AnkiDroid.hasPermission(this)) save();
    else show("No access to AnkiDroid");
}
```

The save on a background thread, and a message for each result:

```java
private void save() {
    AnkiDroid anki = new AnkiDroid(this, "English", "My Reader", "my_reader");
    saver.execute(() -> {
        AnkiResult result = anki.add(card);
        runOnUiThread(() -> show(message(result)));
    });
}
```

```java
private static String message(AnkiResult result) {
    return switch (result) {
        case ADDED -> "Added";
        case DUPLICATE -> "Already in Anki";
        case NO_ANKIDROID -> "AnkiDroid is not installed";
        case NO_PERMISSION -> "No access to AnkiDroid";
        case NOTE_TYPE_CHANGED -> "The note type was changed in AnkiDroid";
        case FAILED -> "AnkiDroid did not take the card";
    };
}
```

### Send the saved words to AnkiDroid

`WordActions.transfer` (see [core.md](core.md)) adds the rows of the words file one by one. It skips rows with a
blank word or translation. It stops at the first result other than `ADDED` or `DUPLICATE`.
`KitNames.forCard` is the method shown in the section on `AnkiDroid`. This example also needs `ui`.

```java
public static WordActions.Counts run(Context context, WordCard.Config config) throws IOException {
    WordsTsv.Rows rows = new WordsTsv(WordCard.wordsFile(context)).read();
    return WordActions.transfer(rows, card -> KitNames.forCard(context, config, card).add(card));
}
```

The settings screen of `ui` already offers this transfer.

## Internal classes

The module uses `AnkiFormat`, `Retry` and `Whitespace` of `core`. They are internal, see
[Public API and versions](../../README.md#public-api-and-versions).
