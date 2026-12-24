package de.rueckdisplay.app;

/**
 * Entscheidet, wann die Animation vorn ist und wann Kamera oder Xiaomis Anzeige Vorrang haben.
 * Grundregel: Ist etwas anderes vorn, bleibt es dort, bis das Rückdisplay dunkel wird. Erst dann
 * kommt die Animation zurück. Ohne Android geschrieben, damit sich die Abläufe testen lassen.
 *
 * Zweite Regel: Das Hauptdisplay geht vor. Android gibt immer nur einem Display den Fokus. Ein neues Fenster
 * hinten nimmt ihn dem Hauptdisplay weg, und dort gehen Tastatur und Suche zu. Von selbst öffnet sich hinten
 * also nur etwas, wenn das Hauptdisplay aus ist, gerade entsperrt wurde oder jemand das Rückdisplay einschaltet.
 * Sonst wird es vorgemerkt.
 *
 * Xiaomis Uhr legt sich bei jedem Abdunkeln über unser Fenster, und neu öffnen lässt HyperOS es nur entsperrt.
 * Es ist aber noch da und lässt sich nach vorn holen, am besten gleich im Dunkeln, dann sieht man nichts davon.
 */
final class Brain {
    static final int MAX_FAILS = 4, MAX_LOSSES = 3, MAX_STARTS = 6, MAX_RAISES = 60, LIFTS = 3;
    private static final long LAUNCH_MS = 3500, SAVE_MS = 3000, DARK_MS = 150, LOOK_MS = 2500, UNLOCK_MS = 500, TOUCH_MS = 2500;
    private static final long NEVER = -1000000;

    interface Device {
        long now();
        boolean lit();                         // Rückdisplay ist an
        boolean unlocked();
        boolean mainOn();                      // Hauptdisplay ist an, dort kann also gerade jemand tippen
        boolean shown();                       // unser Fenster ist hinten zu sehen
        boolean alive();                       // unser Fenster existiert hinten noch
        boolean canLaunch();
        boolean raise();                       // holt unser überdecktes Fenster nach vorn. false: geht hier nicht
        boolean mayLight();                    // Einstellung an, Hauptdisplay an und hochkant
        void launch(boolean wake, int attempt);
        void openCamera();
        void openXiaomi();
        void later(long ms);                   // ruft tick() auf, ersetzt den vorigen Termin
        void log(String s);
    }

    private final Device d;
    private boolean yielding, byUser, camera, seenLit, launching, launchWake, stopped;
    private boolean blind; // meldet dieses Gerät "dunkel", obwohl es berührt wird? Dann nie danach richten
    private boolean owed;  // vorgemerkt: Die Animation fehlt hinten und kommt bei der nächsten Gelegenheit
    private boolean doubt; // Seit dem letzten Blick könnte Xiaomi sie verdrängt haben, nachsehen lässt sich das nicht
    private boolean asked; // "Auf Rückdisplay zeigen" getippt, das darf immer
    private boolean lockedStart;
    private long yieldAt, darkAt = -1, lastLaunch, shownAt, claimUntil = -1, freeUntil = NEVER, pauseUntil = NEVER;
    private long touchedAt = NEVER;  // letzte Berührung auf dem Rückdisplay
    private int fails, losses, darkTries, lifts; // darkTries: Versuche im Dunkeln, lifts: im Hellen, seit hinten umgeschaltet wurde
    private final Brake starts = new Brake(MAX_STARTS), raises = new Brake(MAX_RAISES);

    Brain(Device d) { this.d = d; }

    boolean yielding() { return yielding; }
    void stop() { stopped = true; }

    /** "Auf Rückdisplay zeigen" getippt. */
    void start() { reset(); asked = true; pauseUntil = NEVER; starts.count = 0; launch(true); }

    /** Nach einem Neustart des Handys oder einem Update: bei der nächsten Gelegenheit. */
    void arrive() { reset(); owed = true; d.later(0); }

    private void reset() { fails = 0; losses = 0; yielding = false; launching = false; darkTries = 0; asked = false; }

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

    /** Vorgemerkt bleibt es, bis es zu sehen war: Im Dunkeln kann Xiaomis Uhr noch darüberkommen. */
    void onCreated() { launching = false; asked = false; fails = 0; }
    /** Auch bei ausgeschaltetem Rückdisplay startet das Fenster kurz und hält sofort wieder an. Das zählt nicht als gesehen. */
    void onShown() {
        launching = false; yielding = false; shownAt = d.now();
        if (d.lit()) { darkTries = 0; lifts = 0; owed = false; doubt = false; }
    }
    void onTouched() { touchedAt = d.now(); }
    void onHidden() { if (!stopped) d.later(900); }
    void onLitChanged() {
        if (stopped) return;
        boolean lit = d.lit();
        long now = d.now();
        lifts = 0;
        if (lit) freeUntil = now + LOOK_MS; // jemand schaut nach hinten, vorn tippt also niemand
        else {
            doubt = true;
            freeUntil = now - touchedAt < TOUCH_MS ? now + TOUCH_MS : NEVER; // eben noch hinten getippt und selbst ausgeschaltet
        }
        d.later(lit && (owed || doubt) ? 0 : 300);
    }
    /** Hauptdisplay geht aus: der beste Moment, Vorgemerktes nachzuholen. true: Es gibt etwas zu tun, bitte so lange wach bleiben. */
    boolean onMainChanged(boolean on) {
        if (stopped || on || !owed) return false;
        d.later(400);
        return true;
    }

    /** Entsperrt: Xiaomis Uhr darf verdrängt werden, eine offene Kamera nicht. */
    void onUnlock() {
        if (stopped) return;
        reset();
        doubt = true;
        claimUntil = d.now() + 4000;
        if (owed) freeUntil = Math.max(freeUntil, d.now() + UNLOCK_MS); // gleich jetzt, bevor vorn etwas offen ist
        d.later(owed ? 50 : 700);
    }

    /** Home auf dem Hauptdisplay holt bei Xiaomi die Uhr nach hinten: das war nicht so gemeint. */
    void onHome() {
        if (stopped) return;
        doubt = true;
        claimUntil = d.now() + 2500;
        if (!yielding) d.later(900);
    }

    /** Das Fenster kam auf dem Hauptdisplay an: Hier geht es nicht, also nicht weiter probieren. */
    void onMisplaced() {
        launching = false; asked = false; owed = true;
        fails = MAX_FAILS;
        d.log("HyperOS lässt das Fenster nicht nach hinten");
    }

    private void yieldTo(boolean user, boolean cam) {
        yielding = true; byUser = user; camera = cam; seenLit = false; darkAt = -1; launching = false; asked = false; darkTries = 0;
        yieldAt = d.now();
    }

    void tick() {
        if (stopped) return;
        long now = d.now();
        if (launching) {
            long left = LAUNCH_MS - (now - lastLaunch);
            if (left > 0) { d.later(left); return; }
            launching = false;
            if (lockedStart) { owed = true; d.log("Gesperrt lässt HyperOS das Fenster nicht zu, es kommt beim Entsperren"); return; }
            if (++fails >= MAX_FAILS) { asked = false; d.log("Aufgegeben. Bitte das Protokoll kopieren und den Fehler melden."); return; }
            fetch(launchWake);
            return;
        }
        if (yielding) { yieldTick(now); return; }
        if (d.shown()) { if (d.lit()) { owed = false; doubt = false; } return; }
        if (fails >= MAX_FAILS || losses >= MAX_LOSSES) return;
        if (d.lit()) { darkTries = 0; covered(now); }
        else if (!d.alive() || doubt || owed) fetch(false); // leise verdrängen, damit beim Einschalten die Animation da ist
    }

    /** Hinten ist an, aber etwas anderes ist vorn. */
    private void covered(long now) {
        if (owed || doubt || now < claimUntil) { fetch(false); return; }
        losses = now - shownAt < 5000 ? losses + 1 : 0;
        if (losses >= MAX_LOSSES) { d.log("Xiaomi holt sich das Rückdisplay immer wieder. Pause bis zum nächsten Entsperren."); return; }
        d.log("Etwas anderes ist vorn, Animation wartet" + (d.unlocked() ? "" : " (gesperrt)"));
        yieldTo(false, false);
        d.later(2000);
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
        long wait = (camera ? SAVE_MS : DARK_MS) - (now - darkAt); // die Kamera speichert vielleicht noch
        if (wait > 0) d.later(wait); else comeBack();
    }

    private void comeBack() {
        yielding = false;
        if (byUser && d.unlocked() && d.mayLight()) { // eben noch hinten bedient, und "Rückdisplay anlassen" ist gewünscht
            d.log("Rückdisplay wurde dunkel, Animation kommt zurück");
            launch(true);
            return;
        }
        owed = true;
        d.later(0);
    }

    /** Von selbst zurückholen: jetzt, wenn es vorn niemanden stört, sonst vormerken. */
    private void fetch(boolean wake) {
        if (asked) { launch(wake); return; }
        if (d.mainOn() && d.now() > freeUntil) {
            if (!owed) d.log("Vorgemerkt, um vorn nicht zu stören");
            owed = true;
            return;
        }
        if (lift()) return;
        if (!d.unlocked()) { owed = true; return; } // danach kommt onUnlock
        if (!d.lit() && darkTries >= 2) { owed = true; return; } // sonst Dauerstreit mit Xiaomi im Dunkeln
        launch(wake);
    }

    /** Nach vorn holen. Im Dunkeln mehrmals, denn Xiaomis Uhr kommt manchmal erst etwas später. */
    private boolean lift() {
        boolean lit = d.lit();
        if (!d.alive() || (lit ? lifts >= 2 : darkTries >= LIFTS) || raises.pull(d.now()) || !d.raise()) return false;
        if (lit) { lifts++; d.later(350); return true; } // dann nachsehen, notfalls neu öffnen
        if (++darkTries < LIFTS) d.later(900); else { owed = false; doubt = false; }
        return true;
    }

    private void launch(boolean wake) {
        if (!d.canLaunch()) { asked = false; owed = true; d.log("Zurückholen geht gerade nicht, die Erlaubnis dafür fehlt"); return; }
        long now = d.now();
        if (!asked && tooMany(now)) { owed = true; return; }
        launching = true; launchWake = wake; lastLaunch = now; lockedStart = !d.unlocked();
        if (!d.lit()) darkTries++;
        d.launch(wake, fails);
        d.later(LAUNCH_MS);
    }

    /** Notbremse, falls doch einmal etwas im Kreis läuft: höchstens sechs Starts pro Minute, dann fünf Minuten Ruhe. */
    private boolean tooMany(long now) {
        if (now < pauseUntil) return true;
        if (!starts.pull(now)) return false;
        pauseUntil = now + 300000;
        d.log("Zu viele Starts hintereinander, fünf Minuten Pause");
        return true;
    }

    /** Zählt mit und sagt true, wenn es in der letzten Minute schon zu oft war. */
    private static final class Brake {
        private final long[] at;
        int count;
        Brake(int max) { at = new long[max]; }
        boolean pull(long now) {
            int i = count % at.length;
            if (count >= at.length && now - at[i] < 60000) return true;
            at[i] = now;
            count++;
            return false;
        }
    }
}
