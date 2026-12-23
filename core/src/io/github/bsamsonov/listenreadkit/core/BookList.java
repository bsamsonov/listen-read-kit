package io.github.bsamsonov.listenreadkit.core;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

/** What two lists of books have in common: how they are searched and sorted. */
public final class BookList {
    /** NEW: books never opened first, then the last opened; OPENED: the last opened first. */
    public enum Sort {
        NEW, OPENED, TITLE, AUTHOR, FOLDER, ADDED;

        /** The name() kept in the settings; other for null or unknown. */
        public static Sort of(String saved, Sort other) {
            for (Sort sort : values()) if (sort.name().equals(saved)) return sort;
            return other;
        }
    }

    private BookList() {}

    /** Names as a person looks for them: by the rules of the language, "2" before "10", without case; the empty ones last. */
    public static Comparator<String> names() {
        Collator collator = Collator.getInstance();   // not thread safe: one for each comparator
        collator.setStrength(Collator.SECONDARY);
        return (a, b) -> compare(collator, a == null ? "" : Whitespace.strip(a), b == null ? "" : Whitespace.strip(b));
    }

    /** Piece by piece, digits or other characters; digits always go first, so that the order stays transitive. */
    private static int compare(Collator collator, String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return Boolean.compare(a.isEmpty(), b.isEmpty());
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            boolean number = digit(a.charAt(i));
            if (number != digit(b.charAt(j))) return number ? -1 : 1;
            int ei = end(a, i), ej = end(b, j);
            int d = number ? compareNumbers(a.substring(i, ei), b.substring(j, ej))
                    : collator.compare(a.substring(i, ei), b.substring(j, ej));
            if (d != 0) return d;
            i = ei;
            j = ej;
        }
        return Boolean.compare(i < a.length(), j < b.length());
    }

    private static boolean digit(char c) { return c >= '0' && c <= '9'; }

    private static int end(String s, int start) {
        int end = start + 1;
        while (end < s.length() && digit(s.charAt(end)) == digit(s.charAt(start))) end++;
        return end;
    }

    private static int compareNumbers(String a, String b) {
        a = a.replaceFirst("^0+", "");
        b = b.replaceFirst("^0+", "");
        return a.length() != b.length() ? Integer.compare(a.length(), b.length()) : a.compareTo(b);
    }

    /** The books with every word of the query in their text, sorted; the current one is first in any order. */
    public static <B> List<B> visible(List<B> books, String query, Function<B, String> text, Predicate<B> current,
                                      Comparator<B> order) {
        String[] words = Whitespace.strip(query).toLowerCase(Locale.ROOT).split("\\s+");
        List<B> result = new ArrayList<>();
        for (B book : books) {
            String searchable = text.apply(book).toLowerCase(Locale.ROOT);
            boolean matches = true;
            for (String word : words) if (!searchable.contains(word)) matches = false;
            if (matches) result.add(book);
        }
        result.sort(Comparator.comparing((B book) -> !current.test(book)).thenComparing(order));
        return result;
    }
}
