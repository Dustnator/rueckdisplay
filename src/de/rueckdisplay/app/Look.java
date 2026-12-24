package de.rueckdisplay.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Aussehen der Uhr: ob sie zu sehen ist, Schrift, Farbe, Größe, Datum und Lage. Gewählt wird es für alle Hauptscreens
 * gemeinsam (einzelne Einstellungen) oder für einen allein (Eintrag in "looks", "on" sagt, ob er gilt).
 */
final class Look {
    static final int PLAIN = 0, GLOW = 1, LINE = 2, GHOST = 3;

    /** Eine Schrift zur Auswahl. Dateien liegen in assets/schriften oder, mit ganzem Pfad, bei den eigenen. null: Schrift des Handys. */
    static final class Style {
        final String id, time, date;
        private final String de, en;
        final float big, small; // Ausgleich: Bei gleicher Schriftgröße fallen Schriften verschieden groß aus
        final int effect;
        Style(String id, String de, String en, String time, String date, float big, float small, int effect) {
            this.id = id; this.de = de; this.en = en; this.time = time; this.date = date; this.big = big; this.small = small; this.effect = effect;
        }
        String name() { return Lang.of(de, en); }
        boolean own() { return id.startsWith(OwnFonts.ID); }
    }
    static final Style[] STYLES = {
        new Style("fein", "Fein", "Light", null, null, 1, 1, PLAIN),
        new Style("kraeftig", "Kräftig", "Bold", "kraeftig", "text", .98f, .96f, PLAIN),
        new Style("weich", "Weich", "Soft", "weich", "weich", 1.02f, 1, PLAIN),
        new Style("schmal", "Schmal", "Narrow", "schmal", "schmal", 1.1f, 1.12f, PLAIN),
        new Style("elegant", "Elegant", "Elegant", "elegant", "elegant", 1.12f, 1.02f, PLAIN),
        new Style("hand", "Handschrift", "Handwriting", "hand", "hand", 1.4f, 1.35f, PLAIN),
        new Style("zukunft", "Zukunft", "Future", "zukunft", "zukunft", .88f, .76f, PLAIN),
        new Style("punkte", "Punkte", "Dots", "punkte", "text", 1.12f, .94f, PLAIN),
        new Style("pixel", "Pixel", "Pixel", "pixel", "pixel", 1.14f, 1.02f, PLAIN),
        new Style("digital", "Digital", "Digital", "digital", "zukunft", .72f, .74f, GHOST),
        new Style("neon", "Neon", "Neon", "neon", "neon", 1.04f, 1, GLOW),
        new Style("kontur", "Kontur", "Outline", "kraeftig", "text", 1, .96f, LINE),
    };

    static final int AUTO = 0; // passend zum Hintergrund
    static final int[] INKS = {Ink.WHITE, 0xFFFFE8C8, 0xFFFFCB52, 0xFFFFA061, 0xFFFF7F78, 0xFFFF9ED6, 0xFFC6A8FF, 0xFF90D4FF, 0xFF7FF0C8, 0xFFC9F26B};
    static String[] inkNames() { return Lang.list("Weiß|Creme|Gold|Orange|Koralle|Rosa|Flieder|Eisblau|Mint|Limette", "White|Cream|Gold|Orange|Coral|Pink|Lilac|Ice blue|Mint|Lime"); }
    static final float[] SIZES = {.8f, 1, 1.22f};
    static String[] sizeNames() { return Lang.list("Klein|Mittel|Groß", "Small|Medium|Large"); }
    static String[] dateNames() { return Lang.list("Normal|Lang|Kurz|Ohne", "Normal|Long|Short|None"); }
    static String[] posNames() { return Lang.list("Je nach Szene|Oben|Unten", "Per scene|Top|Bottom"); }
    static final int LONG = 1, SHORT = 2, NONE = 3;

    final boolean show;
    final Style style;
    final int ink, size, date, pos;

    Look(boolean show, Style style, int ink, int size, int date, int pos) {
        this.show = show; this.style = style; this.ink = ink; this.size = Math.max(0, Math.min(2, size)); this.date = date; this.pos = pos;
    }

    static Look of(Context c, Scene s) {
        SharedPreferences p = App.prefs(c);
        JSONObject own = all(p).optJSONObject(s.id), o = own != null && own.optBoolean("on") ? own : new JSONObject();
        return new Look(o.optBoolean("clock", p.getBoolean("clock", true)), style(c, o.optString("look", p.getString("look", ""))), o.optInt("ink", p.getInt("ink", Ink.WHITE)),
                o.optInt("size", p.getInt("size", 1)), o.optInt("date", p.getInt("date", 0)), o.optInt("pos", p.getInt("pos", 0)));
    }
    private static JSONObject all(SharedPreferences p) {
        try { return new JSONObject(p.getString("looks", "{}")); } catch (JSONException e) { return new JSONObject(); }
    }
    static Style style(Context c, String id) {
        for (Style s : STYLES) if (s.id.equals(id)) return s;
        if (id.startsWith(OwnFonts.ID)) for (Style s : OwnFonts.list(c)) if (s.id.equals(id)) return s;
        return STYLES[0];
    }

    /** Sieht dieser Hauptscreen anders aus als die übrigen? */
    static boolean single(Context c, Scene s) {
        JSONObject o = all(App.prefs(c)).optJSONObject(s.id);
        return o != null && o.optBoolean("on");
    }
    /** Eigenes Aussehen ein oder aus. Beim ersten Mal beginnt es mit dem gemeinsamen, danach ist es wieder so, wie es zuletzt war. */
    static void single(Context c, Scene s, boolean on) {
        SharedPreferences p = App.prefs(c);
        JSONObject all = all(p), o = all.optJSONObject(s.id);
        try {
            if (o == null) {
                Look l = of(c, s);
                all.put(s.id, o = new JSONObject().put("clock", l.show).put("look", l.style.id).put("ink", l.ink).put("size", l.size).put("date", l.date).put("pos", l.pos));
            }
            o.put("on", on);
        } catch (JSONException e) { return; }
        p.edit().putString("looks", all.toString()).apply();
    }

    /** Ändert das Aussehen dort, wo es für diesen Hauptscreen gerade herkommt. */
    static void put(Context c, Scene s, String key, Object v) {
        SharedPreferences p = App.prefs(c);
        JSONObject all = all(p), o = all.optJSONObject(s.id);
        SharedPreferences.Editor e = p.edit();
        if (o != null && o.optBoolean("on")) {
            try { o.put(key, v); } catch (JSONException x) { return; }
            e.putString("looks", all.toString());
        } else if (v instanceof Integer) e.putInt(key, (Integer) v);
        else if (v instanceof Boolean) e.putBoolean(key, (Boolean) v);
        else e.putString(key, (String) v);
        e.apply();
    }
    /** Hauptscreens mit diesem Anfang der Kennung sind weg, ihr Aussehen auch. */
    static void forget(Context c, String id) {
        JSONObject all = all(App.prefs(c));
        for (String s : ids(all)) if (s.startsWith(id)) all.remove(s);
        App.prefs(c).edit().putString("looks", all.toString()).apply();
    }
    private static List<String> ids(JSONObject o) {
        List<String> l = new ArrayList<String>();
        for (Iterator<String> i = o.keys(); i.hasNext();) l.add(i.next());
        return l;
    }

    boolean auto() { return ink == AUTO; }
    float scale() { return SIZES[size]; }
    /** scene: Wo die Szene ihre Uhr haben möchte, damit sie das Motiv nicht verdeckt. */
    boolean top(boolean scene) { return pos == 0 ? scene : pos == 1; }
    String pattern() { return date == LONG ? "EEEEdMMMM" : date == SHORT ? "ddMM" : "EEEdMMMM"; }
}
