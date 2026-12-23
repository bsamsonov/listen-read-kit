package docs.text;

import io.github.bsamsonov.listenreadkit.text.TocEntry;
import io.github.bsamsonov.listenreadkit.text.TocTree;

import java.util.List;

public final class Contents {
    static void print(TocTree tree) {
        for (TocTree.Node node : tree.visible()) {
            String mark = !node.hasChildren ? "  " : node.expanded ? "- " : "+ ";
            String current = node == tree.current ? " *" : "";
            System.out.println("  ".repeat(node.depth) + mark + node.entry.title + current);
        }
    }

    public static void main(String[] args) {
        List<TocEntry> toc = List.of(new TocEntry("Part 1", 1, 0), new TocEntry("Chapter 1", 2, 1),
                new TocEntry("Section", 3, 5), new TocEntry("Part 2", 1, 20), new TocEntry("Chapter 2", 2, 21));
        int readingBlock = 3;

        TocTree tree = new TocTree(toc, readingBlock);
        print(tree);
        TocTree.Node lastPart = tree.visible().get(tree.visible().size() - 2);
        tree.toggle(lastPart);
        print(tree);
        int jumpTo = lastPart.entry.block;

        if (!tree.current.entry.title.equals("Chapter 1") || tree.current.depth != 1 || jumpTo != 20)
            throw new AssertionError("current");
        if (tree.visible().size() != 4 || tree.current.expanded == false) throw new AssertionError("open");
        if (new TocTree(toc, -1).current != null) throw new AssertionError("before the first entry");
        List<TocEntry> unsorted = List.of(new TocEntry("Late", 1, 9), new TocEntry("Early", 1, 2));
        if (!new TocTree(unsorted, 10).current.entry.title.equals("Late")) throw new AssertionError("order");
    }
}
