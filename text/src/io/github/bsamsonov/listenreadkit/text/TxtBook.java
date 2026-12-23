package io.github.bsamsonov.listenreadkit.text;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class TxtBook {
    private TxtBook() {}

    static Book read(InputStream in, String fileName, boolean meta) throws IOException {
        String name = fileName == null ? "" : fileName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        int extension = name.lastIndexOf('.');
        String title = extension > 0 ? name.substring(0, extension) : name;
        if (meta) return new Book(title, "", "", List.of(), List.of());

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
        String text = decode(bytes.toByteArray()).replace("&nbsp;", "\u00a0");
        Books.Letters letters = new Books.Letters();
        letters.add(text);
        String lang = Books.language("", letters);

        List<Block> blocks = new ArrayList<>();
        Markup.Text paragraph = new Markup.Text();
        String[] lines = text.split("\\R", -1);
        boolean join = hasParagraphBreak(lines);
        for (String line : lines) {
            if (blank(line)) {
                if (!paragraph.isEmpty()) blocks.add(paragraph.block(Block.PARAGRAPH, 0));
                continue;
            }
            paragraph.append(" ", 0);
            paragraph.append(line, 0);
            if (!join && !paragraph.isEmpty()) blocks.add(paragraph.block(Block.PARAGRAPH, 0));
        }
        if (!paragraph.isEmpty()) blocks.add(paragraph.block(Block.PARAGRAPH, 0));
        return new Book(title, "", lang, blocks, Books.inferChapters(blocks, title));
    }

    private static boolean hasParagraphBreak(String[] lines) {
        boolean sawText = false, sawBlank = false;
        for (String line : lines) {
            if (blank(line)) {
                sawBlank = sawText;
            } else {
                if (sawBlank) return true;
                sawText = true;
            }
        }
        return false;
    }

    private static boolean blank(String line) {
        for (int i = 0; i < line.length(); i++) {
            if (!Markup.isSpace(line.charAt(i)) && line.charAt(i) != '\u00ad') return false;
        }
        return true;
    }

    private static String decode(byte[] bytes) {
        Books.Encoding marked = Books.unicodePrefix(bytes);
        int bom = marked.bom();
        // Only a mark selects UTF-16 or UTF-32: a text which begins with '<' and a zero byte is no evidence here.
        if (bom > 0 && !marked.charset().equals(StandardCharsets.UTF_8))
            return new String(bytes, bom, bytes.length - bom, marked.charset());
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, bom, bytes.length - bom))
                    .toString();
        } catch (CharacterCodingException invalidUtf8) {
            return new String(bytes, bom, bytes.length - bom, Charset.forName("windows-1251"));
        }
    }
}
