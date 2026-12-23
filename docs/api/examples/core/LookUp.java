package docs.core;

import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.core.Words;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LookUp {
    /** Everything the dictionary has for the expressions around a word and for the word itself. */
    static List<WordDict.Entry> find(WordDict dict, Words word) throws IOException {
        List<String> queries = new ArrayList<>(word.expressions());
        queries.add(word.word());
        Map<String, WordDict.Entry> found = new LinkedHashMap<>();
        for (String query : queries) {
            for (WordDict.Entry entry : dict.lookup(query)) found.putIfAbsent(entry.headword, entry);
        }
        return new ArrayList<>(found.values());
    }

    public static void main(String[] args) throws IOException {
        File tsv = File.createTempFile("dict", ".tsv");
        tsv.deleteOnExit();
        // key, headword, part of speech, gloss, translations; sorted by the bytes of the key
        Files.write(tsv.toPath(), List.of(
                "give\tgive\tverb\ttransfer\tgeben",
                "give up\tgive up\tverb\t\taufgeben",
                "happy\thappy\tadjective\tglad\tglücklich, froh"), StandardCharsets.UTF_8);

        WordDict dict = new WordDict(tsv, "nicht: ");
        List<WordDict.Entry> found = find(dict, Words.next("She gave up.", 4));
        check(found.size() == 2 && found.get(0).headword.equals("give up") && found.get(1).headword.equals("give"));

        WordDict.Sense negated = dict.lookup("unhappy").get(0).senses.get(0);
        check(dict.lookup("unhappy").get(0).headword.equals("unhappy"));
        check(negated.translations.equals("nicht: glücklich, froh") && negated.gloss.equals("not: glad"));
        check(negated.pos.equals("adjective"));
        check(dict.lookup("Gives,").get(0).headword.equals("give"));
        check(dict.lookup("zebra").isEmpty() && dict.lookup("").isEmpty() && dict.lookup(null).isEmpty());

        WordDict.Entry own = WordDict.translated(" zebra ", "das\nZebra");
        check(own.headword.equals("zebra") && own.senses.get(0).translations.equals("das Zebra"));
        check(own.senses.get(0).pos.isEmpty() && own.senses.get(0).gloss.isEmpty());
        check(WordDict.translated("zebra", " ") == null && WordDict.translated(null, "x") == null);

        WordDict.Entry made = new WordDict.Entry("zebra", List.of(new WordDict.Sense("noun", "", "Zebra")));
        check(made.senses.size() == 1);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
