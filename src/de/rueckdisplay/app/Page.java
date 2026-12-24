package de.rueckdisplay.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Bausteine für die Seiten der App auf dem großen Display. Alles landet untereinander in root, bis an den Rand. */
abstract class Page extends Activity {
    static final int SIDE = 20; // Rand links und rechts in dp
    private static int open; // sichtbare Seiten, beim Wechsel kurz zwei
    LinearLayout root;
    private Sheet sheet; // liegt gerade darüber

    static boolean visible() { return open > 0; }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
    }
    @Override protected void onStart() { super.onStart(); open++; }
    @Override protected void onStop() { super.onStop(); open--; }
    @Override protected void onDestroy() { super.onDestroy(); if (sheet != null) sheet.close(); }

    /** Schwarz bis unter die Statusleiste. inset() erfährt, wie hoch sie ist. */
    final void fill(View all) {
        all.setBackgroundColor(Ui.BLACK);
        all.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        all.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
            v.setPadding(0, 0, 0, i.getSystemWindowInsetBottom());
            inset(i.getSystemWindowInsetTop());
            return i;
        }});
        setContentView(all);
    }
    abstract void inset(int top);

    /** Ein Schalter wurde umgelegt, der neue Wert ist schon gespeichert. */
    abstract void changed(String key);

    static String t(String de, String en) { return Lang.of(de, en); }
    final int dp(float v) { return Ui.dp(this, v); }

    /** Untereinander, mit dem üblichen Rand. Maße und Abstände in dp. */
    final <V extends View> V add(V v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(SIDE), dp(top), dp(SIDE), 0);
        root.addView(v, p);
        return v;
    }
    final void head(String s) { add(Ui.label(this, s, 24, Ui.TEXT, Fonts.title(this)), 40); }
    final TextView text(String s) { return add(Ui.label(this, s, 14, Ui.GRAY, Fonts.plain(this)), 8); }

    /** Graue Kachel, in die Zeilen kommen. */
    final LinearLayout tile() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Ui.plate(Ui.TILE, dp(20)));
        return add(l, 14);
    }

    /** Zeile einer Kachel: Name, darunter eine kleine Erklärung oder null, rechts etwas dazu oder null. */
    final void row(LinearLayout tile, String name, String note, View right, View.OnClickListener tap) {
        if (tile.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(Ui.LINE);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(.7f)));
            p.leftMargin = dp(18);
            tile.addView(line, p);
        }
        LinearLayout l = new LinearLayout(this), words = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(56));
        l.setPadding(dp(18), dp(11), dp(16), dp(11));
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.label(this, name, 16, Ui.TEXT, Fonts.plain(this)));
        if (note != null) words.addView(Ui.label(this, note, 13, Ui.GRAY, Fonts.plain(this)));
        l.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.leftMargin = dp(14);
            l.addView(right, p);
        }
        if (tap != null) { l.setOnClickListener(tap); Ui.press(l); }
        tile.addView(l, new LinearLayout.LayoutParams(-1, -2));
    }
    /** Zeile, die etwas auslöst. Ergebnis: das graue Feld rechts, für den aktuellen Wert. */
    final TextView row(LinearLayout tile, String name, String note, final Runnable r) {
        TextView value = Ui.label(this, "›", 16, Ui.GRAY, Fonts.plain(this));
        row(tile, name, note, value, new View.OnClickListener() { public void onClick(View v) { r.run(); }});
        return value;
    }
    /** Zeile mit Schalter. */
    final void check(LinearLayout tile, String name, String note, final String key, boolean def) {
        check(tile, name, note, App.prefs(this).getBoolean(key, def), new Flip() { public void to(boolean on) {
            App.prefs(Page.this).edit().putBoolean(key, on).apply();
            changed(key);
        }});
    }
    interface Flip { void to(boolean on); }
    final Toggle check(LinearLayout tile, String name, String note, boolean on, final Flip f) {
        final Toggle knob = new Toggle(this, on);
        row(tile, name, note, knob, new View.OnClickListener() { public void onClick(View v) {
            knob.set(!knob.on());
            f.to(knob.on());
        }});
        return knob;
    }

    /** Eine Frage stellen. Eine andere, die noch offen ist, geht zu. */
    final Sheet ask(Sheet s) {
        if (sheet != null) sheet.close();
        return sheet = s.open();
    }
    final void say(String title, String text) { ask(new Sheet(this, title, text).button("OK", true, null)); }
}
