package de.rueckdisplay.app;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Auswahl auf dem Rückdisplay: Karten nebeneinander, wischen blättert, antippen wechselt den Hauptscreen. */
final class Picker extends FrameLayout {
    interface Listener { void picked(Scene s); void close(); }
    private static final long OPEN_MS = 15000;
    private final Listener listener;
    private final Runnable timeout = new Runnable() { public void run() { listener.close(); }};

    /** w, h: Fensterfläche. Der sichtbare Teil neben den Kameras reicht von left bis right. */
    Picker(Context c, int w, int h, int left, int right, Listener l) {
        super(c);
        listener = l;
        setBackgroundColor(0xEB000000);
        setOnClickListener(new OnClickListener() { public void onClick(View v) { listener.close(); }});
        final int card = Math.round((right - left) * .74f), gap = Math.round(card * .05f), mid = (left + right) / 2;
        TextView head = Ui.label(c, Lang.of("Hauptscreen wählen", "Choose a scene"), 0, Ui.TEXT, Fonts.title(c));
        head.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * .068f);
        head.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(right - left, -2);
        hp.leftMargin = left;
        hp.topMargin = Math.round(h * .1f);
        addView(head, hp);

        LinearLayout row = new LinearLayout(c);
        row.setPadding(mid - card / 2, 0, w - mid - card / 2, 0);
        List<Scene> all = Scene.all(c);
        String now = Scene.current(c).id;
        ImageView[] pictures = new ImageView[all.size()];
        int at = 0;
        for (int i = 0; i < all.size(); i++) {
            final Scene s = all.get(i);
            boolean sel = s.id.equals(now);
            if (sel) at = i;
            Card v = new Card(c, pictures[i] = new ImageView(c), s.title(), Math.round(card * .09f), h * .06f, true);
            v.select(sel);
            v.setOnClickListener(new OnClickListener() { public void onClick(View x) { listener.picked(s); }});
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(card, card * 596 / 976);
            if (i > 0) p.leftMargin = gap;
            row.addView(v, p);
        }
        for (int k = 0; k < all.size(); k++) { // von der sichtbaren Karte nach außen
            if (at - k >= 0) Thumbs.into(pictures[at - k], all.get(at - k));
            if (k > 0 && at + k < all.size()) Thumbs.into(pictures[at + k], all.get(at + k));
        }
        final Strip strip = new Strip(c, card + gap, all.size());
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(OVER_SCROLL_NEVER);
        strip.addView(row);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2);
        sp.topMargin = Math.round(h * .27f);
        addView(strip, sp);
        final int start = at * (card + gap);
        strip.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int a, int b, int d, int e, int f, int g, int i, int j) {
                strip.removeOnLayoutChangeListener(this);
                strip.scrollTo(start, 0);
            }
        });
        touched();
    }

    void touched() { removeCallbacks(timeout); postDelayed(timeout, OPEN_MS); }
    void stop() { removeCallbacks(timeout); Thumbs.trim(); }

    /** Bleibt nach dem Wischen immer mit einer Karte in der Mitte stehen. */
    private static final class Strip extends HorizontalScrollView {
        private final int step, count;
        private boolean flung;
        Strip(Context c, int step, int count) { super(c); this.step = step; this.count = count; }
        @Override public void fling(int v) { flung = true; settle(v); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            flung = false;
            boolean r = super.onTouchEvent(e);
            if (!flung && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) settle(0);
            return r;
        }
        private void settle(int v) {
            final int x = target(getScrollX(), v, step, count) * step;
            post(new Runnable() { public void run() { smoothScrollTo(x, 0); }});
        }
    }

    /** Welche Karte soll in die Mitte? v ist die Wischgeschwindigkeit in Pixeln pro Sekunde. */
    static int target(int x, int v, int step, int count) {
        float at = x / (float) step;
        int far = Math.min(4, Math.abs(v) / 3000); // kräftig gewischt: mehrere Karten weiter
        int i = v > 250 ? (int) Math.floor(at + .02f) + 1 + far : v < -250 ? (int) Math.ceil(at - .02f) - 1 - far : Math.round(at);
        return Math.max(0, Math.min(count - 1, i));
    }
}
