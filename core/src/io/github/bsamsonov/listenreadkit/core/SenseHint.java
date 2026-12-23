package io.github.bsamsonov.listenreadkit.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The dictionary sense which a Russian translation of the sentence uses. Words are compared by their beginning,
 * without a morphology library: a sense that is missed costs less than a wrong one.
 */
@Internal
public final class SenseHint {
    private static final Pattern WORD = Pattern.compile("[а-я]+");
    /**
     * Endings after a short stem, "in the dictionary-in the sentence": of a noun, an adjective, a verb.
     * The vowel of a verb is in the stem (дума|ть - дума|ет) or named (буд|ить - буд|ит), so that будить is not будет.
     */
    private static final Pattern ENDINGS = Pattern.compile(
            "-([ауыие]|[аое]м|ами|ах|ов|ей)|[ао]-|а-([уыие]|[ое]й|ам|ами|ах)|о-([ауе]|ом|ам|ами|ах)|е-([яю]|е[мй]|ям|ями|ях)"
            + "|й-([июяе]|е[мйв]|ям|ями|ях)|ь-([июяе]|ью|е[мй]|[ая]м|[ая]ми|[ая]х)|я-([юией]|ей|ям|ями|ях)"
            + "|[ыио]й-([ыио]й|[ая]я|[оеыи]е|[ое]го|[ое]му|[ыиое]м|[ыи]х|[ую]ю|ей|[ыи]ми)"
            + "|(ть(ся)?-(л|ла|ло|ли|в|ю|ет|ешь|ем|ете|ют|й|йте|я)|ить(ся)?-(ю|ишь|ит|им|ите|[ая]т)"
            + "|[аяе]ть(ся)?-(ишь|ит|им|ите|[ая]т)|уть(ся)?-(у|ет|ешь|ем|ете|ут))(ся|сь)?");
    /** Short forms of an adjective: after three letters they are too often another word (целый - цели). */
    private static final Pattern SHORT_ADJECTIVE = Pattern.compile("[ыи]й-[аоыи]?|ой-[оы]");
    /** Frequent words which look like a form of another one: поток, простить, последний. */
    private static final Pattern FREQUENT = Pattern.compile("потом|просто|больше|вместе|перед|после|против|пор|над|тем");

    private SenseHint() {}

    /** The first sense with a translation variant all words of which are in the sentence, null if there is none. */
    public static WordDict.Sense find(List<WordDict.Entry> entries, String sentenceTranslation) {
        if (entries == null || entries.isEmpty() || sentenceTranslation == null) return null;
        List<String> sentence = words(sentenceTranslation);
        if (sentence.isEmpty()) return null;
        // The very word further down is a better match than a similar one above.
        WordDict.Sense exact = find(entries, sentence, String::equals);
        return exact != null ? exact : find(entries, sentence, SenseHint::same);
    }

    private static WordDict.Sense find(List<WordDict.Entry> entries, List<String> sentence, BiPredicate<String, String> same) {
        for (WordDict.Entry entry : entries) {
            for (WordDict.Sense sense : entry.senses) {
                for (String variant : sense.translations.split("[,;]")) {
                    List<String> phrase = words(variant);
                    if (phrase.stream().anyMatch(w -> w.length() >= 3)
                            && phrase.stream().allMatch(w -> sentence.stream().anyMatch(t -> same.test(w, t)))) return sense;
                }
            }
        }
        return null;
    }

    private static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(text.toLowerCase(Locale.ROOT).replace('ё', 'е'));
        while (matcher.find()) words.add(matcher.group());
        return words;
    }

    /** Whether word b of the sentence is a form of word a of the dictionary. */
    private static boolean same(String a, String b) {
        if (a.equals(b)) return true;
        if (FREQUENT.matcher(b).matches()) return false;
        int min = Math.min(a.length(), b.length());
        int max = Math.max(a.length(), b.length());
        int n = 0;
        while (n < min && a.charAt(n) == b.charAt(n)) n++;
        if (n >= 5 && n >= max - 4 && n >= min - 3) return true;
        if (n >= 4 && a.substring(n).equals("овать") && b.substring(n).matches("у[йя]")) return true;
        // The endings can begin with the same letters: нов|ый - нов|ые
        for (int stem = n; stem >= 3 && stem >= n - 2; stem--) {
            String endings = a.substring(stem) + "-" + b.substring(stem);
            if (ENDINGS.matcher(endings).matches() || stem >= 4 && SHORT_ADJECTIVE.matcher(endings).matches()) return true;
        }
        return false;
    }
}
