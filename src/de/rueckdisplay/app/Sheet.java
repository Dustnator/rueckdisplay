package de.rueckdisplay.app;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Frage oder Auswahl als Karte, die von unten hereinkommt. */
final class Sheet {
    private final Activity a;
    private final Dialog d;
    private final LinearLayout box;
    private final List<TextView> rows = new ArrayList<TextView>();

    Sheet(Activity a, String title, String text) {
        this.a = a;
        d = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 24), Ui.dp(a, 28), Ui.dp(a, 24), Ui.dp(a, 24));
        box.addView(Ui.label(a, title, 23, Ui.TEXT, Fonts.title(a)));
        if (text != null) add(Ui.label(a, text, 15, Ui.GRAY, Fonts.plain(a)), 10);
    }

    Sheet add(View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Ui.dp(a, top);
        box.addView(v, p);
        return this;
    }

    /** Eine Zeile zum Antippen. stay: Die Karte bleibt danach offen. */
    Sheet row(String name, int color, final boolean stay, final Runnable r) {
        TextView t = Ui.label(a, name, 16, color, Fonts.plain(a));
        rows.add(t);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(Ui.dp(a, 54));
        t.setPadding(Ui.dp(a, 18), Ui.dp(a, 10), Ui.dp(a, 18), Ui.dp(a, 10));
        t.setBackground(Ui.plate(Ui.LINE, Ui.dp(a, 16)));
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (!stay) close(); r.run(); }});
        Ui.press(t);
        return add(t, rows.size() > 1 ? 8 : 18);
    }

    /** Die letzte Zeile in dieser Schrift. */
    void face(Typeface f) { rows.get(rows.size() - 1).setTypeface(f); }
    void rename(int row, String name) { rows.get(row).setText(name); }

    Sheet button(String name, boolean bright, final Runnable r) {
        return add(Ui.pill(a, name, bright, new Runnable() { public void run() { close(); if (r != null) r.run(); }}), bright || rows.size() > 0 ? 22 : 10);
    }

    /** Kommt eine Antwort aus dem Hintergrund, kann die Seite schon zu sein (geschlossen, gedreht). Dann gibt es nichts mehr zu fragen. */
    Sheet open() {
        if (a.isFinishing() || a.isDestroyed()) return this;
        ScrollView s = new ScrollView(a);
        s.setBackground(Ui.plate(Ui.TILE, Ui.dp(a, 30)));
        s.addView(box);
        LinearLayout air = new LinearLayout(a);
        int edge = Ui.dp(a, 10);
        air.setPadding(edge, edge, edge, edge);
        air.addView(s, new LinearLayout.LayoutParams(-1, -2));
        d.setContentView(air);
        Window w = d.getWindow();
        w.setGravity(Gravity.BOTTOM);
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setDimAmount(.6f);
        w.setWindowAnimations(android.R.style.Animation_InputMethod);
        d.show();
        w.setLayout(-1, -2); // nach show: Vorher überschreibt das Theme die Breite
        return this;
    }
    void close() { if (d.isShowing()) d.dismiss(); }
}
