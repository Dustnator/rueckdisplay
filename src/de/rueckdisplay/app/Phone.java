package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import java.io.IOException;
import java.io.InputStream;

/**
 * Das Handy von hinten: Rahmen und Linsen sind ein Bild mit einem Loch, dahinter läuft der Hauptscreen. Ringsum
 * leuchtet es schwach in dessen Farbe. Zuerst steht nur das Vorschaubild da, die Animation blendet sich darüber.
 */
final class Phone extends ViewGroup {
    private static final float W = 1200, HIGH = 1100, NEAR = 775, ZOOM = 1.16f; // Maße des Bildes, nah: bis unter das Display
    private static final float LEFT = 153.2f, TOP = 110.1f, RIGHT = 1046.8f, BOTTOM = 655.8f; // das Loch darin
    private static final long GLOW_MS = 700, WAIT_MS = 500;
    private static final float[] STOPS = {0, .25f, .5f, .75f, 1}, FALL = {.80f, .70f, .46f, .20f, 0}; // so klingt der Schein aus
    private static Bitmap frame; // bleibt da, solange die App läuft: Jede Seite braucht es
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), glow = new Paint(), fade = new Paint();
    private final RectF r = new RectF();
    private final FrameLayout screen;
    private final boolean near;
    private final int dark; // so hoch ist der Verlauf am unteren Rand
    private int space, from, to;
    private long since = -GLOW_MS;
    private Scene scene;
    private ContentView still, live;
    private boolean animated, moves, playing, touchable; // animated: Animationen sind am Handy an, moves: hier soll eine laufen
    private final Runnable start = new Runnable() { public void run() { animate(scene); }};

    /** near: nur das Display, groß. */
    Phone(Context c, boolean near) {
        super(c);
        this.near = near;
        dark = Ui.dp(c, near ? 40 : 110);
        setWillNotDraw(false);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); // sonst springt die Seite zur Animation
        screen = new FrameLayout(c);
        screen.setBackgroundColor(Ui.BLACK);
        screen.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(screen);
        animated = Settings.Global.getFloat(c.getContentResolver(), "animator_duration_scale", 1) > 0;
        if (frame == null) Thumbs.run(new Runnable() { public void run() { load(); }});
    }
    private void load() {
        try {
            InputStream in = getContext().getAssets().open("handy.webp");
            try { frame = BitmapFactory.decodeStream(in); } finally { in.close(); }
        } catch (IOException e) { App.log("Bild vom Handy: " + e); }
        postInvalidate();
    }

    /** Freier Platz über dem Handy, zum Beispiel für die Statusleiste. */
    void space(int px) { space = px; requestLayout(); }

    /** Zeigt einen Hauptscreen, weich überblendet. live: danach läuft auch seine Animation. */
    void show(Scene s, boolean live) {
        halt();
        scene = s;
        moves = live && animated;
        still = new ContentView(getContext(), s, ContentView.STILL, null);
        final ContentView v = still;
        screen.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (screen.getChildCount() > 1) {
            v.setAlpha(0);
            v.animate().alpha(1).setDuration(350).withEndAction(new Runnable() { public void run() { while (screen.getChildAt(0) != v && screen.getChildCount() > 1) drop((ContentView) screen.getChildAt(0)); }});
        }
        Thumbs.get(getContext(), s, new Thumbs.Done() { public void ready(Bitmap b) { if (still == v) tint(Backdrop.shine(b)); }});
        if (moves && playing) postDelayed(start, WAIT_MS);
    }
    private void drop(ContentView v) { v.close(); screen.removeView(v); }

    private void animate(final Scene s) {
        live = new ContentView(getContext(), s, ContentView.LIVE, new ContentView.Host() {
            @Override public void ready() { if (live != null) live.animate().alpha(1).setDuration(400); }
            @Override public void failed() { halt(); } // dann bleibt das Bild stehen
        });
        live.setAlpha(.01f); // bei 0 würde sie gar nicht erst zeichnen
        screen.addView(live, new FrameLayout.LayoutParams(-1, -1));
        live.play(playing);
    }
    private void halt() {
        removeCallbacks(start);
        if (live != null) drop(live);
        live = null;
    }

    /** Zum Bedienen, mit allem, was hinten auch zu sehen ist. */
    void use(Scene s) {
        scene = s;
        touchable = true;
        live = new ContentView(getContext(), s, ContentView.FULL, null);
        screen.addView(live, new FrameLayout.LayoutParams(-1, -1));
        Thumbs.get(getContext(), s, new Thumbs.Done() { public void ready(Bitmap b) { tint(Backdrop.shine(b)); }});
    }

    void play(boolean on) {
        if (on == playing) return;
        playing = on;
        if (live != null) live.play(on);
        else if (on && moves) postDelayed(start, WAIT_MS);
        else removeCallbacks(start);
    }
    /** Die Seite ist verdeckt: Das Bild bleibt, die Animation gibt ihren Speicher frei. play(true) holt sie zurück. */
    void rest() { playing = false; halt(); }
    /** Die Uhr sieht jetzt anders aus. */
    void restyle() { if (still != null) still.restyle(); if (live != null) live.restyle(); }
    /** Nur ihre Farbe, zum Ausprobieren. */
    void ink(int color) { if (still != null) still.ink(color); }
    void close() {
        rest();
        for (int i = screen.getChildCount() - 1; i >= 0; i--) drop((ContentView) screen.getChildAt(i));
        still = null;
    }

    private void tint(int color) {
        if (color == to) return;
        from = glow();
        to = color;
        since = SystemClock.uptimeMillis();
        invalidate();
    }
    private int glow() { return Ink.mix(from, to, Math.min(1, (SystemClock.uptimeMillis() - since) / (float) GLOW_MS)); }

    private float scale() { return getWidth() / W * (near ? ZOOM : 1); }
    private float edge() { return (getWidth() - W * scale()) / 2; }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws);
        float k = w / W * (near ? ZOOM : 1);
        setMeasuredDimension(w, space + Math.round((near ? NEAR : HIGH) * k));
        screen.measure(MeasureSpec.makeMeasureSpec(Math.round((RIGHT - LEFT) * k) + 2, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round((BOTTOM - TOP) * k) + 2, MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed, int l, int t, int right, int b) {
        int x = Math.round(edge() + LEFT * scale()) - 1, y = Math.round(space + TOP * scale()) - 1; // ringsum ein Pixel unter dem Rahmen
        screen.layout(x, y, x + screen.getMeasuredWidth(), y + screen.getMeasuredHeight());
        fade.setShader(new LinearGradient(0, getHeight() - dark, 0, getHeight(), 0, Ui.BLACK, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        int color = glow(), n = STOPS.length;
        int[] ring = new int[n];
        for (int i = 0; i < n; i++) ring[i] = Ink.fade(color, FALL[i]);
        float w = getWidth(), y = space + (TOP + BOTTOM) / 2 * scale();
        glow.setShader(new RadialGradient(w / 2, y, w * .82f, ring, STOPS, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, getHeight(), glow);
        if (SystemClock.uptimeMillis() - since < GLOW_MS) postInvalidateOnAnimation();
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (frame == null) return; // ohne Rahmen stünde der Hauptscreen eckig da
        super.dispatchDraw(c);
        float k = scale();
        r.set(edge(), space, edge() + W * k, space + HIGH * k);
        c.save();
        c.clipRect(0, 0, getWidth(), getHeight());
        c.drawBitmap(frame, null, r, p);
        c.restore();
        c.drawRect(0, getHeight() - dark, getWidth(), getHeight(), fade); // läuft unten ins Schwarze aus
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return !touchable; }
}
