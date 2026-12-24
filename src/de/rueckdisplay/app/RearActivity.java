package de.rueckdisplay.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Das Fenster auf dem Rückdisplay. Wird nur von KeeperService geöffnet. */
public class RearActivity extends Activity {
    static RearActivity current;
    boolean started;
    private FrameLayout root;
    private ContentView view;
    private Picker picker;
    private View hint;
    private int rear = -1;
    private final Dimmer dimmer = new Dimmer(new Dimmer.Screen() {
        @Override public void dim(boolean on) {
            if (view == null) return;
            if (on) { closePicker(); dropHint(); }
            view.dim(on);
            view.play(started && !on);
        }
        @Override public void push() { RearActivity.this.push(); }
        @Override public void redraw() { if (view != null) view.refreshClock(); }
        @Override public void alarm(boolean on) { ClockReceiver.set(RearActivity.this, on && App.aod(RearActivity.this)); }
        @Override public void log(String s) { App.log(s); }
    });
    private final DisplayManager.DisplayListener displays = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) {}
        @Override public void onDisplayChanged(int id) { if (id == rear && onRear()) dimmer.changed(rearState()); }
    };
    private final Runnable redraw = new Runnable() { public void run() { if (view != null) view.refreshClock(); }};
    private float x0, y0;
    private long t0, startedAt;
    private boolean oneFinger, eaten;
    private final Runnable stranded = new Runnable() { public void run() {
        App.log("Fenster blieb auf dem Hauptdisplay, schließe es");
        finish();
    }};

    /** Läuft es hinten (nicht nur auf dem Weg dorthin)? */
    boolean onRear() { return view != null && !isFinishing(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String token = getIntent().getStringExtra("token");
        if (token == null || !token.equals(KeeperService.token)) { finish(); return; }
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        int id = getWindowManager().getDefaultDisplay().getDisplayId();
        if (id == Display.DEFAULT_DISPLAY) { // nur auf dem Weg nach hinten
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            if (KeeperService.onOpenedOnMain(getTaskId())) App.MAIN.postDelayed(stranded, 2500); else finish();
            return;
        }
        if (getIntent().getBooleanExtra("wake", false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        try { Activity.class.getMethod("setTranslucent", boolean.class).invoke(this, false); } catch (Throwable ignored) {}
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        window();
        view = new ContentView(this, Scene.current(this));
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        rear = id;
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).registerDisplayListener(displays, App.MAIN);
        hint();
        dimmer.changed(rearState());
        KeeperService.onCreatedOnRear(id);
    }

    private int rearState() { return getWindowManager().getDefaultDisplay().getState(); }

    /** Volle Minute, während die Uhr auf dem gedimmten Display steht. */
    static void minute() {
        if (current == null || !current.onRear()) return;
        current.view.check();
        current.dimmer.minute();
    }
    /** Aussehen der Uhr geändert: nur sie neu aufbauen, die Animation läuft weiter. */
    static void restyle() {
        if (current == null || !current.onRear()) return;
        current.view.restyle();
        current.dimmer.fresh();
    }
    /** Auf dem gedimmten Display hat sich eine Zeile geändert. */
    static void fresh(ContentView v) { if (current != null && current.onRear() && current.view == v) current.dimmer.fresh(); }

    /**
     * Bringt ein neues Bild auf das gedimmte Display. Im Tiefschlaf nimmt es keine an. Solange diese Sperre
     * gehalten wird, schaltet das System kurz um, so aktualisieren sich auch die Always-on-Uhren des Systems.
     */
    private void push() {
        try { ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(0x80, "Rueckdisplay:uhr").acquire(400); } // DRAW_WAKE_LOCK
        catch (Throwable t) { App.log("Gedimmte Uhr: " + t); }
        App.MAIN.removeCallbacks(redraw);
        App.MAIN.postDelayed(redraw, 60);
    }

    private void window() {
        try { // 3 = ganze Fläche samt Kamerabereich, 2 = Kamerabereich aussparen
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(lp, App.avoidCamera(this) ? 2 : 3);
            getWindow().setAttributes(lp);
        } catch (Throwable t) { App.log("Kamerabereich: " + t); }
        if (App.lit(this)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Neuer Hauptscreen oder geänderte Einstellung: weich überblenden, ohne das Fenster neu zu öffnen. */
    void reload() {
        if (!onRear()) return;
        window();
        final ContentView old = view;
        view = new ContentView(this, Scene.current(this));
        root.addView(view, 0, new FrameLayout.LayoutParams(-1, -1));
        view.dim(dimmer.dim());
        view.play(started && !dimmer.dim());
        old.animate().alpha(0).setStartDelay(500).setDuration(350).withEndAction(new Runnable() { public void run() { root.removeView(old); old.close(); }});
    }

    /** Beim ersten Mal zeigen, wie man hier umschaltet. */
    private void hint() {
        int n = App.prefs(this).getInt("hint", 0);
        if (n >= 3) return;
        App.prefs(this).edit().putInt("hint", n + 1).apply();
        final TextView t = Cards.label(this, Lang.of("Lange drücken: Hauptscreen wählen", "Long press: choose a scene"), 32);
        t.setPadding(36, 18, 36, 20);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xCC10132E);
        g.setCornerRadius(40);
        t.setBackground(g);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        p.rightMargin = 40;
        root.addView(t, p);
        hint = t;
        t.animate().alpha(0).setStartDelay(6000).setDuration(500).withEndAction(new Runnable() { public void run() { dropHint(); }});
    }
    private void dropHint() { if (hint != null) root.removeView(hint); hint = null; }

    private final Runnable longPress = new Runnable() { public void run() {
        if (picker != null || !onRear() || !started) return;
        eaten = true; // der Rest dieser Berührung gehört niemandem mehr
        long now = SystemClock.uptimeMillis();
        MotionEvent c = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, x0, y0, 0);
        RearActivity.super.dispatchTouchEvent(c);
        c.recycle();
        root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        openPicker();
    }};

    private void openPicker() {
        int w = root.getWidth(), h = root.getHeight(), cam = App.avoidCamera(this) ? 0 : Math.round(w * .303f);
        boolean turned = App.rotation(this) == 180;
        picker = new Picker(this, w, h, turned ? 0 : cam, turned ? w - cam : w, new Picker.Listener() {
            @Override public void picked(Scene s) {
                boolean other = !s.id.equals(Scene.current(RearActivity.this).id);
                if (other) { Scene.select(RearActivity.this, s); reload(); }
                close();
                if (MainActivity.onScene != null) MainActivity.onScene.run();
            }
            @Override public void close() { closePicker(); }
        });
        if (turned) picker.setRotation(180);
        root.addView(picker, new FrameLayout.LayoutParams(-1, -1));
        view.hold(true);
        picker.setAlpha(0);
        picker.animate().alpha(1).setDuration(160);
        Folder.sync(this, true, new Folder.Done() { public void done(boolean changed, String problem) {
            if (!changed || !onRear()) return;
            if (Scene.current(RearActivity.this).folder) reload();
            if (picker != null) { picker.stop(); root.removeView(picker); picker = null; openPicker(); }
        }});
    }
    private void closePicker() {
        final Picker p = picker;
        if (p == null) return;
        picker = null;
        view.hold(false);
        p.stop();
        p.animate().alpha(0).setDuration(200).withEndAction(new Runnable() { public void run() { root.removeView(p); }});
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        startedAt = SystemClock.elapsedRealtime();
        if (view != null) {
            view.play(!dimmer.dim());
            view.refreshClock();
            dimmer.started(true);
            KeeperService.onShownOnRear();
        }
    }
    @Override protected void onStop() {
        super.onStop();
        started = false;
        App.MAIN.removeCallbacks(longPress);
        if (view != null) { closePicker(); view.play(false); dimmer.started(false); KeeperService.onHidden(); }
    }
    @Override protected void onDestroy() {
        super.onDestroy();
        App.MAIN.removeCallbacks(stranded);
        if (current == this) current = null;
        if (view != null) { // auch die gerade ausgeblendeten schließen
            ((DisplayManager) getSystemService(DISPLAY_SERVICE)).unregisterDisplayListener(displays);
            App.MAIN.removeCallbacks(redraw);
            dimmer.started(false);
            for (int i = root.getChildCount() - 1; i >= 0; i--) if (root.getChildAt(i) instanceof ContentView) ((ContentView) root.getChildAt(i)).close();
            KeeperService.onHidden();
        }
    }

    /** Tippen geht an die Animation, lange drücken öffnet die Auswahl, Wischen die Kamera oder Xiaomis Anzeige. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            x0 = e.getX(); y0 = e.getY(); t0 = e.getEventTime(); oneFinger = true; eaten = false;
            if (view != null) { dimmer.touched(rearState()); KeeperService.onTouched(); }
            if (picker == null && view != null) App.MAIN.postDelayed(longPress, 480);
        } else if (a == MotionEvent.ACTION_POINTER_DOWN) oneFinger = false;
        if (a != MotionEvent.ACTION_DOWN && (a != MotionEvent.ACTION_MOVE || Math.abs(e.getX() - x0) > 26 || Math.abs(e.getY() - y0) > 26))
            App.MAIN.removeCallbacks(longPress);
        if (eaten) return true;
        if (picker != null) picker.touched();
        if (a == MotionEvent.ACTION_UP && oneFinger && view != null) {
            View w = getWindow().getDecorView();
            int s = Rules.swipe(x0, y0, e.getX(), e.getY(), e.getEventTime() - t0, w.getWidth(), w.getHeight());
            if (s == Rules.OTHER || (s == Rules.SIDE && picker == null)) {
                MotionEvent c = MotionEvent.obtain(e);
                c.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(c);
                c.recycle();
                if (picker != null) closePicker(); else KeeperService.swiped(s);
                return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    /**
     * Wer ganz am rechten Rand zu wischen beginnt, löst HyperOS' Zurück-Geste aus. Auf der Animation
     * heißt das auch "Kamera". Kurz nach dem Erscheinen nicht: Damit wurde dann die Kamera geschlossen.
     */
    @Override public void onBackPressed() {
        if (picker != null) { closePicker(); return; }
        if (view != null && started && SystemClock.elapsedRealtime() - startedAt > 2000) KeeperService.swiped(Rules.SIDE);
    }
}
