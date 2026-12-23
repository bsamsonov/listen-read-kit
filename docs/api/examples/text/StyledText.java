package docs.text;

import io.github.bsamsonov.listenreadkit.text.Block;
import io.github.bsamsonov.listenreadkit.text.Books;
import io.github.bsamsonov.listenreadkit.text.Markup;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class StyledText {
    static List<String> runs(Block block) {
        List<String> result = new ArrayList<>();
        int[] styles = block.styles();
        for (int i = 0; i < styles.length; i += 3) {
            String part = block.text.substring(styles[i], styles[i + 1]);
            boolean bold = (styles[i + 2] & Block.BOLD) != 0;
            boolean italic = (styles[i + 2] & Block.ITALIC) != 0;
            result.add((bold ? "bold " : "") + (italic ? "italic " : "") + part);
        }
        return result;
    }

    static int wordCount(String text) {
        int count = 0;
        boolean inWord = false;
        for (int i = 0; i < text.length(); i++) {
            boolean space = Markup.isSpace(text.charAt(i));
            if (!space && !inWord) count++;
            inWord = !space;
        }
        return count;
    }

    public static void main(String[] args) throws IOException {
        byte[] html = "<html><p>a <b>bold <i>both</i></b> end</p></html>".getBytes(StandardCharsets.UTF_8);
        Block block = Books.open(new ByteArrayInputStream(html), "x.html").blocks.get(0);
        if (!runs(block).equals(List.of("bold bold ", "bold italic both"))) throw new AssertionError(runs(block));
        if (wordCount(block.text) != 4) throw new AssertionError("words");
        if (!Markup.isSpace('\u00a0') || !Markup.isSpace('\u0085') || Markup.isSpace('\u00ad'))
            throw new AssertionError("spaces");
        if (new Block(Block.EMPTY, 0, "", null).styles().length != 0) throw new AssertionError("empty");
    }
}
