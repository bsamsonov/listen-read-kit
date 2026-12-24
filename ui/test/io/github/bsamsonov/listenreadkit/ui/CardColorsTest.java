package io.github.bsamsonov.listenreadkit.ui;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.spi.ToolProvider;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** An open card keeps the colors it was made with: the theme may change under it, and its rows are built later. */
final class CardColorsTest {
    private static int theme;

    public static void main(String[] args) throws Exception {
        paletteKeepsTheTheme();
        cardAsksOnlyThePalette();
        System.out.println("CardColorsTest: OK");
    }

    private static void paletteKeepsTheTheme() {
        theme = 1;
        Palette p = new Palette(id -> id ^ theme);
        theme = 2;
        eq(R.color.kit_surface ^ 1, p.surface);
        eq(R.color.kit_text ^ 1, p.text);
        eq(R.color.kit_muted ^ 1, p.muted);
        eq(R.color.kit_accent ^ 1, p.accent);
        eq(R.color.kit_on_accent ^ 1, p.onAccent);
        eq(R.color.kit_selected ^ 1, p.selected);
    }

    /** No device here to build a card on, so the calls in its compiled code are read. */
    private static void cardAsksOnlyThePalette() throws Exception {
        File dir = new File(WordCard.class.getResource("WordCard.class").toURI()).getParentFile();
        List<String> command = new ArrayList<>(List.of("-c", "-p"));
        for (File f : dir.listFiles()) if (f.getName().matches("WordCard(\\$.*)?\\.class")) command.add(f.getPath());
        StringWriter code = new StringWriter();
        PrintWriter out = new PrintWriter(code);
        eq(0, ToolProvider.findFirst("javap").orElseThrow().run(out, out, command.toArray(new String[0])));
        out.flush();
        List<String> late = new ArrayList<>();
        int calls = 0, palettes = 0;
        for (String line : code.toString().split("\n")) {
            if (line.contains("listenreadkit/ui/Ui.")) calls++;
            if (line.contains("listenreadkit/ui/Palette.\"<init>\"")) palettes++;
            // The color of the theme of this moment: directly, or through a helper of Ui which is given no palette
            if (line.contains(".getColor:") || line.matches(".*listenreadkit/ui/Ui\\.(button|bigButton|style|rounded|iconButton|header|withIcon):.*")
                    && !line.contains("Lio/github/bsamsonov/listenreadkit/ui/Palette;")) late.add(line.trim());
        }
        eq(true, calls > 0);   // the code has been read
        eq(List.of(), late);
        eq(1, palettes);   // the one of the constructor: a second would be of a later theme
    }
}
