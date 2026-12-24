package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** The parts of a word which is not in the dictionary, and its other spellings which are. */
final class WordPartsTest {
    private static WordDict dict;

    public static void main(String[] args) throws IOException {
        Path file = Files.createTempFile("word-parts", ".tsv");
        try {
            List<String> rows = new ArrayList<>(List.of("almost\talmost\tadverb\t\tпочти", "aluminium\taluminium\tnoun\t\tалюминий",
                    "assurance\tassurance\tnoun\t\tзаверение", "calorie\tcalorie\tnoun\t\tкалория", "check\tcheck\tnoun\t\tпроверка",
                    "check\tcheck\tverb\t\tпроверять", "elf\telf\tnoun\t\tэльф", "flood\tflood\tnoun\t\tнаводнение",
                    "happy\thappy\tadjective\t\tсчастливый", "humour\thumour\tnoun\t\tюмор", "large\tlarge\tadjective\t\tбольшой",
                    "light\tlight\tnoun\t\tсвет", "look\tlook\tverb\t\tглядеть", "mark\tMark\tproper_noun\t\tМарк",
                    "missive\tmissive\tnoun\t\tпослание", "raise\traise\tverb\t\tподнимать", "recycle\trecycle\tverb\t\tперерабатывать", "reputable\treputable\tadjective\t\tсолидный",
                    "shirt\tshirt\tnoun\t\tрубашка", "smolder\tsmolder\tverb\t\tтлеть", "something\tsomething\tpronoun\t\tчто-то",
                    "starve\tstarve\tverb\t\tголодать", "stop\tstop\tnoun\ta\tостановка", "stop\tstop\tnoun\tb\tстопор",
                    "stop\tstop\tnoun\tc\tточка", "stop\tstop\tnoun\td\tрегистр", "survive\tsurvive\tverb\t\tвыжить",
                    "wife\twife\tnoun\t\tжена"));
            Files.write(file, rows);
            dict = new WordDict(file.toFile());
            parts();
            spellings();
            known();
        } finally {
            Files.delete(file);
        }
        System.out.println("WordPartsTest: ok");
    }

    private static void parts() throws IOException {
        eq("shirt -less", parts("shirtless"));
        eq("shirt -less", parts("Shirtless"));
        eq("happy -ness", parts("happiness"));
        eq("recycle -able", parts("recyclable"));
        eq("recycle -er", parts("recyclers"));
        eq("survive un-…-able", parts("unsurvivable"));
        eq("over- large", parts("overlarge"));
        eq("re- check", parts("rechecked"));
        eq("dis- reputable", parts("disreputable"));
        eq("calorie starve", parts("calorie-starved"));
        eq("non- stop", parts("non-stop"));
        eq("", parts("look-alike"));   // one part is unknown: nothing
        eq("shirt light", parts("shirt-and-light"));
        for (String none : List.of("floodlight", "midwives", "dismissive", "realmost", "reassurance", "guzzlas", "markless", "ness", "", "-",
                "give up", "check-up")) eq("", parts(none));
        eq("check", parts("check-to-check"));   // each part once
        eq("flood light", parts("flood-light-flooded"));
        for (String phrase : List.of("shirt\u2014light", "shirt\u2013light", "shirt\nlight", "shirt\nless", "shirt, light")) eq("", parts(phrase));
        eq(3, WordParts.of(dict, "stopless").get(0).entry().senses.size());   // four in the dictionary
        for (WordParts.Part p : WordParts.of(dict, "rechecked")) {
            if (p.entry() != null) eq(1, p.entry().senses.size());   // the verb only: the noun is not done again
            else eq(true, WordParts.AFFIXES.contains(p.affix()));
        }
    }

    private static void spellings() throws IOException {
        eq("look", found("lookin"));
        eq("something", found("somethin'"));
        eq("", found("elfin"));   // elfing is no word, though elf is
        eq("", found("raisin"));   // nor is raisin raising
        eq("raise", found("raising"));
        eq("aluminium", found("aluminum"));
        eq("humour", found("humor"));
        eq("smolder", found("smouldered"));
        eq("", String.join(" ", dict.lookup("Lookin", true).stream().map(e -> e.headword).toList()));   // a name in its text
    }

    private static void known() {
        eq(true, dict.translatesInto("юмор"));
        eq(true, dict.translatesInto("Что-то"));
        eq(true, dict.translatesInto("жена"));   // the end of the file
        eq(false, dict.translatesInto("юмо"));
        eq(false, dict.translatesInto("гуззласы"));
        eq(false, dict.translatesInto("юмор гуззласы"));
        eq(false, dict.translatesInto("humour"));
    }

    private static String parts(String word) throws IOException { return String.join(" ", names(WordParts.of(dict, word))); }

    private static List<String> names(List<WordParts.Part> parts) {
        List<String> out = new ArrayList<>();
        for (WordParts.Part p : parts) out.add(p.affix() != null ? p.affix() : p.entry().headword);
        return out;
    }

    private static String found(String word) throws IOException {
        return String.join(" ", dict.lookup(word).stream().map(e -> e.headword).toList());
    }
}
