# Getting started

From an empty folder to an app where a tap on a word opens its card. You need JDK 17, Python 3, `curl`, `zip`, and
in the Android SDK the packages `platforms;android-35` and `build-tools;35.0.0`. Gradle is not used.

## 1. Try the example

```sh
git clone https://github.com/bsamsonov/listen-read-kit.git
cd listen-read-kit
bash example/build.sh
adb install build/example/app.apk
```

The first build downloads the dictionary, 20 MB. Tap a word: the card shows its senses. With AnkiDroid installed, **To Anki**
sends the word there; without it the card has no button to save.

## 2. Make it your app

```sh
mkdir my-reader && cd my-reader && git init
git submodule add https://github.com/bsamsonov/listen-read-kit.git kit
git -C kit checkout <tag>        # the latest version in the changelog; 0.2.1 does not have this script yet
cp -r kit/example app
KIT=../kit OUT=build bash app/build.sh
```

`KIT` and `OUT` are paths from `app/`. Write them into your copy of the script, change the package in
`app/AndroidManifest.xml` and in the sources, and add `app/build/` to `.gitignore`.

Before the first word is saved, choose the values of `WordCard.Config` in `ReadingActivity`: the Anki deck and the note type.
[They should not change later](../README.md#data-the-kit-keeps).

## 3. Open a book

`Books.open` reads EPUB, FB2, HTML and TXT. Start `ACTION_OPEN_DOCUMENT` and pass the address it returns to this method, on a
background thread:

```java
static Book open(ContentResolver resolver, Uri uri) throws IOException {
    String name = displayName(resolver, uri);
    try (InputStream in = resolver.openInputStream(uri)) {
        if (in == null) throw new IOException("No stream for " + uri);
        return Books.open(in, name);
    }
}
```

The whole file is [OpenFromUri.java](api/examples/text/OpenFromUri.java). `Book.blocks` are the paragraphs and headings in order:
show `Block.text` of each, for example one `TextView` per block in a list. See [text.md](api/text.md) for styles and the table of contents.

## 4. Open the card

A tap gives an offset in the text of the block, the offset gives the word:

```java
// The offset is the nearest place between two letters: one back, so that the second half of a last letter counts.
Words word = Words.next(s, Math.max(0, text.getOffsetForPosition(x, y) - 1));
if (word == null) return;
```

Then `card.open(word, source)` shows it; `source` is saved with the word, for example the title of the book. The kit does not
mark the word in your text; the example does.

## 5. Check the rest

- [What the host of the card must do](../README.md#connecting-the-word-card): the life cycle, the manifest, the keyboard. The example
  does all of it.
- [Translation languages](../README.md#translation-languages) other than Russian.
- [What may change between versions](../README.md#public-api-and-versions), before you update the kit.
