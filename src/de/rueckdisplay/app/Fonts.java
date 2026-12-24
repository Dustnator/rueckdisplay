package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;

/** Alle Schriften: die der App, die mitgelieferten der Uhr und selbst hinzugefügte. Jede wird nur einmal geladen. */
final class Fonts {
    private static final Map<String, Typeface> DONE = new HashMap<String, Typeface>();

    // Die App selbst: Inter
    static Typeface title(Context c) { return get(c, "app-titel", "sans-serif-medium"); }
    static Typeface bold(Context c) { return get(c, "app-fest", "sans-serif-medium"); }
    static Typeface plain(Context c) { return get(c, "app-text", "sans-serif"); }

    /** name: Datei in assets/schriften, ein ganzer Pfad für eigene Schriften oder null für die Schrift des Handys (own). */
    static synchronized Typeface get(Context c, String name, String own) {
        if (name == null) return Typeface.create(own, Typeface.NORMAL);
        Typeface t = DONE.get(name);
        if (t != null) return t;
        try { t = name.startsWith("/") ? Typeface.createFromFile(name) : Typeface.createFromAsset(c.getAssets(), "schriften/" + name + ".ttf"); }
        catch (RuntimeException e) { App.log("Schrift " + name + ": " + e); }
        if (t == null) t = Typeface.create(own, Typeface.NORMAL);
        DONE.put(name, t);
        return t;
    }

    /**
     * Ausgleich für eigene Schriften: Bei gleicher Schriftgröße fallen sie sehr verschieden groß aus. Gemessen wird,
     * wie viel Fläche Uhrzeit und Datum einnehmen, die Zielwerte stammen von den mitgelieferten Schriften.
     * Ergebnis: Faktor für die Uhrzeit, Faktor für das Datum.
     */
    static float[] balance(Typeface t) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(t);
        p.setTextSize(200);
        Rect r = new Rect();
        p.getTextBounds("0123456789", 0, 10, r);
        float high = Math.max(20, r.bottom - r.top) / 200f, wide = Math.max(60, p.measureText("20:26")) / 200f;
        p.getTextBounds("x", 0, 1, r);
        float x = Math.max(20, r.bottom - r.top) / 200f, date = Math.max(200, p.measureText("Mi., 23. Dezember")) / 200f;
        return new float[]{(float) Math.min(Math.sqrt(2 / (high * wide)), .86f / high), (float) Math.min(Math.sqrt(3.95f / (date * x)), 1.6)};
    }

    private Fonts() {}
}
