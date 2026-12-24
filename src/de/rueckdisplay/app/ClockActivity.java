package de.rueckdisplay.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Uhr anpassen, für alle Hauptscreens oder nur für einen. Die Vorschau bleibt oben stehen, das Rückdisplay zieht sofort mit. */
public class ClockActivity extends Page {
    private static final int FONT = 9;
    private interface Set { void now(Look l); }
    private final List<Set> marks = new ArrayList<Set>(); // was sich mit dem Aussehen ändert
    private final Map<String, Card> styles = new LinkedHashMap<String, Card>();
    private final List<Sample> samples = new ArrayList<Sample>();
    private final List<Dot> dots = new ArrayList<Dot>();
    private Scene scene;
    private Phone phone;
    private LinearLayout all, fonts, colors;
    private TextView busy, removal;
    private Mixer mixer; // erst beim Öffnen da
    private Bitmap picture;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        scene = Scene.find(this, getIntent().getStringExtra("scene"));
        all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        phone = new Phone(this, true);
        phone.show(scene, false);
        all.addView(phone, new LinearLayout.LayoutParams(-1, -2));
        TextView back = Ui.label(this, "‹  " + t("Uhr und Datum", "Clock and date"), 24, Ui.TEXT, Fonts.title(this));
        back.setContentDescription(t("Zurück, Uhr und Datum", "Back, clock and date"));
        back.setPadding(dp(SIDE), dp(4), dp(SIDE), dp(10));
        back.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); }});
        all.addView(back);
        build();
        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(true); // läuft unter dem Titel weich aus
        sv.setFadingEdgeLength(dp(24));
        sv.addView(root);
        all.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        fill(all);
        Thumbs.get(this, scene, new Thumbs.Done() { public void ready(Bitmap x) { picture = x; }});
        mark();
    }
    @Override void inset(int top) { phone.space(top); }
    @Override protected void onDestroy() { super.onDestroy(); phone.close(); OwnFonts.clear(this); }

    private void build() {
        final String[] whose = {t("Für alle", "For all"), t("Nur „", "Only “") + scene.title() + t("“", "”")};
        final Choice c = add(new Choice(this, whose, whose, new Choice.Pick() { public void at(int i) {
            Look.single(ClockActivity.this, scene, i == 1);
            changed("look");
        }}), 0);
        final TextView note = text("");
        marks.add(new Set() { public void now(Look l) {
            boolean one = Look.single(ClockActivity.this, scene);
            c.set(one ? 1 : 0);
            note.setText(one ? t("Alles hier gilt nur für diesen Hauptscreen.", "Everything here applies to this scene only.")
                    : t("Alles hier gilt für jeden Hauptscreen, der kein eigenes Aussehen hat.", "Everything here applies to every scene without its own look."));
        }});
        if (scene.noClock) text(t("Diese Szene blendet die Uhr aus.", "This scene hides the clock."));

        head(t("Schrift", "Font"));
        busy = text("");
        busy.setVisibility(View.GONE);
        fonts = add(new LinearLayout(this), 14);
        fonts.setOrientation(LinearLayout.VERTICAL);
        removal = text(t("Eigene Schriften entfernst du durch langes Drücken.", "Long press one of your fonts to remove it."));
        fillFonts();
        marks.add(new Set() { public void now(Look l) {
            for (Map.Entry<String, Card> e : styles.entrySet()) e.getValue().select(e.getKey().equals(l.style.id));
            for (Sample s : samples) s.ink(l.ink);
        }});

        head(t("Farbe", "Color"));
        colors = tile();
        final Toggle auto = check(colors, t("Passend zum Hintergrund", "Match the background"), t("Folgt sanft dem Bild hinter der Uhr", "Gently follows the picture behind it"), false, new Flip() { public void to(boolean on) { put("ink", on ? Look.AUTO : Ink.WHITE); }});
        final LinearLayout[] rows = {new LinearLayout(this), new LinearLayout(this)};
        for (LinearLayout l : rows) { l.setPadding(dp(8), dp(4), dp(8), dp(4)); colors.addView(l); }
        marks.add(new Set() { public void now(Look l) {
            auto.set(l.auto());
            fillDots(rows, l);
            if (mixer != null && !l.auto()) mixer.set(l.ink);
        }});

        choice(t("Größe", "Size"), "size", Look.sizeNames());
        choice(t("Datum", "Date"), "date", Look.dateNames());
        if (App.rotation(this) % 180 == 0) choice(t("Position", "Position"), "pos", Look.posNames()); // hochkant bestimmen die Kameras die Seite

        head(t("Anzeigen", "Show"));
        LinearLayout l = tile();
        final Toggle show = check(l, t("Uhrzeit und Datum", "Time and date"), null, false, new Flip() { public void to(boolean on) { put("clock", on); }});
        marks.add(new Set() { public void now(Look x) { show.set(x.show); }});
        check(l, t("Auch im gedimmten Zustand", "Also while dimmed"), t("Gilt immer für alle Hauptscreens", "Always applies to all scenes"), "aod", true);
        View end = new View(this);
        root.addView(end, new LinearLayout.LayoutParams(-1, dp(36)));
    }
    private void choice(String title, final String key, String[] names) {
        head(title);
        final Choice c = add(new Choice(this, names, names, new Choice.Pick() { public void at(int i) { put(key, i); }}), 14);
        marks.add(new Set() { public void now(Look l) { c.set(key.equals("size") ? l.size : key.equals("date") ? l.date : l.pos); }});
    }

    private void put(String key, Object v) { Look.put(this, scene, key, v); changed(key); }
    @Override void changed(String key) {
        if (key.equals("aod")) { KeeperService.refreshed(); return; }
        mark();
        phone.restyle();
        RearActivity.restyle();
    }
    private void mark() {
        Look l = Look.of(this, scene);
        for (Set m : marks) m.now(l);
    }

    // Schriften

    private void fillFonts() {
        fonts.removeAllViews();
        styles.clear();
        samples.clear();
        List<Look.Style> l = new ArrayList<Look.Style>(java.util.Arrays.asList(Look.STYLES));
        l.addAll(OwnFonts.list(this));
        removal.setVisibility(l.size() > Look.STYLES.length ? View.VISIBLE : View.GONE);
        int gap = dp(10), w = (getResources().getDisplayMetrics().widthPixels - 2 * dp(SIDE) - 2 * gap) / 3;
        LinearLayout row = null;
        for (int i = 0; i <= l.size(); i++) {
            final Look.Style s = i < l.size() ? l.get(i) : null;
            Sample probe = s == null ? null : new Sample(this, s, Ink.WHITE, .5f);
            Card c = new Card(this, s == null ? new Icon(this, Icon.PLUS) : probe, s == null ? t("Eigene Schrift", "Your own font") : s.name(), dp(16), dp(12), false);
            c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (s == null) pickFont(); else put("look", s.id); }});
            Ui.press(c);
            if (s != null) { styles.put(s.id, c); samples.add(probe); }
            if (s != null && s.own()) c.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { askRemove(s); return true; }});
            LinearLayout.LayoutParams p;
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                p = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) p.topMargin = gap;
                fonts.addView(row, p);
            }
            p = new LinearLayout.LayoutParams(w, dp(82));
            if (i % 3 > 0) p.leftMargin = gap;
            row.addView(c, p);
        }
    }

    private void askRemove(final Look.Style s) {
        ask(new Sheet(this, s.name(), t("Diese Schrift entfernen? Hauptscreens, die sie nutzen, zeigen dann wieder die feine.", "Remove this font? Scenes that use it go back to the light one."))
                .button(t("Entfernen", "Remove"), true, new Runnable() { public void run() {
                    OwnFonts.remove(ClockActivity.this, s.id);
                    fillFonts();
                    changed("look");
                }}).button(t("Abbrechen", "Cancel"), false, null));
    }

    private void pickFont() {
        // Ohne Filter: Für Schriften nennt jedes Handy einen anderen Dateityp, dann wären manche nicht wählbar
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), FONT); }
        catch (ActivityNotFoundException e) { say(t("Das ging nicht", "That didn't work"), t("Keine Dateiauswahl gefunden.", "No file picker found.")); }
    }
    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (q != FONT || r != RESULT_OK || d == null || d.getData() == null) return;
        final Uri uri = d.getData();
        work(new Work() { public Runnable run() throws Exception {
            final List<OwnFonts.Found> l = OwnFonts.look(ClockActivity.this, uri);
            return new Runnable() { public void run() { if (l.size() == 1) add(l.get(0)); else askFont(l); }};
        }});
    }
    /** In der ZIP-Datei waren mehrere, meistens dieselbe Schrift in verschiedenen Stärken. */
    private void askFont(List<OwnFonts.Found> l) {
        Sheet q = new Sheet(this, t("Welche Schrift?", "Which font?"), null);
        for (final OwnFonts.Found f : l) {
            q.row(f.name, Ui.TEXT, false, new Runnable() { public void run() { add(f); }});
            if (f.letters) q.face(f.face);
        }
        ask(q.button(t("Abbrechen", "Cancel"), false, null));
    }
    private void add(final OwnFonts.Found f) {
        work(new Work() { public Runnable run() throws Exception {
            final String id = OwnFonts.add(ClockActivity.this, f);
            return new Runnable() { public void run() { fillFonts(); put("look", id); }};
        }});
    }

    private interface Work { Runnable run() throws Exception; }
    /** Im Hintergrund arbeiten, das Ergebnis danach vorn verwenden, falls die Seite noch da ist. */
    private void work(final Work w) {
        busy.setText(t("Schrift wird gelesen ...", "Reading the font ..."));
        busy.setVisibility(View.VISIBLE);
        new Thread() { public void run() {
            Runnable then;
            try { then = w.run(); }
            catch (Throwable e) {
                final String why = e.getMessage() != null ? e.getMessage() : e.toString();
                App.log("Schrift: " + why);
                then = new Runnable() { public void run() { say(t("Das ging nicht", "That didn't work"), why); }};
            }
            final Runnable next = then;
            runOnUiThread(new Runnable() { public void run() {
                if (isFinishing() || isDestroyed()) return;
                busy.setVisibility(View.GONE);
                next.run();
            }});
        }}.start();
    }

    // Farben

    /** Die festen Farben, eine selbst gewählte und der Ring zum Farbfeld. */
    private void fillDots(LinearLayout[] rows, Look l) {
        int own = l.ink;
        for (int c : Look.INKS) if (c == own) own = 0;
        boolean same = !dots.isEmpty() && (own == Look.AUTO ? dots.size() == Look.INKS.length + 1 : dots.size() == Look.INKS.length + 2 && dots.get(Look.INKS.length).color == own);
        if (!same) {
            dots.clear();
            for (LinearLayout r : rows) r.removeAllViews();
            String[] names = Look.inkNames();
            for (int i = 0; i < names.length; i++) dot(Look.INKS[i], names[i]);
            if (own != Look.AUTO) dot(own, t("Eigene Farbe ", "Own color ") + Mixer.hex(own));
            dots.add(new Dot(this, 0, t("Farbe selbst wählen", "Pick any color"), new View.OnClickListener() { public void onClick(View v) { mix(); }}));
            for (int i = 0; i < 12; i++) rows[i / 6].addView(i < dots.size() ? dots.get(i) : new View(this), new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        for (Dot d : dots) d.select(d.color != 0 && d.color == l.ink);
    }
    private void dot(final int c, String name) { dots.add(new Dot(this, c, name, new View.OnClickListener() { public void onClick(View v) { put("ink", c); }})); }

    /** Farbfeld unter den Punkten auf- und zuklappen. Vorschau und Rückdisplay ziehen schon beim Schieben mit. */
    private void mix() {
        if (mixer != null) { mixer.setVisibility(mixer.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); return; }
        mixer = new Mixer(this, picture, new Spectrum.Pick() { public void color(int c, boolean done) {
            if (done) { put("ink", c); return; }
            phone.ink(c);
            if (Scene.current(ClockActivity.this).id.equals(scene.id)) RearActivity.ink(c);
        }});
        colors.addView(mixer);
        mark();
    }
}
