package de.rueckdisplay.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Bausteine für die Seiten der App auf dem großen Display. Alles landet untereinander in root. */
abstract class Page extends Activity {
    static final int BACK = 0xFF0E102C, BLUE = 0xFF3B4BC8, CALM = 0xFF2A2F5E, PURPLE = 0xFF7A4BE0;
    private static int open; // sichtbare Seiten, beim Wechsel kurz zwei
    LinearLayout root;

    static boolean visible() { return open > 0; }
    @Override protected void onStart() { super.onStart(); open++; }
    @Override protected void onStop() { super.onStop(); open--; }

    /** Ein Schalter wurde umgelegt, der neue Wert ist schon gespeichert. */
    abstract void changed(String key);

    static String t(String de, String en) { return Lang.of(de, en); }
    final int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    final TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setPadding(0, dp(4), 0, dp(6));
        root.addView(t);
        return t;
    }
    final void head(String s) {
        TextView t = text(s, 18, Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(22), 0, dp(4));
    }
    final Button button(String s, int color, final Runnable r) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setTextColor(Color.WHITE); b.setGravity(Gravity.CENTER);
        b.setBackground(plate(color, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52));
        p.topMargin = dp(8);
        root.addView(b, p);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); }});
        return b;
    }
    final GradientDrawable plate(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    final void check(String s, final String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(s); c.setTextSize(15); c.setTextColor(0xFFE4E7FA); c.setMinHeight(dp(48));
        c.setChecked(App.prefs(this).getBoolean(key, def));
        c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { public void onCheckedChanged(CompoundButton v, boolean on) {
            App.prefs(Page.this).edit().putBoolean(key, on).apply();
            changed(key);
        }});
        root.addView(c);
    }
}
