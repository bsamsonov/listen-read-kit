package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class SenseHintTest {
    public static void main(String[] args) {
        WordDict.Sense arrow = sense("стрелка");
        WordDict.Sense ladder = sense("лестница, стремянка; трап");
        WordDict.Sense stairs = sense("лестница");
        WordDict.Sense step = sense("ступенька");
        List<WordDict.Entry> entries = List.of(entry(arrow, ladder), entry(stairs, step));
        eq(ladder, SenseHint.find(entries, "Мы поднялись по лестнице."));
        eq(ladder, SenseHint.find(entries, "ТРАП!"));
        eq(arrow, SenseHint.find(entries, "Лестница и стрелка."));
        eq(step, SenseHint.find(entries, "Сломанная ступенька."));
        eq(null, SenseHint.find(entries, "Строгий судья."));
        eq(null, SenseHint.find(entries, "Без совпадений."));
        eq(null, SenseHint.find(entries, null));
        eq(null, SenseHint.find(entries, ""));
        eq(null, SenseHint.find(entries, "123 !"));
        eq(null, SenseHint.find(null, "Лестница"));
        eq(null, SenseHint.find(List.of(), "Лестница"));
        eq(null, SenseHint.find(List.of(entry()), "Лестница"));

        eq(step, SenseHint.find(List.of(entry(sense("ступени"), step)), "Одна ступенька."));   // the very word first

        matches("гнёзда", "ГНЕЗДО.");
        matches("вина", "Признал вину.");
        matches("доля", "Свою долю.");
        matches("дом", "Перед домом.");
        matches("пожертвовать", "Пожертвуй!");
        matches("смертный одр", "К смертным одрам.");
        matches("заключать в тюрьму", "Его заключали в тюрьму.");
        misses("заключать в тюрьму", "Его заключали договоры.");
        misses("заключать в тюрьму", "Заключали под стражу, показали тюрьму.");
        misses("дело", "День. Делить.");
        misses("дать", "Дата.");
        misses("на", "На столе.");
        misses("не в", "Не в доме.");
        misses("; , ...", "Дом.");
        for (String pair : ("думать~думаю думать~думал знать~знаю читать~читает иметь~имею вернуть~вернет "
                + "вернуть~вернем тронуть~тронет слабый~слаб слабый~слабо чистый~чиста пустой~пусто "
                + "плохой~плохо нужный~нужно край~краев герой~героев поле~полей армия~армий "
                + "улица~улицей туча~тучей речь~речами дело~дел рука~рук слово~слов "
                + "книга~книг видеть~видит держать~держат верить~верю дело~деле новый~новая "
                + "кожа~кожи дух~духи рисковать~рискуя заниматься~занимались").split(" ")) {
            matches(pair.split("~")[0], pair.split("~")[1]);
        }
        for (String pair : ("будить~будет будить~будем делить~делает делить~делали давить~давал плавить~плавает "
                + "другой~друг какой~как такой~так порой~пор пора~пор надо~над "
                + "тема~тем стол~столько поток~потом пот~потом право~правда друг~другой "
                + "друг~другие боль~больше боль~большую простить~просто последний~после целый~цели "
                + "кот~который вина~вино").split(" ")) {
            misses(pair.split("~")[0], pair.split("~")[1]);
        }
        System.out.println("SenseHintTest: OK");
    }

    private static WordDict.Sense sense(String translations) {
        return new WordDict.Sense("", "", translations);
    }

    private static WordDict.Entry entry(WordDict.Sense... senses) {
        return new WordDict.Entry("word", List.of(senses));
    }

    private static void matches(String variant, String sentence) {
        WordDict.Sense sense = sense(variant);
        eq(sense, SenseHint.find(List.of(entry(sense)), sentence));
    }

    private static void misses(String variant, String sentence) {
        eq(null, SenseHint.find(List.of(entry(sense(variant))), sentence));
    }
}
