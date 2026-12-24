package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

/** Farben und Grundbausteine der Oberfläche: Schwarz, ruhige Schrift, dunkle Kacheln. Farbe kommt nur aus den Animationen. */
final class Ui {
    static final int BLACK = 0xFF000000, TEXT = 0xFFF5F5F7, GRAY = 0xFF98989F, TILE = 0xFF1A1A1D, RAISED = 0xFF3A3A3F, LINE = 0xFF2C2C30;
    static final int GREEN = 0xFF30D158, RED = 0xFFFF6961;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView label(Context c, CharSequence s, float sp, int color, Typeface f) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setLineSpacing(0, 1.1f);
        if (sp >= 20) t.setLetterSpacing(-.02f); // große Schrift etwas enger
        return t;
    }

    /** Knopf in Kapselform. bright: das, was man hier meistens will. */
    static TextView pill(Context c, String s, boolean bright, final Runnable r) {
        TextView t = label(c, s, 16, TEXT, Fonts.bold(c));
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 50));
        t.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        tone(t, bright);
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); }});
        press(t);
        return t;
    }

    static void tone(TextView pill, boolean bright) {
        pill.setTextColor(bright ? BLACK : TEXT);
        pill.setBackground(plate(bright ? TEXT : LINE, dp(pill.getContext(), 25)));
    }

    static GradientDrawable plate(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    /** Schneidet eine Ansicht samt Inhalt rund aus. */
    static void round(View v, final int radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), radius); }
        });
        v.setClipToOutline(true);
    }

    /** Was beim Vorlesen gesagt wird, bei einer Auswahl auch, ob sie gerade gilt. */
    static void say(View v, String name, boolean on) { v.setContentDescription(on ? name + Lang.of(", ausgewählt", ", selected") : name); }

    /** Gibt beim Drücken ein wenig nach. */
    static void press(View v) {
        v.setOnTouchListener(new View.OnTouchListener() { public boolean onTouch(View x, MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) x.animate().scaleX(.97f).scaleY(.97f).alpha(.8f).setDuration(90);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1).scaleY(1).alpha(1).setDuration(160);
            return false;
        }});
    }

    private Ui() {}
}
