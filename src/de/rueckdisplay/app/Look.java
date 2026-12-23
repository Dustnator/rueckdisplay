package de.rueckdisplay.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Aussehen der Uhr, wie in der App gewählt: Schrift, Farbe, Größe, Datum und Lage. */
final class Look {
    static final int PLAIN = 0, GLOW = 1, LINE = 2, GHOST = 3;

    /** Eine Schrift zur Auswahl. Dateien liegen in assets/schriften, null nimmt die Schrift des Handys. */
    static final class Style {
        final String id, name, time, date;
        final float big, small; // Ausgleich: Bei gleicher Schriftgröße fallen Schriften verschieden groß aus
        final int effect;
        Style(String id, String name, String time, String date, float big, float small, int effect) {
            this.id = id; this.name = name; this.time = time; this.date = date; this.big = big; this.small = small; this.effect = effect;
        }
    }
    static final Style[] STYLES = {
        new Style("fein", "Fein", null, null, 1, 1, PLAIN),
        new Style("kraeftig", "Kräftig", "kraeftig", "text", .98f, .96f, PLAIN),
        new Style("weich", "Weich", "weich", "weich", 1.02f, 1, PLAIN),
        new Style("schmal", "Schmal", "schmal", "schmal", 1.1f, 1.12f, PLAIN),
        new Style("elegant", "Elegant", "elegant", "elegant", 1.12f, 1.02f, PLAIN),
        new Style("hand", "Handschrift", "hand", "hand", 1.4f, 1.35f, PLAIN),
        new Style("zukunft", "Zukunft", "zukunft", "zukunft", .88f, .76f, PLAIN),
        new Style("punkte", "Punkte", "punkte", "text", 1.12f, .94f, PLAIN),
        new Style("pixel", "Pixel", "pixel", "pixel", 1.14f, 1.02f, PLAIN),
        new Style("digital", "Digital", "digital", "zukunft", .72f, .74f, GHOST),
        new Style("neon", "Neon", "neon", "neon", 1.04f, 1, GLOW),
        new Style("kontur", "Kontur", "kraeftig", "text", 1, .96f, LINE),
    };

    static final int AUTO = 0; // passend zum Hintergrund
    static final int[] INKS = {Ink.WHITE, 0xFFFFE8C8, 0xFFFFCB52, 0xFFFFA061, 0xFFFF7F78, 0xFFFF9ED6, 0xFFC6A8FF, 0xFF90D4FF, 0xFF7FF0C8, 0xFFC9F26B};
    static final String[] INK_NAMES = {"Weiß", "Creme", "Gold", "Orange", "Koralle", "Rosa", "Flieder", "Eisblau", "Mint", "Limette"};
    static final float[] SIZES = {.8f, 1, 1.22f};
    static final String[] SIZE_NAMES = {"Klein", "Mittel", "Groß"};
    static final String[] DATE_NAMES = {"Normal", "Lang", "Kurz", "Ohne"};
    static final String[] POS_NAMES = {"Je nach Szene", "Oben", "Unten"};
    static final int LONG = 1, SHORT = 2, NONE = 3;

    final Style style;
    final int ink, date, pos;
    final float size;

    Look(Style style, int ink, int size, int date, int pos) {
        this.style = style; this.ink = ink; this.size = SIZES[Math.max(0, Math.min(2, size))]; this.date = date; this.pos = pos;
    }
    static Look of(Context c) {
        SharedPreferences p = App.prefs(c);
        return new Look(style(p.getString("look", "")), p.getInt("ink", Ink.WHITE), p.getInt("size", 1), p.getInt("date", 0), p.getInt("pos", 0));
    }
    static Style style(String id) { for (Style s : STYLES) if (s.id.equals(id)) return s; return STYLES[0]; }

    boolean auto() { return ink == AUTO; }
    /** scene: Wo die Szene ihre Uhr haben möchte, damit sie das Motiv nicht verdeckt. */
    boolean top(boolean scene) { return pos == 0 ? scene : pos == 1; }
    String pattern() { return date == LONG ? "EEEEdMMMM" : date == SHORT ? "ddMM" : "EEEdMMMM"; }
}
