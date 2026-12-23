package io.github.bsamsonov.listenreadkit.text;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TocTreeTest {
    private static final List<TocEntry> CHAPTERS = List.of(
            new TocEntry("Part", 0, 0),
            new TocEntry("Chapter", 2, 10),
            new TocEntry("Section", 5, 20),
            new TocEntry("Topic", 6, 20),
            new TocEntry("Detail", 7, 25),
            new TocEntry("Example", 9, 30),
            new TocEntry("Another chapter", 1, 40),
            new TocEntry("Another part", 0, 50),
            new TocEntry("Preface", 3, 60));

    public static void main(String[] args) {
        branches();
        currentPath();
        otherOrder();
        oneBasedLevels();
        emptyAndSingle();
        System.out.println("TocTreeTest: ok");
    }

    private static void branches() {
        TocTree tree = new TocTree(CHAPTERS, -1);
        eq(null, tree.current);
        eq(List.of("Part", "Chapter", "Another chapter", "Another part", "Preface"), titles(tree));
        TocTree.Node root = tree.visible().get(0), chapter = tree.visible().get(1);
        eq(root, chapter.parent);
        eq(1, chapter.depth);
        tree.toggle(chapter);
        TocTree.Node section = tree.visible().get(2);
        eq(chapter, section.parent);
        eq(2, section.depth);
        eq(List.of("Part", "Chapter", "Section", "Another chapter", "Another part", "Preface"), titles(tree));
        tree.toggle(root);
        eq(List.of("Part", "Another part", "Preface"), titles(tree));
        tree.toggle(root);
        eq(List.of("Part", "Chapter", "Section", "Another chapter", "Another part", "Preface"), titles(tree));
        tree.toggle(chapter);
        eq(List.of("Part", "Chapter", "Another chapter", "Another part", "Preface"), titles(tree));
    }

    private static void currentPath() {
        TocTree tree = new TocTree(CHAPTERS, 24);
        eq("Topic", tree.current.entry.title);
        eq(List.of("Part", "Chapter", "Section", "Topic", "Detail", "Another chapter", "Another part", "Preface"), titles(tree));
        eq(false, tree.visible().get(4).expanded);
        eq("Preface", new TocTree(CHAPTERS, 100).current.entry.title);
    }

    /** The contents of an EPUB may list the appendix before the chapters. */
    private static void otherOrder() {
        List<TocEntry> entries = List.of(new TocEntry("Two", 1, 50), new TocEntry("Scene", 2, 60), new TocEntry("One", 1, 10),
                new TocEntry("Appendix", 1, 90), new TocEntry("Notes", 1, 5));
        eq("Scene", new TocTree(entries, 70).current.entry.title);
        eq("One", new TocTree(entries, 49).current.entry.title);
        eq("Notes", new TocTree(entries, 9).current.entry.title);
        eq(null, new TocTree(entries, 4).current);
    }

    private static void oneBasedLevels() {
        TocTree tree = new TocTree(List.of(new TocEntry("Part", 1, 0), new TocEntry("Chapter", 2, 10),
                new TocEntry("Section", 3, 20)), 0);
        eq(List.of("Part", "Chapter"), titles(tree));
        eq(0, tree.current.depth);
    }

    private static void emptyAndSingle() {
        TocTree empty = new TocTree(List.of(), 0);
        eq(List.of(), empty.visible());
        eq(null, empty.current);

        TocTree single = new TocTree(List.of(new TocEntry("Chapter", 4, 10)), 10);
        eq(List.of("Chapter"), titles(single));
        eq(single.current, single.visible().get(0));
        eq(false, single.current.hasChildren);
        single.toggle(single.current);
        eq(false, single.current.expanded);
        eq(List.of("Chapter"), titles(single));
    }

    private static List<String> titles(TocTree tree) {
        return tree.visible().stream().map(node -> node.entry.title).toList();
    }
}
