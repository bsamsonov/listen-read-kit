package io.github.bsamsonov.listenreadkit.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class BookListTest {
    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        sorted("2", "10");
        sorted("Book 2", "Book 10", "Book 10a");
        sorted("6", "007", "8");
        eq(0, BookList.names().compare("Book 007", "book 7"));
        sorted("apple", "Banana", "cherry");
        eq(0, BookList.names().compare("  War", "war"));
        sorted("9999999999999999999999", "10000000000000000000000");
        sorted("Book", "Book 1");
        sorted("a", "z", "");
        sorted("a", "z", null);
        eq(0, BookList.names().compare("", null));

        List<String> mixed = names("Яблоко", "apple", "Арбуз", "Zoo");
        eq(List.of("apple", "Zoo", "Арбуз", "Яблоко"), mixed);
        List<String> reversed = new ArrayList<>(mixed);
        Collections.reverse(reversed);
        reversed.sort(BookList.names());
        eq(mixed, reversed);

        transitive("", null, " ", "1", "01", "2", "10", "a", "A", "a1", "a 1", "a01", "a2b", "a10", "ab", "a-b", "1a",
                "-1", ".", "Book", "Book 2", "Book 10", "Book: end", "Книга 2", "книга", "é", "e", "f", "٢", "½");

        List<String> books = List.of("Dune 10", "Emma", "Dune 2", "Ulysses");
        eq(List.of("Dune 2", "Dune 10", "Emma", "Ulysses"), visible(books, "", null));
        eq(List.of("Ulysses", "Dune 2", "Dune 10", "Emma"), visible(books, "", "Ulysses"));
        eq(List.of("Dune 10", "Dune 2"), visible(books, " dune ", "Dune 10"));
        eq(List.of("Dune 10"), visible(books, "10 DUNE", null));
        eq(List.of("Dune 2", "Dune 10"), visible(books, "dune", "Emma"));
        eq(List.of("Ulysses", "Emma", "Dune 10", "Dune 2"),
                BookList.visible(books, "", Function.identity(), "Ulysses"::equals, BookList.names().reversed()));

        eq(BookList.Sort.NEW, BookList.Sort.of(null, BookList.Sort.NEW));
        eq(BookList.Sort.TITLE, BookList.Sort.of("title", BookList.Sort.TITLE));
        eq(BookList.Sort.AUTHOR, BookList.Sort.of("AUTHOR", BookList.Sort.NEW));
        System.out.println("BookListTest: OK");
    }

    private static List<String> names(String... values) {
        List<String> result = new ArrayList<>(Arrays.asList(values));
        result.sort(BookList.names());
        return result;
    }

    private static void sorted(String... expected) {
        List<String> shuffled = new ArrayList<>(Arrays.asList(expected));
        Collections.reverse(shuffled);
        shuffled.sort(BookList.names());
        eq(Arrays.asList(expected), shuffled);
    }

    private static void transitive(String... values) {
        var names = BookList.names();
        for (String a : values) for (String b : values) {
            eq(Integer.signum(names.compare(a, b)), -Integer.signum(names.compare(b, a)));
            for (String c : values) {
                if (names.compare(a, b) <= 0 && names.compare(b, c) <= 0 && names.compare(a, c) > 0) {
                    throw new AssertionError("not transitive: " + a + " | " + b + " | " + c);
                }
            }
        }
    }

    private static List<String> visible(List<String> books, String query, String current) {
        return BookList.visible(books, query, Function.identity(), b -> b.equals(current), BookList.names());
    }
}
