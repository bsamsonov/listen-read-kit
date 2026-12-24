package io.github.bsamsonov.listenreadkit.core;

import io.github.bsamsonov.listenreadkit.core.OnlineVariants.Match;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** Real answers of MyMemory of December 2026 and what the card shows of them. */
final class OnlineVariantsTest {
    private static final Set<String> KNOWN = Set.of("юмор", "гидропоника", "рок");

    public static void main(String[] args) throws IOException {
        eq(List.of("неиспользуемый"), ru("disused", memory("."), machine("неиспользуемый")));
        eq(List.of("парализованный"), ru("paralysed", memory("PARALICH"), machine("парализованный")));
        eq(List.of("звенеть", "Джэнгл-поп"), ru("jangle", memory("Джэнгл-поп"), machine("звенеть")));
        eq(List.of("бормотание"), ru("gibbering", memory("Бормотание"), machine("бормотание")));
        eq(List.of("замедление"), ru("decel", memory("Тормож."), machine("замедление")));
        eq(List.of("Опасное вещество"), ru("hazmat", memory("HAZMAT"), memory("Опасное вещество"), memory("Опасное вещество")));
        eq(List.of("виноградник", "виноградники"), ru("vineyar", memory("ВИНОГРАДНИКИ"), machine("виноградник")));
        // The same word in Russian letters is a translation only if the dictionary uses it.
        eq(List.of("юмор"), ru("humor", memory("юмор"), memory("IUMOR")));
        eq(List.of("Гидропоника"), ru("hydroponic", memory("GIDROPONIKA"), memory("Гидропоника")));
        for (String[] copy : new String[][]{{"guzzlas", "гуззласы"}, {"merthan", "мертан"}, {"raxidike", "раксидик"}, {"dory", "дори"},
                {"roke", "рокэ"}, {"majentra", "мажентра"}, {"bhagaba", "Бхагаба"}}) eq(List.of(), ru(copy[0], machine(copy[1])));
        eq(List.of(), ru("weps", memory("wEPS"), memory("weps")));
        eq(List.of("УЗИ-тест"), ru("ut", memory("u<g id=\"2\">t</g>"), memory("УЗИ-тест"), memory("УЗИ-тест")));
        eq(List.of("логическое следствие"), ru("sequitur", new Match("sequitur technology", "технология:", false), machine("логическое следствие")));
        eq(List.of("пробуждение"), ru("wakening", new Match("Wakening.", "пробуждение.", false), memory("Пробуждение")));
        eq(List.of("механик"), OnlineVariants.plausible("Mech’s", "ru", List.of(new Match("mech's", "механик", true)), KNOWN::contains));
        eq(List.of(), ru("gonna", new Match("gonna", null, true), new Match(null, "буду", true)));
        eq(List.of(), ru("gonna", machine("x".repeat(3) + "буду".repeat(30))));
        eq(List.of("а", "б", "в", "г", "д"), ru("letters", memory("е"), machine("а"), machine("б"), machine("в"), machine("г"), machine("д")).stream()
                .limit(5).toList());
        eq(5, ru("letters", memory("е"), machine("а"), machine("б"), machine("в"), machine("г"), machine("д")).size());
        // Other languages: the word itself in the answer means that there is no translation.
        eq(List.of("blask"), OnlineVariants.plausible("glitz", "pl", List.of(memoryOf("glitz", "Glitz"), new Match("glitz", "blask", true)), t -> false));
        eq(List.of(), OnlineVariants.plausible("jangle", "de", List.of(memoryOf("jangle", "Jangle pop")), t -> false));
        eq(List.of("белькотіння"), OnlineVariants.plausible("gibbering", "uk", List.of(new Match("gibbering", "белькотіння", true)), t -> false));
        // One line of the memory with nothing to support it can be anything.
        eq(List.of(), ru("pre", memory("обнаженный подросток"), memory("пред"), memory("до")));
        eq(List.of("предварительный", "до"), ru("pre", memory("обнаженный подросток"), machine("предварительный"), memory("до")));
        eq(List.of("предварительный", "до начала"), ru("pre", memory("до начала"), machine("предварительный"), memory("До начала")));
        eq(List.of("голодный", "мало калорий"), ru("calorie-starved", memory("мало калорий"), machine("голодный")));
        for (String same : List.of("calorie-starved", "Calorie starved", "le calorie-starved")) {
            eq(List.of(), OnlineVariants.plausible("calorie-starved", "fr", List.of(new Match("calorie-starved", same, true)), t -> false));
        }
        eq(List.of(), ru("le", memory("ХХХ"), machine("le")));
        eq(List.of("грудина"), ru("sternum", memory("грудина"), memory("кость"), memory("Грудина")));
        eq(List.of("навязчивый", "Одержимым"), ru("obsessive", new Match("Obsessive.", "Одержимым.", false), machine("навязчивый")));
        eq(List.of(), OnlineVariants.plausible("jangle", "de", List.of(memoryOf("jangle", "Geklimper")), t -> true));
        phrases();
        supported();
        doubtful();
        System.out.println("OnlineVariantsTest: ok");
    }

    private static void phrases() {
        eq(List.of("он попробовал"), OnlineVariants.ofPhrase("he gave it a shot", "ru", List.of(new Match("he gave it a shot", "он попробовал", true),
                new Match("I gave it a shot", "Но я попробовал", false), new Match("He gave it a shot.", "Любой текст", false))));
        eq(List.of("борьба с пожарами", "ППЗ"), OnlineVariants.ofPhrase("fire control", "ru", List.of(memoryOf("fire control", "борьба с пожарами"),
                memoryOf("Fire control", "ППЗ"), memoryOf("GAS FIRE CONTROL", "КОНТРОЛЬ ГАЗОВОГО ПОЖАРА"))));
        eq(List.of("Наоми Нагата"), OnlineVariants.ofPhrase("Naomi Nagata", "ru", List.of(new Match("Naomi Nagata", "Наоми Нагата", true))));
        eq(List.of("корабль OPA"), OnlineVariants.ofPhrase("OPA ship", "ru", List.of(new Match("OPA ship", "корабль OPA", true))));
        for (String none : List.of("OPA ship", "opa-ship.", "", "...", "<b>корабль</b>", "а".repeat(90))) {
            eq(List.of(), OnlineVariants.ofPhrase("OPA ship", "ru", List.of(new Match("OPA ship", none, true))));
        }
        eq(List.of("le vaisseau OPA ship"), OnlineVariants.ofPhrase("OPA ship", "fr", List.of(new Match("OPA ship", "le vaisseau OPA ship", true))));
        eq(List.of(), OnlineVariants.ofPhrase("OPA ship", "fr", List.of(new Match("OPA ship", "OPA Ship", true))));
    }

    /** Lines of the memory which support each other, and copied words which are translations. */
    private static void supported() throws IOException {
        eq(List.of("при кровотечении", "Кровотечение"), ru("hemorrhagic", memory("шок"), memory("при кровотечении;"), memory("Кровотечение")));
        eq(List.of("Извлечение", "извлечения"), ru("retrieval", memory("заказа"), memory("Извлечение"), new Match("retrieval,", "извлечения,", false)));
        eq(List.of("Смягчитель"), ru("emollient", memory("Смягчитель"), new Match("Emollient additive", "Смягчающая добавка", false)));
        eq(List.of(), ru("emollient", memory("Смягчитель"), new Match("Emollients", "Смягчающая добавка", false)));
        eq(List.of(), ru("whiny", memory("аптечка"), memory("<b>аптечка</b>")));   // the same line, spoiled
        eq(List.of(), ru("hippos", memory("Гиппос"), new Match("Hippos:", "Бегемоты:", false)));
        // People write the copied word in their texts, and not as a name.
        eq(List.of("апвеллинг"), ru("upwelling", machine("апвеллинг"),
                new Match("Oceanic upwelling was unlikely.", "Океанический апвеллинг вряд ли был.", false)));
        eq(List.of(), ru("kenon", machine("кенон"), new Match("Lake Kenon is there.", "Там озеро Кенон.", false)));
        // A part of the word is a word of the dictionary, and its translation is there.
        WordDict dict = dict("archipelago:noun:архипелаг", "cock:noun:петух, половой орган", "fuck:verb:трахать",
                "graphic:adjective:графический", "kit:noun:аптечка, шок, секунда", "magic:noun:магия",
                "molecule:noun:молекула", "naked:adjective:голый, обнажённый", "organ:noun:орган", "whiner:noun:плаксивый");
        for (String[] real : new String[][]{{"protomolecule", "протомолекула"}, {"protomolecule's", "протомолекулы"}, {"archipelagons", "архипелаги"},
                {"steganographic", "стеганографический"}}) {
            eq(List.of(real[1]), OnlineVariants.plausible(real[0], "ru", List.of(new Match(real[0], real[1], true)), dict));
        }
        for (String[] copy : new String[][]{{"guzzlas", "гуззласы"}, {"kagh", "каг"}, {"mechreft", "мехрефт"}, {"cargish", "каргишский"}}) {
            eq(List.of(), OnlineVariants.plausible(copy[0], "ru", List.of(new Match(copy[0], copy[1], true)), dict));
        }
        // The memory says it twice and it is still not shown.
        for (String rude : List.of("обнаженный", "Обнажённого", "трахать")) eq(List.of(), OnlineVariants.plausible("medkit", "ru", twice(rude), dict));
        for (String good : List.of("аптечка", "половина", "орган")) eq(List.of(good), OnlineVariants.plausible("medkit", "ru", twice(good), dict));
    }

    /** One word of the memory with no support: shown apart, if the dictionary uses it. */
    private static void doubtful() throws IOException {
        WordDict dict = dict("kit:noun:аптечка, шок, до", "naked:adjective:голый", "whiner:noun:плаксивый, нытик, раз, два, три, четыре, пять");
        eq(List.of("аптечка"), doubtful("medkit", dict, memory("medkit"), memory("АПТЕЧКА"), memory("Медкомплект"), machine("шок")));
        eq(List.of("плаксивый"), doubtful("whiny", dict, memory("плаксивый"), new Match("Why I'm so whiny?", "нытик", false)));
        eq(List.of(), doubtful("whiny", dict, memory("голый"), memory("плаксивый нытик"), memory("Гиппос"), memory("до"), memory("ХХХ")));
        eq(List.of(), doubtful("pre", dict, memory("шок")));
        eq(List.of("плаксивый", "нытик", "четыре"), doubtful("whiny", dict, memory("плаксивый"), memory("нытик"), memory("Нытик"), memory("четыре"), memory("пять")));
        eq(List.of(), OnlineVariants.doubtful("whiny", "de", List.of(memoryOf("whiny", "weinerlich")), dict));
    }

    private static List<String> doubtful(String word, WordDict dict, Match... matches) {
        List<Match> list = new ArrayList<>();
        for (Match m : matches) list.add(m.segment().isEmpty() ? new Match(word, m.translation(), m.machine()) : m);
        return OnlineVariants.doubtful(word, "ru", list, dict);
    }

    private static List<Match> twice(String text) { return List.of(memoryOf("medkit", text), memoryOf("Medkit", text)); }

    /** Each line is word:part of speech:translations, in the order of the words. */
    private static WordDict dict(String... lines) throws IOException {
        File file = File.createTempFile("dict", ".tsv");
        file.deleteOnExit();
        StringBuilder rows = new StringBuilder();
        for (String line : lines) {
            String[] f = line.split(":");
            rows.append(String.join("\t", f[0], f[0], f[1], "", f[2])).append('\n');
        }
        Files.writeString(file.toPath(), rows);
        return new WordDict(file);
    }

    private static Match machine(String text) { return new Match("", text, true); }
    private static Match memory(String text) { return new Match("", text, false); }
    private static Match memoryOf(String word, String text) { return new Match(word, text, false); }

    /** An empty segment stands for the word itself. */
    private static List<String> ru(String word, Match... matches) {
        List<Match> list = new ArrayList<>();
        for (Match m : matches) list.add(m.segment() != null && m.segment().isEmpty() ? new Match(word, m.translation(), m.machine()) : m);
        return OnlineVariants.plausible(word, "ru", list, KNOWN::contains);
    }
}
