package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Date;

/** Uhr anpassen: Schrift, Farbe, Größe, Datum und Lage. Die Vorschau bleibt oben stehen, das Rückdisplay zieht sofort mit. */
public class ClockActivity extends Page {
    private FrameLayout preview;
    private ClockView clock;
    private Scene scene;
    private Bitmap picture;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        scene = Scene.current(this);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setBackgroundColor(BACK);
        all.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("‹  " + t("Uhr und Datum", "Clock and date"));
        title.setTextSize(22);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(20), dp(18), dp(20), dp(12));
        title.setContentDescription(t("Zurück, Uhr und Datum", "Back, clock and date"));
        title.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); }});
        all.addView(title);

        // Im Format des Rückdisplays, hochkant gedreht entsprechend schmaler
        boolean tall = App.rotation(this) % 180 != 0;
        int w = getResources().getDisplayMetrics().widthPixels - dp(40);
        if (tall) w = w / 2;
        preview = new FrameLayout(this);
        preview.setBackground(plate(0xFF000000, 18));
        preview.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        preview.setClipToOutline(true);
        ImageView i = new ImageView(this);
        preview.addView(i, new FrameLayout.LayoutParams(-1, -1));
        Thumbs.into(i, scene);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, tall ? w * 976 / 596 : w * 596 / 976);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        all.addView(preview, p);

        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), 0, dp(20), dp(32));
        sv.addView(root);
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(-1, 0, 1);
        rest.topMargin = dp(10);
        all.addView(sv, rest);
        setContentView(all);
        Thumbs.get(this, scene, new Thumbs.Done() { public void ready(Bitmap x) { picture = x; show(); }});
        fill();
    }

    @Override void changed(String key) {
        fill();
        if (key.equals("aod")) { if (KeeperService.running()) KeeperService.refreshed(); } else RearActivity.restyle();
    }
    private void put(String key, int v) { App.prefs(this).edit().putInt(key, v).apply(); changed(key); }

    /** Vorschau mit den aktuellen Einstellungen. */
    private void show() {
        if (clock != null) preview.removeView(clock);
        clock = null;
        if (!App.clock(this)) return;
        Look look = Look.of(this);
        clock = new ClockView(this, look, look.top(scene.clockTop), App.rotation(this), App.avoidCamera(this), false, true);
        if (look.auto() && picture != null) clock.ink(Backdrop.guess(picture, clock.side(), clock.up()), true);
        preview.addView(clock, new FrameLayout.LayoutParams(-1, -1));
    }

    private void fill() {
        show();
        root.removeAllViews();
        final Look look = Look.of(this);
        int gap = dp(10), w = (getResources().getDisplayMetrics().widthPixels - dp(40) - 2 * gap) / 3;
        String now = DateFormat.getTimeFormat(this).format(new Date());

        head(t("Schrift", "Font"));
        LinearLayout row = null;
        for (int i = 0; i < Look.STYLES.length; i++) {
            final Look.Style s = Look.STYLES[i];
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.topMargin = dp(8);
                root.addView(row, p);
            }
            LinearLayout v = Cards.card(this, new Sample(this, s, clock != null ? clock.ink() : Ink.WHITE, now), s.name(), s == look.style, w, dp(12), dp(13), dp(3));
            v.setOnClickListener(new View.OnClickListener() { public void onClick(View x) {
                App.prefs(ClockActivity.this).edit().putString("look", s.id).apply();
                changed("look");
            }});
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            if (i % 3 > 0) p.leftMargin = gap;
            row.addView(v, p);
        }

        head(t("Farbe", "Color"));
        row(new String[]{t("Passend zum Hintergrund", "Match the background")}, look.auto() ? 0 : -1, new Pick() { public void at(int i) { put("ink", Look.AUTO); }});
        String[] inks = Look.inkNames();
        for (int i = 0; i < Look.INKS.length; i++) {
            final int c = Look.INKS[i];
            if (i % 5 == 0) { row = new LinearLayout(this); row.setPadding(0, dp(10), 0, 0); root.addView(row); }
            FrameLayout cell = new FrameLayout(this);
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(c);
            g.setStroke(dp(3), BACK);
            dot.setBackground(g);
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(look.ink == c ? Color.WHITE : BACK);
            FrameLayout round = new FrameLayout(this);
            round.setBackground(ring);
            FrameLayout.LayoutParams in = new FrameLayout.LayoutParams(-1, -1);
            in.setMargins(dp(2), dp(2), dp(2), dp(2));
            round.addView(dot, in);
            cell.addView(round, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
            cell.setContentDescription(inks[i] + (look.ink == c ? t(", ausgewählt", ", selected") : ""));
            cell.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { put("ink", c); }});
            row.addView(cell, new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        if (look.auto()) text(t("Die Farbe folgt sanft dem Bild hinter der Uhr. Auf hellem Grund wird die Schrift dunkel.",
                "The color gently follows the picture behind the clock. On a bright background the text turns dark."), 14, 0xFFC9CEEB);

        head(t("Größe", "Size"));
        row(Look.sizeNames(), App.prefs(this).getInt("size", 1), new Pick() { public void at(int i) { put("size", i); }});
        head(t("Datum", "Date"));
        row(Look.dateNames(), look.date, new Pick() { public void at(int i) { put("date", i); }});
        if (App.rotation(this) % 180 == 0) { // hochkant bestimmen die Kameras die Seite
            head(t("Position", "Position"));
            row(Look.posNames(), look.pos, new Pick() { public void at(int i) { put("pos", i); }});
        }
        head(t("Anzeigen", "Show"));
        check(t("Uhrzeit und Datum zeigen", "Show time and date"), "clock", true);
        check(t("Uhr auch im gedimmten Zustand zeigen", "Also show the clock while dimmed"), "aod", true);
        if (scene.noClock) text(t("Die gewählte Szene blendet die Uhr aus.", "The selected scene hides the clock."), 14, 0xFFFFD27A);
    }

    private interface Pick { void at(int i); }
    /** Nebeneinander liegende Möglichkeiten, eine davon ist gewählt. */
    private void row(String[] names, int now, final Pick p) {
        LinearLayout l = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTextSize(15);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(i == now ? Color.WHITE : 0xFFC9CEEB);
            t.setBackground(plate(i == now ? BLUE : CALM, 12));
            t.setContentDescription(names[i] + (i == now ? t(", ausgewählt", ", selected") : ""));
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { p.at(k); }});
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(46), 1);
            if (i > 0) q.leftMargin = dp(8);
            l.addView(t, q);
        }
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -2);
        q.topMargin = dp(6);
        root.addView(l, q);
    }

    /** Die Uhrzeit in einer der Schriften. */
    private static final class Sample extends View {
        private final Face face;
        private final String t;
        private final RectF area = new RectF();
        Sample(Context c, Look.Style s, int ink, String t) {
            super(c);
            this.t = t;
            face = new Face(c, s, false);
            face.ink(Ink.dark(ink) ? Ink.WHITE : ink);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), size = h * .56f;
            size *= Math.min(1, w * .8f / face.timeWidth(t, size));
            face.time(c, t, w / 2, h / 2 + size * .36f, size, .5f, area);
        }
    }
}
