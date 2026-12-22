package de.rueckdisplay.app;

/**
 * Entscheidet, wann die Animation vorn ist und wann Kamera oder Xiaomis Anzeige Vorrang haben.
 * Grundregel: Ist etwas anderes vorn, bleibt es dort, bis das Rückdisplay dunkel wird. Erst dann
 * kommt die Animation zurück. Ohne Android geschrieben, damit sich die Abläufe testen lassen.
 */
final class Brain {
    static final int UNKNOWN = 0, OWN = 1, XIAOMI = 2, APP = 3;
    static final int MAX_FAILS = 4, MAX_LOSSES = 3;
    private static final long LAUNCH_MS = 3500, SAVE_MS = 3000, DARK_MS = 600;

    interface Front { void is(int who); }
    interface Device {
        long now();
        boolean lit();                         // Rückdisplay ist an
        boolean unlocked();
        boolean shown();                       // unser Fenster ist hinten zu sehen
        boolean alive();                       // unser Fenster existiert hinten noch
        boolean canLaunch();
        boolean mayLight();                    // Einstellung an, Hauptdisplay an und hochkant
        void launch(boolean wake, int attempt);
        void openCamera();
        void closeCamera(Runnable then);       // nur falls sie hinten noch vorn ist
        void openXiaomi();
        void front(Front f);
        void later(long ms);                   // ruft tick() auf, ersetzt den vorigen Termin
        void log(String s);
    }

    private final Device d;
    private boolean yielding, byUser, camera, seenLit, launching, launchWake, asking, stopped;
    private boolean blind; // meldet dieses Gerät "dunkel", obwohl es berührt wird? Dann nie danach richten
    private long yieldAt, darkAt = -1, lastLaunch, shownAt, claimUntil = -1, lastAutoWake = -1000000;
    private int fails, losses, ownSeen, darkTries; // darkTries: Versuche, seit hinten zuletzt an war

    Brain(Device d) { this.d = d; }

    boolean yielding() { return yielding; }
    void stop() { stopped = true; }

    /** "Auf Rückdisplay zeigen" getippt. */
    void start() { reset(); launch(true); }

    private void reset() { fails = 0; losses = 0; ownSeen = 0; yielding = false; launching = false; darkTries = 0; }

    /** touched: kam wirklich vom Rückdisplay (und nicht aus der Mitteilung auf dem Hauptdisplay). */
    void swipe(int s, boolean touched) {
        if (stopped || s == Rules.NONE) return;
        if (yielding && byUser && d.now() - yieldAt < 2500) return; // öffnet sich schon
        if (touched && !d.lit()) blind = true;
        yieldTo(true, s == Rules.SIDE);
        if (camera) d.openCamera(); else d.openXiaomi();
        d.later(1500);
    }

    /** Kamera oder Xiaomis Anzeige ließ sich nicht öffnen: Animation bleibt einfach vorn. */
    void openFailed() { yielding = false; d.later(900); }

    void onCreated() { launching = false; fails = 0; }
    void onShown() { launching = false; yielding = false; darkTries = 0; ownSeen = 0; shownAt = d.now(); }
    void onHidden() { if (!stopped) d.later(900); }
    void onLitChanged() { if (!stopped) d.later(900); }

    /** Entsperrt: Xiaomis Uhr darf verdrängt werden, eine offene Kamera nicht. */
    void onUnlock() {
        if (stopped) return;
        reset();
        claimUntil = d.now() + 4000;
        d.later(700);
    }

    /** Home auf dem Hauptdisplay holt bei Xiaomi die Uhr nach hinten: das war nicht so gemeint. */
    void onHome() {
        if (stopped) return;
        claimUntil = d.now() + 2500;
        if (!yielding) d.later(900);
    }

    private void yieldTo(boolean user, boolean cam) {
        yielding = true; byUser = user; camera = cam; seenLit = false; darkAt = -1; launching = false;
        yieldAt = d.now();
    }

    void tick() {
        if (stopped || asking) return;
        long now = d.now();
        if (launching) {
            long left = LAUNCH_MS - (now - lastLaunch);
            if (left > 0) { d.later(left); return; }
            launching = false;
            if (++fails >= MAX_FAILS) { d.log("Aufgegeben. Bitte Protokoll kopieren und an Claude schicken."); return; }
            launch(launchWake);
            return;
        }
        if (yielding) { yieldTick(now); return; }
        if (d.shown() || fails >= MAX_FAILS || losses >= MAX_LOSSES) return;
        if (!d.unlocked()) return; // HyperOS erlaubt den Start nur entsperrt, danach kommt onUnlock
        final boolean lit = d.lit();
        if (lit) darkTries = 0;
        if (!lit && darkTries >= 2) return; // sonst Dauerstreit mit Xiaomi im Dunkeln
        if (!lit && !d.alive()) { darkTries++; launch(false); return; }
        asking = true;
        d.front(new Front() { public void is(int who) {
            asking = false;
            if (stopped || yielding || launching || d.shown()) return;
            if (lit) covered(who); else coveredInDark(who);
        }});
    }

    /** Hinten ist an, aber etwas anderes ist vorn. */
    private void covered(int who) {
        long now = d.now();
        if (who == OWN) { if (++ownSeen < 5) d.later(1500); return; } // Übergang, aber nicht endlos nachsehen
        if (now < claimUntil && who != APP) { launch(false); return; }
        losses = now - shownAt < 5000 ? losses + 1 : 0;
        if (losses >= MAX_LOSSES) { d.log("Xiaomi holt sich das Rückdisplay immer wieder. Pause bis zum nächsten Entsperren."); return; }
        d.log("Etwas anderes ist vorn, Animation wartet");
        yieldTo(false, false);
        d.later(2000);
    }

    /** Hinten ist dunkel: Xiaomis Uhr leise verdrängen, damit beim Einschalten die Animation da ist. */
    private void coveredInDark(int who) {
        if (who == XIAOMI || (who == UNKNOWN && darkTries == 0)) { darkTries++; launch(false); }
    }

    private void yieldTick(long now) {
        if (d.shown()) {
            if (now - yieldAt < 4000) { d.later(1000); return; } // das andere öffnet sich noch
            yielding = false;
            return;
        }
        if (blind || d.lit()) { seenLit = true; darkAt = -1; d.later(2000); return; }
        if (!seenLit && now - yieldAt < 5000) { d.later(700); return; }
        if (darkAt < 0) darkAt = now;
        long wait = (camera ? SAVE_MS : DARK_MS) - (now - darkAt);
        if (wait > 0) { d.later(wait); return; }
        if (!camera) { comeBack(); return; }
        camera = false;
        asking = true;
        d.closeCamera(new Runnable() { public void run() { asking = false; if (!stopped && yielding) comeBack(); }});
    }

    private void comeBack() {
        yielding = false;
        if (!d.unlocked()) { d.log("Animation kommt nach dem Entsperren zurück"); return; }
        long now = d.now();
        boolean wake = d.mayLight() && (byUser || now - lastAutoWake > 15000);
        if (wake && !byUser) lastAutoWake = now;
        d.log("Rückdisplay wurde dunkel, Animation kommt zurück");
        launch(wake);
    }

    private void launch(boolean wake) {
        if (!d.canLaunch()) { d.log("Zurückholen geht gerade nicht (kein Shizuku und keine Erlaubnis dafür)"); return; }
        launching = true; launchWake = wake; lastLaunch = d.now();
        d.launch(wake, fails);
        d.later(LAUNCH_MS);
    }
}
