package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TranslationEditTest {
    public static void main(String[] args) {
        dictionaryWords();
        outsideDictionary();
        writesAndCopies();
        System.out.println("TranslationEditTest: OK");
    }

    private static void dictionaryWords() {
        WordDict.Entry go = WordDict.translated("go", "move");
        WordDict.Entry ownWent = WordDict.translated("Went", "moved");
        WordDict.Entry ownGo = WordDict.translated("GO", "travel");
        eq("go", edit("went", go, List.of(go), List.of()).word());
        eq("Went", edit("went", go, List.of(go), List.of(ownWent)).word());
        eq("GO", edit("went", go, List.of(go), List.of(ownWent, ownGo)).word());

        WordDict.Entry see = WordDict.translated("see", "notice");
        WordDict.Entry saw = WordDict.translated("saw", "cut");
        WordDict.Entry ownSaw = WordDict.translated("Saw", "a tool for cutting");
        eq("see", edit("saw", see, List.of(see, saw), List.of(ownSaw)).word());
        eq("Saw", edit("saw", ownSaw, List.of(see, saw), List.of(ownSaw)).word());

        WordDict.Entry leaf = WordDict.translated("leaf", "foliage");
        WordDict.Entry leave = WordDict.translated("leave", "depart");
        WordDict.Entry ownLeave = WordDict.translated("Leave", "go away");
        eq("leaf", edit("leaves", leaf, List.of(leaf, leave), List.of(ownLeave)).word());
        eq("Leave", edit("leaves", leave, List.of(leaf, leave), List.of(ownLeave)).word());

        WordDict.Entry dont = WordDict.translated("don't", "do not");
        WordDict.Entry ownDont = WordDict.translated("Don’t", "avoid");
        eq("Don’t", edit("DON’T", dont, List.of(dont), List.of(ownDont)).word());
    }

    private static void outsideDictionary() {
        WordDict.Entry kind = WordDict.translated("kind", "nice");
        TranslationEdit part = new TranslationEdit("Kindness", kind, kind.senses, List.of(), List.of(),
                List.of(new WordParts.Part("-ness", kind)));
        eq("Kindness", part.word());
        eq("", part.initial());
        eq(false, part.corrects());

        WordDict.Entry source = WordDict.translated("don't go", "stay");
        WordDict.Entry own = WordDict.translated("don't go", "remain");
        TranslationEdit fromSource = edit(" Don’t\ngo ", source, List.of(), List.of(own));
        eq("Don’t go", fromSource.word());
        eq("stay", fromSource.initial());
        eq(true, fromSource.corrects());

        TranslationEdit empty = new TranslationEdit("  guessed\n", null, List.of(), List.of(), List.of(), List.of());
        eq("guessed", empty.word());
        eq("", empty.initial());
        eq(null, empty.store("\t"));
        eq(null, empty.written());
        eq(false, empty.corrects());
    }

    private static void writesAndCopies() {
        WordDict.Sense first = new WordDict.Sense("v", "", "one");
        WordDict.Sense second = new WordDict.Sense("v", "", "two\nlines");
        WordDict.Entry entry = new WordDict.Entry("some", List.of(first, second));
        TranslationEdit field = new TranslationEdit("Some", entry, List.of(second, first), List.of(entry), List.of(), List.of());
        eq("two lines; one", field.initial());
        eq(false, field.isChanged(" two lines; one\n"));
        eq(null, field.store(field.initial()));
        eq(true, field.isChanged(""));
        eq(null, field.store(""));
        eq(null, field.written());
        eq("a", field.store(" a "));
        eq(false, field.isChanged("a"));
        eq(null, field.store("a"));
        eq("a", field.written());
        eq(true, field.isChanged(field.initial()));
        eq(field.initial(), field.store(field.initial()));
        eq(null, field.store("\t"));
        eq(field.initial(), field.written());
        eq("some — copy me", field.copied(" copy\nme "));
        eq("some", field.copied(" "));
        eq(field.initial(), field.written());
    }

    private static TranslationEdit edit(String tapped, WordDict.Entry chosen, List<WordDict.Entry> dictionary,
            List<WordDict.Entry> own) {
        return new TranslationEdit(tapped, chosen, chosen.senses, dictionary, own, List.of());
    }
}
