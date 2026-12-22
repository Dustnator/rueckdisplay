package de.rueckdisplay.app;

import java.util.*;

/** Spielt die Abläufe mit einem nachgebauten Rückdisplay durch. Mode A: mit Shizuku, B: ohne. */
public class BrainTest {
    static int bad = 0;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok      " : "FEHLER  ") + n); if (!ok) bad++; }

    /** Nachbau: Stapel auf dem Rückdisplay, Xiaomis Abdunkeln, Uhrzeit in Millisekunden. */
    static class Sim implements Brain.Device {
        long t = 1000, next = -1, litUntil = Long.MAX_VALUE; boolean on = true, unlocked = true, main = true, light = true, shizuku = true, overlay = true;
        boolean launchWorks = true, cameraWorks = true, keepOn = true, xiaomiGreedy = false, xiaomiKills = false, covered = false, lies = false;
        LinkedList<String> stack = new LinkedList<>(Arrays.asList("xiaomi"));
        boolean launcherCreated = true; // seit dem letzten Neustart von Xiaomis App
        int launches, wakes, cameraStops, cameraOpens; List<String> log = new ArrayList<>();
        final Brain b = new Brain(this);
        final PriorityQueue<Object[]> q = new PriorityQueue<>((x, y) -> Long.compare((Long) x[0], (Long) y[0]));
        void at(long ms, Runnable r) { q.add(new Object[]{t + ms, r}); }
        public long now() { return t; }
        public boolean lit() { return on && !lies; }
        public boolean unlocked() { return unlocked; }
        public boolean shown() { return on && "own".equals(stack.peek()); }
        public boolean alive() { return stack.contains("own"); }
        public boolean canLaunch() { return shizuku || overlay; }
        public boolean mayLight() { return light && main; }
        public void later(long ms) { next = t + ms; }
        public void log(String s) { log.add(s); }
        void front(String who) { boolean was = shown(); stack.remove(who); stack.push(who); if (was && !shown()) b.onHidden(); if (!was && shown()) b.onShown(); touch(); }
        void drop(String who) { boolean was = shown(); if (!stack.remove(who)) return; if (was) b.onHidden(); if (!was && shown()) b.onShown(); touch(); }
        /** Xiaomis Zeitlimit: 10 s nach der letzten Berührung dunkel, außer unser Fenster hält es an. */
        void touch() { litUntil = shown() && keepOn ? Long.MAX_VALUE : t + 10000; }
        void setOn(boolean v) {
            if (on == v) return;
            boolean was = shown(); on = v;
            if (!v && launcherCreated) { stack.remove("camera"); if ("own".equals(stack.peek())) stack.remove("own"); stack.remove("xiaomi"); stack.push("xiaomi"); }
            if (was) b.onHidden(); if (!was && shown()) b.onShown();
            b.onLitChanged(); if (v) touch();
        }
        public void launch(final boolean wake, int attempt) {
            launches++;
            at(400, () -> {
                if (!launchWorks || !unlocked) return;
                stack.remove("own"); stack.push("own"); b.onCreated(); if (on) b.onShown(); touch();
                if (wake) at(150, () -> { wakes++; if (!covered) setOn(true); });
                if (shizuku) at(500, () -> { if (stack.remove("xiaomi")) launcherCreated = false; });
                if (xiaomiGreedy) at(1500, () -> front("xiaomi"));
                if (xiaomiKills) at(1500, () -> { drop("own"); b.onHidden(); });
            });
        }
        public void openCamera() { cameraOpens++; at(600, () -> { if (cameraWorks) front("camera"); else b.openFailed(); }); }
        public void closeCamera(Runnable then) { cameraStops++; at(200, () -> { stack.remove("camera"); then.run(); }); }
        public void openXiaomi() { at(500, () -> { launcherCreated = true; front("xiaomi"); }); }
        public void front(final Brain.Front f) {
            if (!shizuku) { f.is(Brain.UNKNOWN); return; }
            at(100, () -> { String s = stack.peek(); f.is(s == null ? Brain.UNKNOWN : s.equals("own") ? Brain.OWN : s.equals("xiaomi") ? Brain.XIAOMI : Brain.APP); });
        }
        void run(long ms) {
            long end = t + ms;
            while (true) {
                long e = q.isEmpty() ? Long.MAX_VALUE : (Long) q.peek()[0], n = next < 0 ? Long.MAX_VALUE : next, dim = on ? litUntil : Long.MAX_VALUE;
                long m = Math.min(Math.min(e, n), dim);
                if (m > end) { t = end; return; }
                t = Math.max(t, m);
                if (m == e) ((Runnable) q.poll()[1]).run();
                else if (m == n) { next = -1; b.tick(); }
                else setOn(false);
            }
        }
        /** Home auf dem Hauptdisplay: Xiaomi holt seine Uhr nach vorn, falls deren Starter existiert. */
        void home() { b.onHome(); if (launcherCreated && !"camera".equals(stack.peek())) at(200, () -> front("xiaomi")); }
        void lock() { unlocked = false; main = false; setOn(false); }
        void unlock() { unlocked = true; main = true; b.onUnlock(); }
        String top() { return stack.peek(); }
    }
    static Sim ready(boolean shizuku) { Sim s = new Sim(); s.shizuku = shizuku; s.b.start(); s.run(5000); return s; }

    public static void main(String[] a) {
        for (boolean sh : new boolean[]{true, false}) {
            String m = sh ? "[Shizuku] " : "[ohne]    ";
            Sim s = ready(sh);
            check(m + "Start zeigt Animation", s.shown() && s.launches == 1);
            s.run(600000); check(m + "bleibt 10 Minuten ungestört", s.shown() && s.launches == 1);

            s = ready(sh); s.b.swipe(Rules.SIDE, true); s.run(4000);
            check(m + "Wischen links öffnet Kamera", s.top().equals("camera") && s.on);
            for (int i = 0; i < 10; i++) { s.touch(); s.run(5000); }
            check(m + "Kamera bleibt 50 s offen, solange benutzt", s.top().equals("camera") && s.launches == 1);
            s.drop("camera"); s.run(3000);
            check(m + "Kamera zu: Animation wieder da", s.shown());

            s = ready(sh); s.b.swipe(Rules.SIDE, true); s.run(3000); s.run(20000);
            check(m + "Kamera vergessen: wird dunkel, Kamera zu, Animation zurück und an", s.shown() && !s.stack.contains("camera") && s.wakes == 2);

            s = ready(sh); s.b.swipe(Rules.OTHER, true); s.run(3000);
            check(m + "Wischen hoch zeigt Xiaomi", s.top().equals("xiaomi") && s.on);
            for (int i = 0; i < 24; i++) { s.touch(); s.run(5000); }
            check(m + "Xiaomi bleibt 2 Minuten, solange benutzt", s.top().equals("xiaomi") && s.launches == 1);
            s.run(16000);
            check(m + "danach kommt Animation von selbst zurück und ist an", s.shown());
            s.run(120000); check(m + "und bleibt dann ohne weiteres Hin und Her", s.shown() && s.launches == 2);

            s = ready(sh); s.launcherCreated = true; s.front("xiaomi"); s.run(6000);
            check(m + "Xiaomi drängt sich vor (Anruf, Leiste unten): bleibt stehen", s.top().equals("xiaomi"));
            s.run(12000); check(m + "und Animation kommt nach dem Abdunkeln zurück", s.shown());

            s = ready(sh); s.launcherCreated = true; s.home(); s.run(2500);
            check(m + "Home auf dem Hauptdisplay: Animation gleich wieder da", s.shown());

            s = ready(sh); s.b.swipe(Rules.OTHER, true); s.run(2000); s.lock(); s.run(30000);
            check(m + "Gesperrt: kein Startversuch", s.launches == 1);
            s.unlock(); s.run(4000); s.setOn(true); s.run(2000);
            check(m + "Entsperrt: Animation wieder da", s.shown());

            s = ready(sh); s.b.swipe(Rules.SIDE, true); s.run(3000); s.b.onUnlock(); s.run(3000);
            if (sh) check(m + "Entsperren schließt offene Kamera nicht", s.top().equals("camera"));

            s = ready(sh); s.cameraWorks = false; s.b.swipe(Rules.SIDE, true); s.run(8000);
            check(m + "Kamera geht nicht auf: Animation bleibt", s.shown() && s.launches == 1 && !s.b.yielding());

            s = new Sim(); s.shizuku = sh; s.launchWorks = false; s.b.start(); s.run(120000);
            check(m + "Start klappt nie: nach 4 Versuchen Schluss", s.launches == 4);

            s = ready(sh); s.xiaomiGreedy = true; s.b.start(); s.run(600000);
            check(m + "Dauerstreit mit Xiaomi endet (Starts " + s.launches + ")", s.launches <= 8);

            s = ready(sh); s.xiaomiKills = true; s.b.start(); s.run(600000);
            check(m + "Xiaomi schließt das Fenster ständig: endet auch (Starts " + s.launches + ")", s.launches <= 12);

            s = ready(sh); s.covered = true; s.b.swipe(Rules.OTHER, true); s.run(2000); s.setOn(false); s.run(300000);
            check(m + "Liegt auf dem Rücken: kein Dauer-Aufwecken (" + s.wakes + ")", s.wakes <= 2);

            s = ready(sh); s.light = false; s.keepOn = false; s.touch(); s.run(15000); int l = s.launches; s.run(60000);
            check(m + "Abdunkeln ohne 'anlassen' löst keine Schleife aus", s.launches <= l + 1 && s.wakes == 1);
            s.setOn(true); s.run(2500); check(m + "und nach dem Antippen ist die Animation da", s.shown());
        }
        Sim z = ready(true); z.lies = true; z.b.swipe(Rules.SIDE, true); z.run(3000);
        for (int i = 0; i < 20; i++) { z.touch(); z.run(5000); }
        check("Falsche Dunkel-Meldung: Kamera wird nie geschlossen", z.cameraStops == 0 && z.top().equals("camera"));
        z = ready(true); z.b.swipe(Rules.SIDE, true); z.run(300); z.b.swipe(Rules.SIDE, true); z.run(4000); int c = z.cameraOpens;
        check("Doppelt gewischt öffnet die Kamera nur einmal", c == 1);
        Sim s = ready(false); s.overlay = false; s.b.swipe(Rules.OTHER, true); s.run(60000);
        check("[ohne]    ohne Erlaubnis: kein Startversuch, Hinweis im Protokoll", s.launches == 1 && s.log.toString().contains("Erlaubnis"));

        // Gesten: Werte aus Messungen am 976x596-Display
        check("Geste links", Rules.swipe(850, 300, 500, 330, 250, 976, 596) == Rules.SIDE);
        check("Geste links kurz vor dem Rand", Rules.swipe(907, 250, 610, 270, 180, 976, 596) == Rules.SIDE);
        check("Geste hoch", Rules.swipe(480, 480, 470, 200, 250, 976, 596) == Rules.OTHER);
        check("Geste runter", Rules.swipe(480, 60, 500, 400, 250, 976, 596) == Rules.OTHER);
        check("Geste rechts", Rules.swipe(300, 300, 700, 310, 250, 976, 596) == Rules.SIDE);
        check("Tippen ist keine Geste", Rules.swipe(480, 300, 486, 304, 90, 976, 596) == Rules.NONE);
        check("Langsames Ziehen ist keine Geste", Rules.swipe(850, 300, 300, 300, 1500, 976, 596) == Rules.NONE);
        check("Schräg ist keine Geste", Rules.swipe(300, 100, 500, 250, 200, 976, 596) == Rules.NONE);

        String out = "RootTask id=1 bounds=[0,0][1208,2624] displayId=0 userId=0\n configuration={1.0 ?mcc0mnc de_DE displayId=1 x}\n"
            + "  taskId=2: com.miui.home/com.miui.home.launcher.Launcher bounds=[0,0][1208,2624] userId=0 visible=true topActivity=ComponentInfo{com.miui.home/x}\n\n"
            + "RootTask id=40 bounds=[0,0][976,596] displayId=1 userId=0\n configuration={1.0}\n"
            + "  taskId=41: com.android.camera/com.android.camera.Camera bounds=[0,0][976,596] userId=0 visible=true topActivity=ComponentInfo{y}\n\n"
            + "RootTask id=30 bounds=[0,0][976,596] displayId=1 userId=0\n configuration={1.0}\n"
            + "  taskId=31: com.xiaomi.subscreencenter/com.xiaomi.subscreencenter.SubScreenLauncher bounds=[0,0][976,596] userId=0 visible=false\n";
        check("Liste: vorn auf Display 1", Rules.front(out, 1).equals("com.android.camera/com.android.camera.Camera"));
        check("Liste: vorn auf Display 0", Rules.pkg(Rules.front(out, 0)).equals("com.miui.home"));
        check("Liste: Xiaomis Starter gefunden", Rules.find(out, 1, "com.xiaomi.subscreencenter", "launcher").endsWith(".SubScreenLauncher"));
        check("Liste: nichts auf Display 7", Rules.front(out, 7).equals(""));
        check("Nur saubere Namen in Befehlen", Rules.safe("com.a/.B$C") && !Rules.safe("a/b;reboot") && !Rules.safe("a/b c"));
        System.out.println(bad == 0 ? "ALLES OK" : bad + " FEHLER");
        System.exit(bad == 0 ? 0 : 1);
    }
}
