package io.github.bsamsonov.listenreadkit.text;

import java.util.ArrayList;
import java.util.List;

public final class TocTree {
    public static final class Node {
        public final TocEntry entry;
        final Node parent;
        public final int depth;
        public boolean hasChildren, expanded;

        Node(TocEntry entry, Node parent) {
            this.entry = entry;
            this.parent = parent;
            depth = parent == null ? 0 : parent.depth + 1;
        }
    }

    private final List<Node> nodes = new ArrayList<>();
    public final Node current;

    public TocTree(List<TocEntry> entries, int currentBlock) {
        Node previous = null, active = null;
        for (TocEntry entry : entries) {
            Node parent = previous;
            while (parent != null && parent.entry.level >= entry.level) parent = parent.parent;
            Node node = new Node(entry, parent);
            if (parent != null) parent.hasChildren = true;
            // The contents need not follow the order of the text
            if (entry.block <= currentBlock && (active == null || entry.block >= active.entry.block)) active = node;
            nodes.add(node);
            previous = node;
        }
        current = active;
        for (Node node : nodes) {
            node.expanded = node.parent == null && node.hasChildren;
        }
        for (Node node = current; node != null; node = node.parent) {
            node.expanded = node.hasChildren;
        }
    }

    public void toggle(Node node) {
        if (node.hasChildren) node.expanded = !node.expanded;
    }

    public List<Node> visible() {
        List<Node> visible = new ArrayList<>();
        Node collapsed = null;
        for (Node node : nodes) {
            if (collapsed != null && node.depth > collapsed.depth) continue;
            visible.add(node);
            collapsed = node.hasChildren && !node.expanded ? node : null;
        }
        return visible;
    }
}
