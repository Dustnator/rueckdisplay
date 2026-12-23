package de.rueckdisplay.app;

/**
 * Entscheidet, was unser Fenster zeigt, wenn das Rückdisplay abdunkelt: Animation anhalten, schwarzer Grund,
 * graue Uhr, die jede Minute stimmt. Ganz aus heißt: nichts mehr zu tun. Ohne Android, damit testbar.
 */
final class Dimmer {
    static final int OFF = 1, ON = 2, DOZE = 3, DOZE_SUSPEND = 4; // wie in android.view.Display
    interface Screen {
        void dim(boolean on);
        void push();              // neues Bild auf das gedimmte Display bringen
        void redraw();            // Display nimmt gerade Bilder an: noch einmal zeichnen
        void alarm(boolean on);   // jede Minute wecken
        void log(String s);
    }

    private final Screen v;
    private int state = ON, odd;
    private boolean started, dim;
    private boolean blind; // meldet "gedimmt", obwohl es berührt wird: dann nie mehr danach richten

    Dimmer(Screen v) { this.v = v; }

    boolean dim() { return dim; }

    void changed(int s) {
        if (s == state) return;
        int before = state;
        state = s;
        if (s == ON) odd = 0;
        boolean now = !blind && (s == OFF || s == DOZE || s == DOZE_SUSPEND);
        if (s == OFF || now != dim) v.log(s == OFF ? "Rückdisplay aus" : now ? "Rückdisplay gedimmt" : "Rückdisplay an");
        if (now != dim) {
            dim = now;
            v.dim(now);
            if (now && s != OFF) v.push();
        } else if (now && before == OFF) v.push();
        else if (now && s == DOZE) v.redraw(); // im Tiefschlaf Gezeichnetes kommt nie an
        alarm();
    }

    void started(boolean on) {
        started = on;
        if (on && dim && state != OFF) v.push();
        alarm();
    }

    /**
     * Ein gedimmtes Rückdisplay nimmt keine Berührungen an. Kommt doch eine, ist die Meldung zu spät dran
     * oder falsch: Animation zeigen. Beim zweiten Mal ohne echtes Einschalten dazwischen nie mehr dimmen.
     */
    void touched(int s) {
        changed(s);
        if (!dim) return;
        if (++odd >= 2) blind = true;
        dim = false;
        v.log("Berührt, obwohl gedimmt gemeldet");
        v.dim(false);
        alarm();
    }

    void minute() {
        fresh();
        alarm();
    }

    /** Neuer Titel oder Hinweis: ein neues Bild, falls gerade gedimmt. */
    void fresh() { if (started && dim && state != OFF) v.push(); }

    private void alarm() { v.alarm(started && dim && state != OFF); }
}
