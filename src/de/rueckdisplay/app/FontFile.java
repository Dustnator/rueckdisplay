package de.rueckdisplay.app;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;

/** Liest aus einer Schriftdatei (TTF, OTF, TTC), wie sie heißt und ob Ziffern und Buchstaben darin sind. Ohne Android, damit testbar. */
final class FontFile {
    final String name;             // "" wenn keiner drinsteht
    final boolean digits, letters;

    private final ByteBuffer b;
    private final int base;        // Anfang der Schrift, in einer Sammlung (TTC) die erste

    /** null: Das ist keine Schrift, mit der Android etwas anfangen kann. */
    static FontFile read(ByteBuffer b) {
        try { return new FontFile(b); }
        catch (RuntimeException e) { return null; } // abgeschnitten oder etwas ganz anderes
    }

    private FontFile(ByteBuffer b) {
        this.b = b;
        base = b.getInt(0) == 0x74746366 ? b.getInt(12) : 0; // "ttcf"
        int kind = b.getInt(base);
        if (kind != 0x00010000 && kind != 0x4F54544F && kind != 0x74727565) throw new IllegalArgumentException(); // TrueType, "OTTO", "true"
        int map = glyphs(table("cmap"));
        digits = all(map, "0123456789:");
        letters = all(map, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz.,");
        name = name(table("name"));
    }

    private int u16(int at) { return b.getShort(at) & 0xFFFF; }

    private int table(String tag) {
        int want = tag.charAt(0) << 24 | tag.charAt(1) << 16 | tag.charAt(2) << 8 | tag.charAt(3);
        for (int i = 0, n = u16(base + 4); i < n; i++) if (b.getInt(base + 12 + 16 * i) == want) return b.getInt(base + 20 + 16 * i);
        throw new IllegalArgumentException(tag);
    }

    /** Die beste Zuordnung von Unicode zu Zeichen. */
    private int glyphs(int cmap) {
        int best = -1, rank = 0;
        for (int i = 0, n = u16(cmap + 2); i < n; i++) {
            int at = cmap + 4 + 8 * i, maker = u16(at), kind = u16(at + 2), to = cmap + b.getInt(at + 4), format = u16(to);
            if (format != 4 && format != 12) continue;
            int r = maker == 3 && kind == 10 ? 4 : maker == 3 && kind == 1 ? 3 : maker == 0 ? 2 : 0;
            if (r > rank) { rank = r; best = to; }
        }
        if (best < 0) throw new IllegalArgumentException("cmap");
        return best;
    }

    private boolean all(int map, String s) {
        for (int i = 0; i < s.length(); i++) if (!has(map, s.charAt(i))) return false;
        return true;
    }
    private boolean has(int map, int c) {
        if (u16(map) == 12) {
            for (int i = 0, n = b.getInt(map + 12); i < n; i++) {
                int at = map + 16 + 12 * i;
                if (c >= b.getInt(at) && c <= b.getInt(at + 4)) return b.getInt(at + 8) + c - b.getInt(at) != 0;
            }
            return false;
        }
        int two = u16(map + 6), ends = map + 14; // zweimal die Zahl der Abschnitte
        for (int i = 0; i < two; i += 2) {
            if (c > u16(ends + i)) continue;
            int first = u16(ends + two + 2 + i), delta = u16(ends + 2 * two + 2 + i), at = ends + 3 * two + 2 + i, off = u16(at);
            if (c < first) return false;
            int g = off == 0 ? c : u16(at + off + 2 * (c - first));
            return g != 0 && (g + delta & 0xFFFF) != 0;
        }
        return false;
    }

    /** Voller Name, zum Beispiel "Lobster Two Bold", sonst die Familie. */
    private String name(int table) {
        String best = "";
        int rank = 0, text = table + u16(table + 4);
        for (int i = 0, n = u16(table + 2); i < n; i++) {
            int at = table + 6 + 12 * i, maker = u16(at), what = u16(at + 6), size = u16(at + 8), from = text + u16(at + 10);
            int r = (what == 4 ? 4 : what == 1 ? 1 : 0) + (maker == 3 && what != 0 && u16(at + 4) == 0x409 ? 2 : 0);
            if (what != 4 && what != 1 || maker != 3 && maker != 1 || r <= rank) continue;
            byte[] raw = new byte[size];
            for (int k = 0; k < size; k++) raw[k] = b.get(from + k);
            String s = new String(raw, Charset.forName(maker == 3 ? "UTF-16BE" : "ISO-8859-1")).replaceAll("\\p{Cntrl}", " ").trim();
            if (!s.isEmpty()) { best = s; rank = r; }
        }
        return best.replaceAll(" Regular$", "");
    }
}
