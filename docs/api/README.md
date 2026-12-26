# API documentation

Reference for developers who add Listen Read Kit to an app. For a first app follow [Getting started](../getting-started.md).
The [main README](../../README.md) covers the build, the dictionary and what a host of the word card must do.

| File | Module | Contents | Android | Depends on |
|---|---|---|---|---|
| [core.md](core.md) | `core` | Word and phrase selection, base forms, dictionary, cards, the reader's own translations, shared settings logic | No | nothing |
| [text.md](text.md) | `text` | EPUB, FB2, HTML and TXT books and their table of contents | No | `core` |
| [anki.md](anki.md) | `anki` | Cards in AnkiDroid | Yes | `core` |
| [ui.md](ui.md) | `ui` | Word card, settings, translation extension, themes | Yes | `core`, `anki` |

## Package names

The package of a module is `io.github.bsamsonov.listenreadkit.<module>`, for example
`io.github.bsamsonov.listenreadkit.core`.

## What is public API

Everything in [signatures.txt](signatures.txt), which the tests compare with the code. Classes marked `@Internal` are `public` only
because another module of the kit uses them; they are not in that file and are not documented here.
[Public API and versions](../../README.md#public-api-and-versions) says what may change in which version.

## How to read the contracts

- **Threads.** Each file says which thread may call a method and on which thread callbacks arrive.
- **`null` and empty results.** The files say when a method returns `null` or an empty list, and what it throws.
  Where they say nothing about a `null` argument, do not pass one.
- **"Currently".** A statement worded this way describes the implementation. No comment in the code promises
  it, so a later version may behave differently. Check the [changelog](../../CHANGELOG.md) when you update.
- **Offsets and positions.** Read the description of the method for the unit and the bounds.

## Examples

The examples are in [`examples/`](examples) as whole files. The tests compile them with the kit and run those which do not need
Android. Read the files from the tag or commit your submodule is on. Java examples show the interesting lines of a class, so imports and
surrounding declarations may be left out. The [`example/`](../../example) directory holds a complete small app.
