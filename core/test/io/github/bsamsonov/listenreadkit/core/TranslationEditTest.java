package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TranslationEditTest {
    public static void main(String[] args) {
        dictionaryWords();
        outsideDictionary();
        otherArticles();
        nothingChosen();
        allSensesOfOwn();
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

    /** The record of an inflected form belongs to its only article, not to every one on the card. */
    private static void otherArticles() {
        WordDict.Entry giveUp = WordDict.translated("give up", "quit"), give = WordDict.translated("give", "hand over");
        WordDict.Entry ownGave = WordDict.translated("gave", "handed over");
        eq("give up", edit("gave", giveUp, List.of(giveUp, give), List.of(ownGave)).word());
        eq("give up", edit("gave", giveUp, List.of(giveUp), List.of(ownGave)).word());
        WordDict.Entry leaf = WordDict.translated("leaf", "foliage"), leave = WordDict.translated("leave", "depart");
        eq("leaf", edit("leaves", leaf, List.of(leaf, leave), List.of(WordDict.translated("leaves", "foliage too"))).word());

        // An answer of the source shown under the headword of the dictionary is another object
        WordDict.Entry go = WordDict.translated("go", "move"), answer = WordDict.translated("go", "ride");
        eq("Go", edit("went", answer, List.of(go), List.of(WordDict.translated("Go", "travel"))).word());
        eq("time", edit("Time", WordDict.translated("time", "hour"), List.of(WordDict.translated("time", "age")), List.of()).word());
    }

    /** The edit takes the place of the whole record, so the field has all of it. */
    private static void allSensesOfOwn() {
        WordDict.Sense noun = new WordDict.Sense("noun", "", "an animal"), verb = new WordDict.Sense("verb", "", "to carry");
        WordDict.Sense other = new WordDict.Sense("noun", "", "a grizzly");
        WordDict.Entry own = new WordDict.Entry("Bear", List.of(noun, verb)), bear = new WordDict.Entry("bear", List.of(other));
        eq("an animal; to carry", new TranslationEdit("bear", own, List.of(noun), List.of(bear), List.of(own), List.of()).initial());
        eq("a grizzly; an animal; to carry",
                new TranslationEdit("bear", own, List.of(other, verb), List.of(bear), List.of(own), List.of()).initial());
        eq("a grizzly", new TranslationEdit("bear", bear, List.of(other), List.of(bear), List.of(own), List.of()).initial());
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

    /** The reader took the mark off the only sense and writes a translation from scratch: it is still about that article. */
    private static void nothingChosen() {
        WordDict.Entry go = WordDict.translated("go", "move");
        WordDict.Entry ownGo = WordDict.translated("GO", "travel");
        WordDict.Entry ownWent = WordDict.translated("Went", "moved");
        eq("go", unmarked("went", List.of(go), List.of()).word());
        eq("", unmarked("went", List.of(go), List.of()).initial());
        eq("GO", unmarked("went", List.of(go), List.of(ownGo)).word());
        eq("Went", unmarked("went", List.of(go), List.of(ownWent)).word());
        // Which of the articles is meant is not known, and an expression is not the tapped word.
        WordDict.Entry leaf = WordDict.translated("leaf", "foliage");
        WordDict.Entry leave = WordDict.translated("leave", "depart");
        eq("leaves", unmarked("leaves", List.of(leaf, leave), List.of()).word());
        eq("went", unmarked("went", List.of(WordDict.translated("go up", "rise")), List.of()).word());
    }

    private static TranslationEdit unmarked(String tapped, List<WordDict.Entry> dictionary, List<WordDict.Entry> own) {
        return new TranslationEdit(tapped, null, List.of(), dictionary, own, List.of());
    }

    private static TranslationEdit edit(String tapped, WordDict.Entry chosen, List<WordDict.Entry> dictionary,
            List<WordDict.Entry> own) {
        return new TranslationEdit(tapped, chosen, chosen.senses, dictionary, own, List.of());
    }
}
