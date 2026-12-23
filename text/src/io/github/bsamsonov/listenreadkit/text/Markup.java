package io.github.bsamsonov.listenreadkit.text;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Markup {
    abstract static class Sink {
        // Return true to discard a raw payload up to its closing tag.
        boolean start(String name, String parent, Map<String, String> attrs) { return false; }
        void end(String name) {}
        void text(String value) {}
        boolean done() { return false; }
    }

    private static final Set<String> VOID_HTML = Set.of("area", "base", "br", "col", "embed",
            "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr");
    private static final Set<String> HEADINGS = Set.of("h1", "h2", "h3", "h4", "h5", "h6");
    private static final Set<String> BLOCK_HTML = Set.of("address", "article", "aside", "blockquote",
            "div", "dl", "dt", "dd", "fieldset", "figure", "figcaption", "footer", "form", "header",
            "hr", "li", "main", "nav", "ol", "p", "pre", "section", "table", "ul", "tr", "td", "th");
    private static final Set<String> BLOCK_FB2 = Set.of("p", "section", "title", "subtitle",
            "epigraph", "cite", "poem", "stanza", "v", "text-author", "empty-line", "table", "td", "th");

    private final Reader input;
    private final Sink sink;
    private final boolean html;
    private char[] buffer = new char[16384];
    private final ArrayDeque<String> stack = new ArrayDeque<>();
    private final StringBuilder text = new StringBuilder();
    private int next, end, svgDepth;
    private boolean eof;

    private Markup(Reader input, boolean html, Sink sink) {
        this.input = input;
        this.html = html;
        this.sink = sink;
    }

    static void parse(Reader input, boolean html, Sink sink) throws IOException {
        new Markup(input, html, sink).parse();
    }

    private void parse() throws IOException {
        int c;
        while (!sink.done() && (c = read()) >= 0) {
            if (c != '<') {
                if (svgDepth == 0) text.append((char) c);
                continue;
            }
            int first = peek();
            if (!tagStart(first)) {
                if (svgDepth == 0) text.append('<');
                continue;
            }
            emitText(false);
            if (sink.done()) return;
            switch (first) {
                case '!' -> {
                    read();
                    declaration();
                }
                case '?' -> {
                    read();
                    until('?', 1, '>', null);
                }
                case '/' -> {
                    read();
                    String name = local(readName());
                    skipTagEnd();
                    if (svgDepth == 0) close(name);
                    else if (name.equals("svg") && --svgDepth == 0) sink.end(name);
                }
                default -> start();
            }
        }
        if (sink.done()) return;
        emitText(false);
        if (svgDepth > 0) sink.end("svg");
        while (!stack.isEmpty() && !sink.done()) sink.end(stack.pop());
    }

    private void start() throws IOException {
        String name = local(readName());
        Map<String, String> attrs = Map.of();
        boolean selfClosing = false;
        while (true) {
            skipSpace();
            int c = peek();
            if (c == '>' || c < 0 || c == '<') {
                if (c == '>') read();
                break;
            }
            if (c == '/') {
                read();
                selfClosing = peek() == '>';
                continue;
            }
            String key = readName().toLowerCase(Locale.ROOT);
            if (key.isEmpty()) {
                read();
                continue;
            }
            skipSpace();
            String value = "";
            if (peek() == '=') {
                read();
                skipSpace();
                int quote = peek();
                boolean quoted = quote == '\'' || quote == '"';
                value = readValue(quoted ? quote : 0);
                if (!quoted && value.endsWith("/") && peek() == '>') {
                    selfClosing = true;
                    value = value.substring(0, value.length() - 1);
                }
            }
            if (attrs.isEmpty()) attrs = new HashMap<>();
            value = entities(value);
            attrs.put(key, value);
            attrs.putIfAbsent(local(key), value);
        }
        if (html) {
            // Track nested SVG separately so its tags cannot close anything on the HTML stack.
            if (svgDepth > 0 || name.equals("svg")) {
                if (name.equals("svg")) {
                    if (svgDepth == 0) sink.start(name, stack.peek(), attrs);
                    if (!selfClosing) svgDepth++;
                    else if (svgDepth == 0) sink.end(name);
                } else if (!selfClosing && (name.equals("script") || name.equals("style"))) {
                    skipRaw(name);
                }
                return;
            }
            if (name.equals("body") || BLOCK_HTML.contains(name) || HEADINGS.contains(name)) {
                close("title");
                close("head");
                closeBefore(Set.of("p"), Set.of());
                if (HEADINGS.contains(name)) closeBefore(HEADINGS, Set.of());
            }
            switch (name) {
                case "li" -> closeBefore(Set.of("li"), Set.of("ul", "ol", "menu"));
                case "dt", "dd" -> closeBefore(Set.of("dt", "dd"), Set.of("dl"));
                case "td", "th" -> closeBefore(Set.of("td", "th"), Set.of("tr", "table"));
                case "tr" -> closeBefore(Set.of("tr"), Set.of("table"));
                case "a" -> closeBefore(Set.of("a"), Set.of());
                default -> {}
            }
        } else if (BLOCK_FB2.contains(name) && !stack.isEmpty() && stack.peek().equals("p")) {
            close("p");
        }
        boolean discard = sink.start(name, stack.peek(), attrs);
        boolean closed = selfClosing || (html ? VOID_HTML.contains(name)
                : name.equals("image") || name.equals("empty-line"));
        if (discard) {
            if (!closed) skipRaw(name);
        } else if (closed) {
            sink.end(name);
        } else {
            stack.push(name);
        }
    }

    private void close(String name) {
        if (!stack.contains(name)) return;
        String open;
        do {
            open = stack.pop();
            sink.end(open);
        } while (!open.equals(name));
    }

    private void closeBefore(Set<String> names, Set<String> boundaries) {
        for (String open : stack) {
            if (names.contains(open)) {
                close(open);
                return;
            }
            if (boundaries.contains(open) || HEADINGS.contains(open)) return;
        }
    }

    private void declaration() throws IOException {
        if (peek() == '-') {
            read();
            if (peek() == '-') {
                read();
                until('-', 2, '>', null);
                return;
            }
        } else if (peek() == '[') {
            read();
            if (consume("CDATA[")) {
                until(']', 2, '>', svgDepth == 0 ? text : null);
                emitText(true);
                return;
            }
        }
        int brackets = 0, quote = 0, c;
        while ((c = read()) >= 0) {
            if (quote != 0) {
                if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '[') {
                brackets++;
            } else if (c == ']' && brackets > 0) {
                brackets--;
            } else if (c == '>' && brackets == 0) {
                return;
            }
        }
    }

    private boolean consume(String expected) throws IOException {
        for (int i = 0; i < expected.length(); i++) {
            if (peek() != expected.charAt(i)) return false;
            read();
        }
        return true;
    }

    private void until(char prefix, int count, char last, StringBuilder output) throws IOException {
        int matched = 0, c;
        while ((c = read()) >= 0) {
            if (c == prefix) {
                if (matched < count) matched++;
                else if (output != null) output.append(prefix);
            } else {
                if (c == last && matched == count) return;
                if (output != null) {
                    for (int i = 0; i < matched; i++) output.append(prefix);
                    output.append((char) c);
                }
                matched = 0;
            }
        }
        if (output != null) {
            for (int i = 0; i < matched; i++) output.append(prefix);
        }
    }

    private void skipRaw(String name) throws IOException {
        int c;
        while ((c = read()) >= 0) {
            if (c != '<') continue;
            if (peek() == '/') {
                read();
                if (local(readName()).equals(name)) {
                    skipTagEnd();
                    return;
                }
            } else if (peek() == '!') {
                read();
                if (consume("[CDATA[")) until(']', 2, '>', null);
            }
        }
    }

    private void skipTagEnd() throws IOException {
        int c;
        while ((c = peek()) >= 0 && c != '<') {
            read();
            if (c == '>') return;
        }
    }

    private String readName() throws IOException {
        StringBuilder name = new StringBuilder();
        int c;
        while (namePart(c = peek())) name.append((char) read());
        return name.toString();
    }

    private String readValue(int quote) throws IOException {
        StringBuilder value = new StringBuilder();
        int c;
        if (quote == 0) {
            while ((c = peek()) >= 0 && c != '>' && c != '<' && !isSpace((char) c)) {
                value.append((char) read());
            }
        } else {
            read();
            while ((c = peek()) >= 0 && c != quote && c != '>') value.append((char) read());
            if (c == '>' && hasClosingQuote(quote)) {
                while (peek() != quote) value.append((char) read());
            }
            if (peek() == quote) read();
        }
        return value.toString();
    }

    private boolean hasClosingQuote(int quote) throws IOException {
        // Look beyond the first '>' without consuming any of the recovered text.
        for (int ahead = 1; ; ahead++) {
            int c = peek(ahead);
            if (c == quote) return true;
            if (c < 0 || c == '\r' || c == '\n' || (c == '<' && tagStart(peek(ahead + 1)))) return false;
        }
    }

    private void emitText(boolean cdata) {
        if (text.length() == 0) return;
        sink.text(cdata ? text.toString() : entities(text.toString()));
        text.setLength(0);
    }

    private void skipSpace() throws IOException {
        int c;
        while ((c = peek()) >= 0 && isSpace((char) c)) read();
    }

    private int read() throws IOException {
        int c = peek();
        if (c >= 0) next++;
        return c;
    }

    private int peek() throws IOException {
        return peek(0);
    }

    private int peek(int ahead) throws IOException {
        while (end - next <= ahead && !eof) {
            if (next > 0) {
                System.arraycopy(buffer, next, buffer, 0, end - next);
                end -= next;
                next = 0;
            }
            if (end == buffer.length) buffer = Arrays.copyOf(buffer, buffer.length * 2);
            int count = input.read(buffer, end, buffer.length - end);
            if (count < 0) eof = true;
            else end += count;
        }
        return end - next <= ahead ? -1 : buffer[next + ahead];
    }

    private static boolean tagStart(int c) {
        return nameStart(c) || c == '!' || c == '?' || c == '/';
    }

    private static boolean nameStart(int c) {
        return c == '_' || c == ':' || Character.isLetter(c);
    }

    private static boolean namePart(int c) {
        return nameStart(c) || c == '-' || c == '.' || (c >= '0' && c <= '9');
    }

    private static String local(String name) {
        return name.substring(name.lastIndexOf(':') + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean isSpace(char c) {
        return c == '\u0085' || Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    /** The names of the characters 160 to 255 in their order. */
    private static final String LATIN = ""
            + "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 "
            + "sup3 acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc "
            + "Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve "
            + "Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute "
            + "acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde "
            + "ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml ";
    /** The other names of HTML 4, each with its hexadecimal code; and "apos" of XML. */
    private static final String NAMED = ""
            + "quot 22 amp 26 lt 3c gt 3e OElig 152 oelig 153 Scaron 160 scaron 161 Yuml 178 fnof 192 circ 2c6 "
            + "tilde 2dc Alpha 391 Beta 392 Gamma 393 Delta 394 Epsilon 395 Zeta 396 Eta 397 Theta 398 Iota 399 "
            + "Kappa 39a Lambda 39b Mu 39c Nu 39d Xi 39e Omicron 39f Pi 3a0 Rho 3a1 Sigma 3a3 Tau 3a4 Upsilon 3a5 "
            + "Phi 3a6 Chi 3a7 Psi 3a8 Omega 3a9 alpha 3b1 beta 3b2 gamma 3b3 delta 3b4 epsilon 3b5 zeta 3b6 "
            + "eta 3b7 theta 3b8 iota 3b9 kappa 3ba lambda 3bb mu 3bc nu 3bd xi 3be omicron 3bf pi 3c0 rho 3c1 "
            + "sigmaf 3c2 sigma 3c3 tau 3c4 upsilon 3c5 phi 3c6 chi 3c7 psi 3c8 omega 3c9 thetasym 3d1 upsih 3d2 "
            + "piv 3d6 ensp 2002 emsp 2003 thinsp 2009 zwnj 200c zwj 200d lrm 200e rlm 200f ndash 2013 mdash 2014 "
            + "lsquo 2018 rsquo 2019 sbquo 201a ldquo 201c rdquo 201d bdquo 201e dagger 2020 Dagger 2021 bull 2022 "
            + "hellip 2026 permil 2030 prime 2032 Prime 2033 lsaquo 2039 rsaquo 203a oline 203e frasl 2044 "
            + "euro 20ac image 2111 weierp 2118 real 211c trade 2122 alefsym 2135 larr 2190 uarr 2191 rarr 2192 "
            + "darr 2193 harr 2194 crarr 21b5 lArr 21d0 uArr 21d1 rArr 21d2 dArr 21d3 hArr 21d4 forall 2200 "
            + "part 2202 exist 2203 empty 2205 nabla 2207 isin 2208 notin 2209 ni 220b prod 220f sum 2211 "
            + "minus 2212 lowast 2217 radic 221a prop 221d infin 221e ang 2220 and 2227 or 2228 cap 2229 cup 222a "
            + "int 222b there4 2234 sim 223c cong 2245 asymp 2248 ne 2260 equiv 2261 le 2264 ge 2265 sub 2282 "
            + "sup 2283 nsub 2284 sube 2286 supe 2287 oplus 2295 otimes 2297 perp 22a5 sdot 22c5 lceil 2308 "
            + "rceil 2309 lfloor 230a rfloor 230b lang 2329 rang 232a loz 25ca spades 2660 clubs 2663 hearts 2665 "
            + "diams 2666 apos 27 ";
    private static final Map<String, String> ENTITIES = names();

    private static Map<String, String> names() {
        Map<String, String> names = new HashMap<>();
        int code = 160;
        for (String name : LATIN.trim().split(" ")) names.put(name, String.valueOf((char) code++));
        String[] named = NAMED.trim().split(" ");
        for (int i = 0; i < named.length; i += 2) names.put(named[i], String.valueOf((char) Integer.parseInt(named[i + 1], 16)));
        return names;
    }

    static String entities(String value) {
        int amp = value.indexOf('&');
        if (amp < 0) return value;
        StringBuilder decoded = new StringBuilder(value.length());
        int start = 0;
        while (amp >= 0) {
            decoded.append(value, start, amp);
            int end = amp + 1;
            while (end < value.length() && end - amp <= 32 && value.charAt(end) != ';'
                    && value.charAt(end) != '&' && !isSpace(value.charAt(end))) end++;
            if (end < value.length() && value.charAt(end) == ';') {
                String entity = value.substring(amp + 1, end);
                String replacement = entity.startsWith("#") ? number(entity) : ENTITIES.get(entity);
                if (replacement != null) {
                    decoded.append(replacement);
                    start = end + 1;
                    amp = value.indexOf('&', start);
                    continue;
                }
            }
            decoded.append('&');
            start = amp + 1;
            amp = value.indexOf('&', start);
        }
        return decoded.append(value, start, value.length()).toString();
    }

    private static String number(String entity) {
        boolean hex = entity.startsWith("#x") || entity.startsWith("#X");
        try {
            int cp = Integer.parseInt(entity.substring(hex ? 2 : 1), hex ? 16 : 10);
            if (cp > 0 && Character.isValidCodePoint(cp) && !(cp >= 0xd800 && cp <= 0xdfff)) {
                return new String(Character.toChars(cp));
            }
        } catch (NumberFormatException ignored) {
            // Keep malformed references verbatim.
        }
        return null;
    }

    static final class Text {
        private static final int[] NO_STYLES = {};
        private final StringBuilder text = new StringBuilder();
        private int[] styles = NO_STYLES;
        private int styleCount, runStyle, runStart;
        private int spaceStyle;
        private boolean space;

        void append(String value, int style) {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '\u00ad') continue;
                if (isSpace(c)) {
                    if (!space && !isEmpty()) {
                        space = true;
                        spaceStyle = style;
                    }
                } else {
                    if (space) {
                        append(' ', spaceStyle);
                        space = false;
                    }
                    append(c, style);
                }
            }
        }

        private void append(char c, int style) {
            if (runStyle != style) {
                endRun();
                runStyle = style;
                runStart = text.length();
            }
            text.append(c);
        }

        private void endRun() {
            if (runStyle == 0) return;
            if (styleCount == styles.length) styles = Arrays.copyOf(styles, styleCount * 2 + 6);
            styles[styleCount++] = runStart;
            styles[styleCount++] = text.length();
            styles[styleCount++] = runStyle;
        }

        boolean isEmpty() { return text.length() == 0; }

        String value() { return text.toString(); }

        Block block(int kind, int level) {
            endRun();
            Block block = new Block(kind, level, value(),
                    styleCount == 0 ? NO_STYLES : Arrays.copyOf(styles, styleCount));
            clear();
            return block;
        }

        void clear() {
            text.setLength(0);
            styleCount = 0;
            runStyle = 0;
            space = false;
        }
    }
}
