# Module `ui`

The screens and views of the kit: the word card, the settings screen, the language screen, themes and a few view helpers.
The package is `io.github.bsamsonov.listenreadkit.ui`. The module needs Android (API 29 and later) and depends on `core` and `anki`.
For the source paths, the resources and the manifest see [Using the kit](../../README.md#using-the-kit) and
[Connecting the word card](../../README.md#connecting-the-word-card).

## At a glance

| Class | What it is for |
|---|---|
| `WordCard`, `WordCard.Config` | The card of a tapped word: senses, translation buttons, saving |
| `SettingsActivity` | The base of the settings screen of the app |
| `ThemedActivity` | The base of activities that follow the Day / Night choice |
| `LanguageActivity` | The ready screen of translation languages and downloads |
| `TranslationLanguage` | The current language and an offer to download one, for other screens |
| `TranslationSource` | Your own translations in the card |
| `MyMemorySource` | A ready source: words the dictionary lacks and selected phrases, by the free service MyMemory |
| `TranslationSettings` | Your own controls in the Translation section |
| `BookListView` | The screen of a list of books |
| `Ui` | Buttons, header, colors of the system bars |

## WordCard

`WordCard` is a vertical `LinearLayout`. The host creates one per reading activity, in code.
It has two views: the card itself and the public field `buttons`, the bar with the buttons.
Both are `GONE` until `open`. The card scrolls its senses inside the height it gets, so give it a bounded height,
for example a weight. `buttons` wants `WRAP_CONTENT`.

A card takes its colors once, when it is created. If your activity handles `uiMode` itself, an open card stays readable in the
colors it has; create a new card to show the new theme.

### Members

| Member | Behavior |
|---|---|
| `WordCard(Activity, Runnable onClosed, Config)` | A card without a translation source |
| `WordCard(Activity, Runnable onClosed, Config, TranslationSource)` | The source may be `null`. It belongs to this card |
| `buttons` | Add it to the layout yourself; the card shows and hides it |
| `open(Words w, String source)` | Shows the card for `w`, replacing the current one. `source` is saved with the word; pass an empty string if there is none |
| `close()` | Hides the card and runs `onClosed`. Does nothing if the card is not open. `open` over an open card does not run `onClosed` |
| `isOpen()` | Whether the card is visible |
| `onBack()` | Leaves the translation field and returns `true` if there is something to return to. An empty field nobody has tapped returns `false` |
| `setOnAiQuestion(Consumer<AiQuestion>)` | Optional. The listener gets each question the reader has taken to ChatGPT. See [An answer from ChatGPT](#an-answer-from-chatgpt) |
| `setLowRoom(boolean)` | Tells the card that little height is left. `true` means: give the card the room of everything above it. See [The keyboard](#the-keyboard) |
| `onStart()` | Checks for AnkiDroid again and calls `onStart()` of the source |
| `onStop()` | Stores the typed translation and calls `onStop()` of the source. The field stays open and lookups go on |
| `onDestroy()` | Stores the typed translation, dismisses the delete dialog, cancels the lookup and calls `close()` and then `destroy()` of the source. It does not run `onClosed` |
| `onRequestPermissionsResult(int)` | Sends the waiting word to AnkiDroid after the permission question. Other request codes are ignored |
| `prepare(Context)` | Static. Unpacks the dictionary in the background. Pass the application context |
| `ownFile(Context)` | Static. The file `own_translations.tsv` in the external files directory |
| `deckKey(Context)` | Static. The preferences key of the deck for the current translation language |
| `REQ_ANKI` | The request code of the AnkiDroid permission. Keep it free in the activity |
| `PREFS`, `PREF_DECK` | The preferences file of the kit and the deck key of Russian. For the current language use `deckKey` |
| `TRANSLATION_BAR_HEIGHT` | Height in dp of the translation row of `buttons` with the gap under it |

`Words` comes from `core`. Its `start` and `end` are indexes of the Java string (UTF-16 code units), `end` is exclusive.
The card marks nothing in your text: highlight the word yourself and remove the mark in `onClosed`.
The sentence saved as the example, and sent to the source, is `Words.sentence()` cut from the same string.

### The keyboard

The translation field leaves little room when the keyboard is open. The host can give the card more room.

1. Give the activity `android:windowSoftInputMode="adjustResize"`, and the layout `setFitsSystemWindows(true)`. On Android 15
   the layout then keeps its height and gets the keyboard as bottom padding, so subtract the padding.
2. In `onMeasure` of the layout, before `super.onMeasure`, call `setLowRoom(low)`. The example treats less than 480 dp as low room.
3. Hide everything above the card while the call returns `true`, and show it otherwise. The call returns `true` when there is low
   room and the translation field has focus. The card manages the visibility of its row of translation buttons.

```java
@Override protected void onMeasure(int width, int height) {
    // The padding has the system bars and the keyboard: setFitsSystemWindows
    int room = MeasureSpec.getSize(height) - getPaddingTop() - getPaddingBottom();
    int above = card.setLowRoom(room < Ui.dp(getContext(), LOW_ROOM)) ? GONE : VISIBLE;
    settings.setVisibility(above);
    scroll.setVisibility(above);
    super.onMeasure(width, height);
}
```

Without this the field works, but on a small screen little of it is seen while typing.

Call `WordCard.onBack()` before closing the card on Back. When it returns `true`, the card has handled the event.

```java
@Override public void onBackPressed() {
    if (card.onBack()) return;
    if (card.isOpen()) card.close();
    else super.onBackPressed();
}
```

### An answer from ChatGPT

The card opens ChatGPT and gets nothing back. An app that knows the answer, for example because the reader has copied it, can hand it over:

```java
private AiQuestion asked;

void follow(WordCard card) { card.setOnAiQuestion(question -> asked = question); }

/** Later, on the main thread. */
boolean give(String translation) { return asked != null && asked.answer(translation); }
```

`AiQuestion` has `word()`, `sentence()`, `isOpen()` and `answer(String translation)`. After `isOpen()` has become `false` no answer is
taken any more, so an app has no reason to look for one. The translation becomes the reader's own translation:
written to `own_translations.tsv`, first on the card and chosen, as if it had been typed. The card says "Added from ChatGPT" above it
and has Undo there, which deletes the translation without a question. The mark and Undo go when the translation is changed or the
card is closed; the translation stays. Once the word is sent to AnkiDroid, only Undo goes. If the word has an own translation already,
nothing is replaced unasked: the field opens with the new text, the earlier one is shown under it, and the reader taps Done or Cancel. Leaving the card, the app or the
field in another way keeps the earlier translation, unless the reader has changed the text.
`answer` returns `false` and changes nothing when the translation is blank or is the own translation already, the card is closed, shows
another word or another language, still waits for the dictionary, or its translation is being edited. It may be called again with
another text; giving the same text once is up to the app. The card itself never looks at the clipboard; an app that does
should tell the reader so.

### What the reader sees

1. The card shows a loading message while the dictionary is searched. The save button is disabled.
2. The card looks for own translations of the tapped word and the dictionary headwords. Own translations of the tapped word
   and of the first entry appear at the top. Others appear above their dictionary entry. The first own translation at the top
   is selected if present, or the first sense of the first dictionary entry. A tap chooses or unchooses a sense. Senses of one
   headword can be combined. Choosing a different headword starts the choice over.
3. If there are no entries, the card asks the source, if available. When translations or parts of the word are shown, the title has a
   pencil that opens the field with the selected translation. A selected part opens an empty field. If there is nothing to show, an empty field appears
   without opening the keyboard.
4. The save button reads "To Anki". Without AnkiDroid it is not there, and the close button takes the full width and is filled.
   With AnkiDroid it is disabled until a translation is chosen on the card or typed in the field. The saved translation is the chosen
   senses in the order of tapping, joined with `; `. The saved word is the headword of the chosen senses, or the selected text
   when there is no entry.
5. The word is sent to AnkiDroid and kept nowhere else. The result is shown in the title of the card. After the word was added,
   or was there already, the button stays disabled until the choice of translations changes. After a refused permission or an
   error it is enabled again, so the reader can send the word once more.

A tap without the AnkiDroid permission asks for it, and the word is sent after the answer. After a refusal the card says
"Not added: no access to AnkiDroid"; the next tap asks again, as far as Android still shows the question.

Copy puts the word and the field's text on the clipboard. Delete is available for an existing own translation and asks for
confirmation. Done and Back keep a changed translation in `own_translations.tsv` and select it on the card. Closing or replacing
the card keeps the edit too. Stopping the activity stores changed text and leaves the field open. An empty field leaves the
earlier translation intact. While the translation is edited, the card has only Cancel and Done below. Cancel brings the card and `own_translations.tsv` back to
what they were before the edit, even if the activity was stopped during it. The word is saved from the card, after the edit.
Editing or deleting a translation leaves existing notes intact.

If the dictionary cannot be opened, the card shows the exception message. The reader's own entry is still available
when present. Otherwise the card offers the empty translation field; what is typed there can be sent to AnkiDroid.
The source is not asked in this case.

The translation buttons ask the source first. Without a source, or when it returns `false`, the card opens the Google Translate app
or website. The ChatGPT button does not use the source.

### Contracts

- Call all instance methods on the main thread. This includes `open`.
- `prepare`, `ownFile` and `deckKey` currently work from any thread. `ownFile` and `deckKey` may touch the disk.
- One background thread, shared by all cards of the process, unpacks and searches the dictionary and reads and writes
  the reader's dictionary. A second one sends words to AnkiDroid and writes the copies in Downloads, in order.
- A save that has started goes on after the card is closed or destroyed. A refusal is then told by a short message over the screen; "Added" is dropped.
- The card does not keep its state. A recreated activity has a closed card.
- Saving needs no storage permission. Data files are described in [Data the kit keeps](../../README.md#data-the-kit-keeps).

## WordCard.Config

An immutable set of the values in which apps differ. Create it with `Config.builder()`; `build()` throws `IllegalStateException`
naming the first required value that is not set. Empty strings are not rejected.

| Builder method | Accessor | Meaning |
|---|---|---|
| `defaultDeck` | `defaultDeck()` | The Anki deck until the reader names another. Other languages add their name |
| `modelName` | `modelName()` | The Anki note type. Other languages add their name |
| `modelNames` (optional) | `modelName(String lang)` | A function from the code of a language to its note type, for an app whose readers have note types with other names already. It wins over `modelName`; null means the usual name. Two languages must not share a name. It is called on worker threads, perhaps two at once: give a function without state that does not throw |
| `tags` | `tags()` | Anki tags, separated by spaces |
| `ownExportName` | `ownExportName()` | Optional file name of the copy of `own_translations.tsv` in Downloads, updated after each change. It is created as `text/tab-separated-values`, so end it with `.tsv`. Default `null` means no copy |
| `closeLabel` | `closeLabel()` | String resource of the close button of the card |
| `saveIsMain` (optional) | `saveIsMain()` | `true`: the button that saves the word is filled and twice as wide as the close button; when neither the dictionary nor the source has a translation, only the translate button is filled. Default `false`: the close button is the filled and wide one. Without the save button the close button is filled in both cases |

Do not rename `defaultDeck`, `modelName` or `ownExportName` between versions of your app without need:
[earlier notes and copies stay behind](../../README.md#data-the-kit-keeps). The example configuration is in
[ReadingActivity](../../example/src/com/example/reader/ReadingActivity.java).

## TranslationSource

See [Translation extension](../../README.md#translation-extension) for the overview.

| Member | Contract |
|---|---|
| `lookup(Request, Consumer<Result>)` | Called after an offline miss. Return `null` if you cannot help, and do not call `done`. Otherwise call it once |
| `translate(Request, Runnable openExternal, Consumer<Result> supplement, Consumer<String> sentenceHint)` | A translation button. Return `false` to open the external translator, and call nothing |
| `onStart()`, `onStop()` | Forwarded from the card. Empty by default |
| `close()` | Drop the UI and the requests of `translate`. Empty by default |
| `destroy()` | The card is destroyed: release what the source holds. Empty by default |

| Type | Components |
|---|---|
| `Request` | `text()` the word, phrase or sentence; `sentence()` the whole sentence; `lang()` the code of the translation language, such as `ru` or `de`; `kind()`. `onlineText()` is what may be sent to an online service from `lookup`: the word in small letters or the phrase, without the sentence; `null` for a name, a number, a sentence and a text which is too long |
| `Kind` | `WORD`, `PHRASE`, `SENTENCE` |
| `Result` | `entry()` senses in display order; `attribution()` a label under them, `null` for none; `doubtful()` for translations nobody has checked: the card chooses none, the reader taps one to choose it |
| `Lookup` | `cancel()` an action, not `null`; `loadingMessage()` shown in the card, may be `null` |

How the card treats your answers:

- A `lookup` answer of `null`, with a `null` entry or with no senses shows "Not in the dictionary", with the parts of the word
  if it has any: `shirt` and `-less` for `shirtless`.
- `done` may be called inside `lookup` for a cached answer. The `Lookup` you return then is ignored.
- `supplement` adds selectable senses above the dictionary entries and below the reader's own entry when present.
  A later call replaces the earlier supplement. A `null` or empty result does nothing, nor does any result while
  the reader's own translation is being typed.
- `sentenceHint` takes a translation of the whole sentence. The card uses it to choose a dictionary sense. It does so only
  for Russian, for a single word, after the dictionary has answered, and while the reader has not tapped a sense.
  The card does not display the text.
- `openExternal` opens the external translator with the requested text.
- Answers for a closed or replaced card are ignored.

`close()` is called at every `open`, at `close` and at `onDestroy`, also when nothing is pending. The source must stay usable.
Automatic lookups are cancelled with `Lookup.cancel()`, which the card calls when the word is saved, too.
`destroy()` follows the last `close()`, when the host forwards `onDestroy()` to the card: release threads and
bindings there. It is empty by default.

All calls and callbacks are on the main thread. Do blocking work on your own threads. Exceptions thrown by these methods are not caught.

A source over a slow backend, with a cache and cancellation:

```java
@Override public Lookup lookup(Request request, Consumer<Result> done) {
    if (request.kind() == Kind.SENTENCE) return null;
    Result cached = cache.get(key(request));
    if (cached != null) {
        done.accept(cached);
        return new Lookup(() -> {}, null);
    }
    Task task = ask(request, text -> done.accept(result(request, text)));
    return new Lookup(() -> task.cancelled = true, "Looking it up…");
}
```

```java
@Override public boolean translate(Request request, Runnable openExternal, Consumer<Result> supplement,
                                   Consumer<String> sentenceHint) {
    // This backend has the built-in language only; leave the rest to the external translator.
    if (!request.lang().equals("ru")) return false;
    Task[] task = new Task[1];
    task[0] = ask(request, text -> {
        handled.remove(task[0]);
        if (text == null) openExternal.run();
        else if (request.kind() == Kind.SENTENCE) sentenceHint.accept(text);
        else supplement.accept(result(request, text));
    });
    handled.add(task[0]);
    return true;
}

/** Cancels the requests of the buttons. The source stays usable for the next card. */
@Override public void close() {
    for (Task task : handled) task.cancelled = true;
    handled.clear();
}
```

The helper that leaves the main thread and comes back:

```java
private Task ask(Request request, Consumer<String> answer) {
    Task task = new Task();
    worker.execute(() -> {
        String found;
        try {
            found = backend.translate(request.text(), request.sentence(), request.lang());
        } catch (RuntimeException e) {
            found = null;
        }
        String text = found;
        main.post(() -> {
            if (!task.cancelled) answer.accept(text);
        });
    });
    return task;
}
```

Create the entry with `WordDict.translated`, or with `new WordDict.Entry(headword, senses)` for several senses:

```java
private Result result(Request request, String text) {
    // translated() gives null for a null or blank text, which the card treats as a failure.
    WordDict.Entry entry = WordDict.translated(request.text(), text);
    Result result = new Result(entry, "Glossary");
    if (entry != null) cache.put(key(request), result);
    return result;
}
```

Connect it. The card releases it in its `onDestroy()`:

```java
source = new GlossarySource((text, sentence, lang) -> null);
card = new WordCard(this, () -> {}, HostSettings.CARD, source);
```

```java
@Override protected void onDestroy() {
    card.onDestroy();
    super.onDestroy();
}
```

The full activity also forwards `onStart`, `onStop`, the permission result and Back, as
[the example](../../example/src/com/example/reader/ReadingActivity.java) does.

## SettingsActivity

An abstract `ThemedActivity` with a header, a scrolling column and the sections you choose. Declare your subclass in the manifest.
It removes the title bar and keeps clear of the system bars itself, and so does `LanguageActivity`.
Do not call `setContentView`; the base class builds the screen in `onCreate`.

### Methods to implement and hooks

| Method | Contract |
|---|---|
| `sections()` | The sections to show: `APPEARANCE`, `CUSTOM`, `TRANSLATOR`, `ANKI`. The screen order is fixed, the order of arguments does not matter |
| `textSizeSp()` | The current reading text size. You store it |
| `setTextSizeSp(float)` | Store the new size. The buttons step by 1 sp within 8 to 120 |
| `wordCardConfig()` | The same configuration as your card has |
| `addCustomSection(LinearLayout)` | Your rows for `CUSTOM`, heading included. Empty by default |
| `addFooter(LinearLayout)` | Rows after all sections. Empty by default |
| `translationSettings()` | Controls for the Translation section, or `null` (default) |
| `sectionHeading(LinearLayout, int title)` | Adds an accessible heading from a string resource |
| `settingRow(int title, TextView value, Runnable action)` | Returns a clickable two-line row. It does not add the row and does not style `value` |

The hooks run inside `super.onCreate`. Fields that you assign after that call are not set yet.

The sections of the kit:

- **Appearance**: the theme dialog, the text size buttons and a sample sentence.
- **Translation**: a language row when `assets/dicts.tsv` is packaged, then your controls. Without both, nothing is shown.
- **Anki**: with AnkiDroid, the row "Deck" with the deck of the current language. Without it, the row "Save words to Anki",
  which opens the page of AnkiDroid in an app store, or else in a browser.

### Lifecycle and threads

- All hooks are called on the main thread.
- `onResume` refreshes the language, your translation controls and the row of the Anki section: AnkiDroid may
  have been installed or removed.
- If you override `onResume` or `onPause`, call `super`.

### Example

The smallest subclass is [in the example](../../example/src/com/example/reader/SettingsActivity.java).
A custom section and a footer:

```java
@Override protected void addCustomSection(LinearLayout content) {
    sectionHeading(content, android.R.string.dialog_alert_title);
    TextView value = value(this);
    value.setText(own().getBoolean("auto_next", false) ? "On" : "Off");
    content.addView(settingRow(android.R.string.untitled, value, () -> {
        boolean on = !own().getBoolean("auto_next", false);
        own().edit().putBoolean("auto_next", on).apply();
        value.setText(on ? "On" : "Off");
    }));
}
```

```java
@Override protected void addFooter(LinearLayout content) {
    TextView about = value(this);
    about.setText("Reader 1.0");
    content.addView(about);
}

/** The second line of a row, styled as the rows of the kit are. */
private static TextView value(Context context) {
    TextView value = new TextView(context);
    value.setTextSize(16);
    value.setTextColor(context.getColor(R.color.kit_muted));
    return value;
}
```

## MyMemorySource

A `TranslationSource` for words the dictionary lacks and for selected phrases. It asks the free service [MyMemory](https://mymemory.translated.net)
over the network, without a key.

| Member | Behavior |
|---|---|
| `MyMemorySource(Activity)` | One per card, for the constructor of `WordCard` |
| `SETTING` | The key of this switch in the preferences `WordCard.PREFS`: a boolean, `true` if absent. For a settings row of your own |
| `settings()` | Static. A row with a switch, for `translationSettings()` of the settings screen. The source is on until the reader turns it off |
| `lookup(Request, Consumer<Result>)` | Answers for `WORD` and `PHRASE`, within 5 seconds. Returns `null` when turned off, for a single name or a number, and for an hour after the service has refused |
| `translate(...)` | Always `false`: the translation buttons open the external translator |

- Only the word is sent, in small letters and without its sentence, or the phrase as it is selected, up to 400 bytes. The service sees the address of the device, as any site does,
  and its terms say that it keeps the texts it gets. Tell the reader about it in the privacy policy of the app.
- The answers are lines of a shared memory and of machine translation, so they may be wrong. The source drops what does not look
  like a translation, shows up to five variants, the machine's first, and says under them where they come from.
- Answers are kept until the app is closed; nothing is written to the device.
- The limit of the free service is 5000 characters a day for one address.
- The host declares `android.permission.INTERNET`. Without it, or without a network, the card shows what it shows without a source.

## TranslationSettings

Controls that sit in the Translation section. They are shown only when `sections()` has `TRANSLATOR`.
All calls are on the main thread.

| Member | Contract |
|---|---|
| `create(Activity, SharedPreferences, RowFactory)` | Called once per creation of the screen. The preferences are the file of the kit. Return one view without a section heading, or `null` |
| `RowFactory.create(int title, TextView value, Runnable action)` | The row of `settingRow` |
| `refresh(String lang)` | Called when the screen resumes and when the language changes. Not called if `create` returned `null` |

`create` is not followed by `refresh` until the screen resumes, so `refresh` is the place to set the texts.
Keep your own values in your own preferences.

```java
@Override protected TranslationSettings translationSettings() {
    return new TranslationSettings() {
        private TextView value;

        @Override public View create(Activity activity, SharedPreferences settings, RowFactory rows) {
            value = value(activity);
            SharedPreferences own = own();
            return rows.create(android.R.string.search_go, value, () -> {
                own.edit().putBoolean("glossary", !own.getBoolean("glossary", true)).apply();
                refresh(settings.getString("dict_lang", "ru"));
            });
        }

        @Override public void refresh(String lang) {
            boolean on = own().getBoolean("glossary", true);
            value.setText(!lang.equals("ru") ? "Not available for this language" : on ? "On" : "Off");
        }
    };
}
```

## ThemedActivity

The base class of activities that follow the Day / Night choice of the settings. Without a choice they follow the system.
The choice is the key `night` of the preferences of the kit. On Android 12 and later `onCreate` gives a stored choice
to the system again, once per process: the mode of an app does not move with a backup to a new phone.

| Member | Behavior |
|---|---|
| `themeOverrideChanged()` | Protected. `true` when the activity must be recreated to show the current choice. Call it in `onResume`. It can be `true` only on Android 10 and 11 |
| `chooseTheme(Boolean)` | Protected. `true` night, `false` day, `null` as the system. Stores and applies the choice; on Android 10 and 11 recreates this activity |
| `themeChoice(Context)` | Protected, static. The choice, or `null`. On Android 12 and later, without a stored value, it may infer the choice from the mode of the app |
| `chosenNight(Context)` | Protected, static. The choice that the activity applies itself; `null` on Android 12 and later |
| `isNight(Configuration)` | Public, static. Whether the configuration is in night mode |

Give the application a platform theme with a day and a night side, such as `@android:style/Theme.DeviceDefault.DayNight`: the
dialogs and the text fields take their colors from it. The kit does not use AppCompat or Material themes.

The class overrides `attachBaseContext`. If you override it too, call `super`.
On Android 12 and later the system applies the mode to the whole app.

## BookListView

A vertical layout with a header, the folder of the books, a search, a message and the books. The app supplies the
books in the order to show, and searches and sorts them itself, see [`BookList`](core.md#booklist). Use it on the main thread.

| Member | Behavior |
|---|---|
| `BookListView(Context, int title, Runnable back)` | `title` is a string resource. No Back button if `back` is `null` |
| `Row(title, details, state, current)` | The three lines of a book. An empty line takes no room, `null` is not allowed. `current` highlights the book |
| `setRows(List<Row>)` | Replaces the books |
| `onOpen(IntConsumer)` | A tap on a book, with its index in the rows |
| `query()`, `onQuery(Runnable)` | The text of the search as typed, and its changes. Filter the books and call `setRows` |
| `setSort(offered, selected, changed)` | The sort menu. `changed` gets another order after a tap in the menu: sort the books and call `setRows`. The view does not store the choice |
| `setFolder(String text, String note)` | The line under the header, with the sort order after `text`, and a note under it. Either may be empty |
| `setMessage(CharSequence)` | A message above the books. Empty hides it |
| `setSearchable(boolean)` | `false` hides the search and the sort button, for a list without books |
| `addAction(int icon, int description, Runnable)` | Adds an icon to the header and returns its view |
| `addAboveList(View, LayoutParams)` | Puts a view of the app between the message and the books |

## Ui

Static helpers with the look of the kit. Use them on the main thread.

| Member | Behavior |
|---|---|
| `dp(Context, int)` | Pixels for a dp value, rounded toward zero |
| `pixelsToSp(Context, float)` | Sp for a pixel value, for example to convert an old stored text size |
| `button(Context, boolean main)` | A one-line button: filled if `main`, plain text otherwise |
| `bigButton(Context, boolean main)` | Text of 20 sp: filled if `main`, pale otherwise |
| `style(Button, int)` | Applies `MAIN`, `SECOND` or `OUTLINE`. It uses the tag of the button to skip a repeated style, so do not set the tag |
| `BIG` | Height in dp for big buttons. You set it in the layout |
| `header(Context, int title, Runnable close)` | A bar with a Back button and a title from a string resource; no button if `close` is `null` |
| `iconButton(Context, int icon, int description)` | A button with an icon only, the description is also its tooltip |
| `systemBars(Window)` | Colors the status and navigation bars. Call it after `setContentView` |
| `rounded(Context, int color, int radiusDp)` | A rounded shape. `color` is a color resource id |
| `scrollbar(View, int textColor)` | A thin scroll thumb. `textColor` is a color value, not a resource id |
| `withIcon(Context, int icon, String text)` | The text with a 24 dp drawable before it, tinted with `kit_on_accent`, for a filled button |
| `buzz(View)` | Haptic feedback of a long press |

## LanguageActivity and TranslationLanguage

`LanguageActivity` lists Russian and the languages of the packaged catalog. The reader chooses a language, downloads, updates, cancels
or deletes a dictionary there. Declare it in the manifest; you do not subclass it. It finishes at once if there is no catalog.

- A dictionary can be chosen only after it is downloaded. Russian is built in.
- One download runs at a time. It belongs to the process: leaving the screen or rotating does not stop it.
- A first download chooses the language when it ends. An update does not change the choice.
- Deleting the dictionary in use switches to Russian.
- While the chosen language has no dictionary, for example after settings are restored on a new phone, the kit uses Russian.

For the catalog, the permission and the addresses see [Translation languages](../../README.md#translation-languages).

`TranslationLanguage` is for your own screens. Its methods read assets, preferences and files; call them on the main thread.

| Method | Result |
|---|---|
| `canChoose(Context)` | `false` in an app without the catalog |
| `name(Context)` | The name of the language in use, written in that language |
| `code(Context)` | The code of the language in use, such as `uk`. `ru` while the chosen language has no dictionary |
| `isInstalled(Context, String lang)` | `true` for Russian and for a language whose dictionary is downloaded |
| `offer(Context)` | The name of the language of the phone whose dictionary could be downloaded. `null` without a catalog, after the reader has chosen any language, when the first supported language of the phone is Russian, when none is supported, or when the catalog cannot be read |
| `screen(Context)` | An `Intent` for `LanguageActivity` |

`offer` keeps returning the name until a language is chosen. Remember that you have asked:

```java
private void offerLanguage() {
    String name = TranslationLanguage.offer(this);
    if (name == null || getPreferences(MODE_PRIVATE).getBoolean("offered", false)) return;
    getPreferences(MODE_PRIVATE).edit().putBoolean("offered", true).apply();
    new AlertDialog.Builder(this)
            .setMessage("Download the dictionary for " + name + "?")
            .setPositiveButton(android.R.string.ok, (d, w) -> startActivity(TranslationLanguage.screen(this)))
            .setNegativeButton(android.R.string.cancel, null)
            .show();
}
```

`LibraryActivity`, around it, is a `ThemedActivity` that builds its screen with `Ui`:

```java
@Override protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setFitsSystemWindows(true);
    root.setBackgroundColor(getColor(R.color.kit_background));
    root.addView(Ui.header(this, android.R.string.untitled, this::finish),
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    language = Ui.bigButton(this, false);
    language.setOnClickListener(v -> startActivity(TranslationLanguage.screen(this)));
    root.addView(language, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, Ui.BIG));
    setContentView(root);
    Ui.systemBars(getWindow());
    offerLanguage();
}
```

## Resources

All names start with `kit_`. Your code reaches them through `io.github.bsamsonov.listenreadkit.ui.R`.

| Color | Used for |
|---|---|
| `kit_background` | Screens and system bars |
| `kit_surface` | The card and the header |
| `kit_text` | Main text |
| `kit_muted` | Secondary text, disabled buttons |
| `kit_accent` | Headwords, headings, buttons |
| `kit_on_accent` | Text on a filled button |
| `kit_selected` | Chosen sense, pale buttons, ripple |

Each color has a day value and a night value. The strings are in English and Russian; their names are in
[strings.xml](../../ui/res/values/strings.xml). You may use them in your screens, for example `kit_back`.

### Overriding

A second definition of a `kit_` resource passed to `aapt2 link` as an ordinary input fails with "conflicting value".
Pass your compiled resources as an overlay with `-R` to replace a value:

```sh
aapt2 link ... kit-res.zip -R app-res.zip --auto-add-overlay
```

An override replaces one configuration. If you change a color, define it in `values` and in `values-night`;
if you change a string, define it in `values` and in `values-ru`. Keep the format arguments of a string, such as `%1$s`.

## Internal classes

The other classes of this module, `Dicts`, `Compat`, `Palette` and `FitButton`, are not public. The public classes that are internal
belong to `core`; see [Public API and versions](../../README.md#public-api-and-versions).
