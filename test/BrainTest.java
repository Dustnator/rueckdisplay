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
        boolean lockedOk = true;        // lässt HyperOS das Fenster auch gesperrt zu?
        boolean raiseWorks = true, raiseLocked = true; int raises; long claimAfter = 0; // so lange nach dem Abdunkeln kommt Xiaomis Uhr nach vorn
        long litSince = -100000, unlockedAt = -100000; int disturbed, burst, most; long lastStart = -100000;
        int launches, wakes, cameraStops, cameraOpens; List<String> log = new ArrayList<>();
        final Brain b = new Brain(this);
        final PriorityQueue<Object[]> q = new PriorityQueue<>((x, y) -> Long.compare((Long) x[0], (Long) y[0]));
        void at(long ms, Runnable r) { q.add(new Object[]{t + ms, r}); }
        Random slow; long slowest; // antworten Shizuku und Android träge?
        private long takes(long usual) { return slow == null ? usual : 20 + (long) (slow.nextDouble() * slowest); }
        public long now() { return t; }
        public boolean lit() { return on && !lies; }
        public boolean unlocked() { return unlocked; }
        public boolean shown() { return on && "own".equals(stack.peek()); }
        public boolean alive() { return stack.contains("own"); }
        public boolean canLaunch() { return shizuku || overlay; }
        public boolean mainOn() { return main; }
        public boolean mayLight() { return light && main; }
        public void later(long ms) { next = t + ms; }
        public void log(String s) { log.add(s); }
        void front(String who) { boolean was = shown(); stack.remove(who); stack.push(who); if (was && !shown()) b.onHidden(); if (!was && shown()) b.onShown(); touch(); }
        void drop(String who) { boolean was = shown(); if (!stack.remove(who)) return; if (was) b.onHidden(); if (!was && shown()) b.onShown(); touch(); }
        /** Xiaomis Zeitlimit: 10 s nach der letzten Berührung dunkel, außer unser Fenster hält es an. */
        void touch() { litUntil = shown() && keepOn ? Long.MAX_VALUE : t + 10000; }
        void setOn(boolean v) {
            if (on == v) return;
            boolean was = shown(); on = v; if (v) litSince = t;
            if (!v && launcherCreated) { if (claimAfter == 0) claim(); else at(claimAfter, () -> { if (!on && launcherCreated) claim(); }); }
            if (was) b.onHidden(); if (!was && shown()) b.onShown();
            b.onLitChanged(); if (v) touch();
        }
        private void claim() { stack.remove("camera"); stack.remove("xiaomi"); stack.push("xiaomi"); }
        public boolean shell() { return shizuku; }
        public boolean raise() {
            if (shizuku || !stack.contains("own")) return false;
            raises++;
            if (!"own".equals(stack.peek()) || !on) disturb(); // schon vorn und an: Da ändert sich nichts
            at(takes(60), () -> { if (!raiseWorks || (!unlocked && !raiseLocked) || !stack.contains("own")) return; boolean was = shown(); stack.remove("own"); stack.push("own"); if (!was) { b.onShown(); if (!on) at(120, b::onHidden); } });
            return true;
        }
        private void disturb() { if (main && !byHand && t - unlockedAt > 600 && !(on && t - litSince < 3000) && t - touchAt > 6000) disturbed++; } // vorn tippt vielleicht gerade jemand
        long touchAt = -100000;
        /** Doppelt getippt: Der Finger ist noch hinten, vorn tippt also niemand. */
        void tapOff() { touchAt = t; b.onTouched(); run(120); setOn(false); }
        public void launch(final boolean wake, int attempt) {
            launches++;
            disturb();
            burst = t - lastStart < 5000 ? burst + 1 : 1; lastStart = t; most = Math.max(most, burst);
            at(400, () -> {
                if (!launchWorks || (!unlocked && !lockedOk)) return;
                stack.remove("own"); stack.push("own"); b.onCreated(); b.onShown(); if (!on) at(120, b::onHidden); touch();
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
            at(takes(100), () -> { String s = stack.peek(); f.is(s == null ? Brain.UNKNOWN : s.equals("own") ? Brain.OWN : s.equals("xiaomi") ? Brain.XIAOMI : Brain.APP); });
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
        boolean byHand; // "Auf Rückdisplay zeigen" getippt
        void begin() { byHand = true; b.start(); run(5000); byHand = false; }
        void lock() { unlocked = false; main = false; setOn(false); b.onMainChanged(false); }
        void unlock() { main = true; b.onMainChanged(true); unlocked = true; unlockedAt = t; b.onUnlock(); }
        String top() { return stack.peek(); }
    }
    static Sim ready(boolean shizuku) { Sim s = new Sim(); s.shizuku = shizuku; s.begin(); return s; }

    /** Wie auf dem Handy üblich: Das Rückdisplay darf dunkel werden ("Rückdisplay anlassen" ist aus). */
    static Sim calm(boolean shizuku) { Sim s = new Sim(); s.shizuku = shizuku; s.keepOn = false; s.light = false; s.begin(); return s; }

    /** Shizuku oder Android antworten träge, währenddessen wird weiter getippt: Kein Ereignis darf verloren gehen. */
    static void slow(boolean sh, long slowest) {
        int there = 0, disturbed = 0, n = 3000;
        for (int seed = 0; seed < n; seed++) {
            Sim s = new Sim(); s.shizuku = sh; s.keepOn = s.light = false; s.lockedOk = sh && seed % 3 != 0; s.claimAfter = seed % 2 == 0 ? 0 : 700; s.slow = new Random(seed); s.slowest = slowest; s.begin();
            Random r = new Random(seed * 31L);
            for (int i = 0; i < 25; i++) {
                switch (r.nextInt(10)) {
                    case 0: s.lock(); break;
                    case 1: case 2: if (!s.unlocked) s.unlock(); break;
                    case 3: if (s.main) s.home(); break;
                    case 4: case 5: if (s.on) s.tapOff(); break;
                    case 6: case 7: s.setOn(true); break;
                    case 8: if (s.on) s.b.swipe(Rules.OTHER, true); break;
                    default: if (s.on) s.touch();
                }
                s.run(r.nextInt(r.nextInt(4) == 0 ? 20000 : 1500));
            }
            if (!s.unlocked) s.unlock(); s.run(3000); if (sh) { s.main = false; s.b.onMainChanged(false); } if (s.on) s.tapOff(); s.run(12000 + 4 * slowest);
            s.setOn(true); s.run(1500 + slowest); if (s.shown()) there++; disturbed += s.disturbed;
        }
        check((sh ? "[Shizuku] " : "[ohne]    ") + "Antworten dauern bis " + slowest + " ms: Animation trotzdem immer da, vorn nie gestört (" + there + " von " + n + ")", there == n && disturbed == 0);
    }

    /** Zufällige Bedienung: Vorn darf nie etwas stören, und nichts darf im Kreis laufen. */
    static void chance(boolean keepOn) {
        int disturbed = 0, most = 0, looks = 0, there = 0;
        for (int seed = 0; seed < 600; seed++) {
            Random r = new Random(seed); Sim s = calm(seed % 2 == 0); s.keepOn = s.light = keepOn; s.lockedOk = seed % 3 != 0; s.xiaomiGreedy = seed % 17 == 0; s.xiaomiKills = seed % 19 == 0; s.overlay = seed % 23 != 0;
            List<Long> starts = new ArrayList<>(); int before = s.launches;
            for (int i = 0; i < 120; i++) {
                switch (r.nextInt(11)) {
                    case 0: s.lock(); break;
                    case 1: case 2: if (!s.unlocked) s.unlock(); break;
                    case 3: case 4: if (s.main) s.home(); break;
                    case 5: s.setOn(false); break;
                    case 6: case 7: s.setOn(true); break;
                    case 8: if (s.on) s.b.swipe(r.nextBoolean() ? Rules.SIDE : Rules.OTHER, true); break;
                    case 9: if (s.on) s.touch(); break;
                    default: if (r.nextInt(6) == 0) { s.launcherCreated = true; s.front(r.nextBoolean() ? "xiaomi" : "app"); } else if (r.nextInt(8) == 0) s.launchWorks = !s.launchWorks;
                }
                for (int ms = r.nextInt(r.nextInt(5) == 0 ? 60000 : 4000); ms > 0; ms -= 200) { s.run(Math.min(200, ms)); while (before < s.launches) { starts.add(s.t); before++; } }
            }
            for (int i = 0; i < starts.size(); i++) { int n = 0; for (int k = i; k < starts.size() && starts.get(k) - starts.get(i) < 59000; k++) n++; most = Math.max(most, n); }
            disturbed += s.disturbed;
            // Zum Schluss Ruhe und ein ganz normaler Tag: zweimal entsperrt und weggelegt, dann hinten geschaut
            s.launchWorks = true; s.overlay = true; if (s.xiaomiGreedy || s.xiaomiKills) continue;
            s.lock(); s.run(400000); for (int i = 0; i < 2; i++) { s.unlock(); s.run(20000); s.lock(); s.run(5000); } s.setOn(true); s.run(2000); looks++; if (s.shown()) there++;
        }
        if (keepOn) System.out.println("        Zufallsprobe mit \"Rückdisplay anlassen\": " + disturbed + " Störungen bei 72000 Ereignissen");
        else check("Zufallsprobe, 72000 Ereignisse: vorn nie gestört (" + disturbed + ")", disturbed == 0);
        check("  nie mehr als 6 Starts pro Minute (" + most + ")", most <= Brain.MAX_STARTS);
        check("  und danach ist die Animation immer wieder da (" + there + " von " + looks + ")", there == looks);
    }

    public static void main(String[] a) {
        chance(false);
        chance(true);
        for (long ms : new long[]{300, 1000, 6000}) { slow(true, ms); slow(false, ms); }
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
            s.run(12000); s.setOn(true); s.run(1500); check(m + "und beim nächsten Blick ist die Animation wieder da", s.shown());

            s = calm(sh); s.launcherCreated = true; s.home(); s.run(15000);
            check(m + "Home auf dem Hauptdisplay: hinten öffnet sich nichts, solange vorn jemand tippt", s.launches == 1 && s.disturbed == 0);
            s.setOn(false); s.setOn(true); s.run(1500); check(m + "und beim Blick nach hinten ist die Animation da", s.shown() && s.disturbed == 0);

            for (boolean ok : new boolean[]{true, false}) {
                String l = ok ? "" : " (HyperOS lässt gesperrt nichts zu)";
                s = calm(sh); s.lockedOk = ok; s.b.swipe(Rules.OTHER, true); s.run(2000); s.lock(); s.run(30000);
                check(m + "Gesperrt: höchstens ein Versuch" + l, s.launches <= 2);
                for (int i = 0; i < 5; i++) { s.unlock(); s.run(4000); s.lock(); s.run(4000); }
                s.setOn(true); s.run(2000); check(m + "Danach entsperrt und wieder gesperrt: Animation da" + l, s.shown() && s.disturbed == 0);
                s = calm(sh); s.lockedOk = ok; s.b.swipe(Rules.OTHER, true); s.run(2000); s.lock(); s.run(30000); s.unlock(); s.run(4000); s.setOn(true); s.run(2000);
                check(m + "Entsperrt: Animation wieder da" + l, s.shown() && s.disturbed == 0);
            }

            // Protokoll vom 23.12.2026: ohne Shizuku öffnete sich das Fenster im Dunkeln jede Sekunde neu, vorn ging die Tastatur nicht mehr
            s = calm(sh); s.setOn(false); s.run(600000); check(m + "Hinten dunkel, vorn 10 Minuten getippt: kein einziger Start", s.launches == 1);
            for (int i = 0; i < 20; i++) { s.lock(); s.run(20000); s.unlock(); s.run(20000); s.home(); s.run(20000); }
            check(m + "20-mal entsperrt, getippt, Home: vorn nie gestört (Starts " + s.launches + ")", s.disturbed == 0 && s.launches <= 41 && s.most <= 1);
            s.lock(); s.run(3000); s.setOn(true); s.run(1500); check(m + "Handy weggelegt: Animation ist hinten da", s.shown());
            s = calm(sh); s.setOn(false); s.run(2000); s.launcherCreated = true; s.home(); s.run(3000); boolean over = s.top().equals("xiaomi"); s.lock(); s.run(3000); s.setOn(true);
            check(m + "Xiaomis Uhr nach Home im Dunkeln: beim Weglegen verdrängt, beim Hinsehen sofort da", over && s.shown() && s.disturbed == 0);
            s = calm(sh); s.setOn(false); s.launchWorks = false; s.begin(); s.run(20000); check(m + "Von Hand gestartet, hinten dunkel, geht nicht auf: 4 Versuche, dann Schluss", s.launches == 5);
            s = calm(sh); s.launchWorks = false; s.drop("own"); for (int i = 0; i < 20; i++) { s.lock(); s.run(20000); s.unlock(); s.run(40000); }
            check(m + "Fenster geht gar nicht auf: vorn trotzdem nie gestört", s.disturbed == 0 && s.most <= 2);
            s = new Sim(); s.shizuku = sh; s.keepOn = false; s.light = false; s.setOn(false); s.b.arrive(); s.run(60000); check(m + "Nach einem Neustart: wartet, solange vorn jemand tippt", s.launches == 0);
            s.lock(); s.run(3000); if (!sh) { s.unlock(); s.run(3000); s.lock(); s.run(3000); } // ohne Shizuku lässt HyperOS gesperrt keinen Start zu
            s.setOn(true); s.run(1500); check(m + (sh ? "und ist nach dem Weglegen da" : "und ist nach dem nächsten Entsperren da"), s.shown() && s.launches == 1);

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
        // Ohne Shizuku: Xiaomis Uhr legt sich bei jedem Abdunkeln darüber, neu öffnen geht gesperrt nicht
        for (long claim : new long[]{0, 700}) {
            String m = "[ohne]    Uhr kommt nach " + claim + " ms: ";
            Sim o = calm(false); o.lockedOk = false; o.claimAfter = claim; o.run(12000); o.lock(); int at = 0;
            for (int i = 0; i < 20; i++) { o.run(30000); o.setOn(true); if (o.shown()) at++; o.run(15000); }
            check(m + "gesperrt 20-mal hingeschaut, Animation sofort da (" + at + ")", at == 20 && o.launches == 1);
            o = calm(false); o.lockedOk = false; o.claimAfter = claim; at = 0;
            for (int i = 0; i < 20; i++) { o.run(1500); o.tapOff(); o.run(700 + i * 60); o.setOn(true); o.run(100); if (o.shown()) at++; }
            check(m + "entsperrt schnell aus und an getippt, nach 0,1 s da (" + at + ")", at == 20 && o.launches == 1);
            o = calm(false); o.lockedOk = false; o.claimAfter = claim; at = 0;
            for (int i = 0; i < 20; i++) { o.run(12000); o.home(); o.run(20000); o.setOn(true); o.run(100); if (o.shown()) at++; }
            check(m + "vorn getippt und nach hinten geschaut, nach 0,1 s da, vorn nie gestört (" + at + ")", at == 20 && o.disturbed == 0);
        }
        Sim h = calm(false); h.lockedOk = h.raiseLocked = false; h.run(12000); h.lock(); h.run(600000); for (int i = 0; i < 5; i++) { h.setOn(true); h.run(30000); }
        check("[ohne]    Nach vorn holen geht gesperrt nicht: keine Dauerversuche (" + h.raises + ")", h.raises <= 25 && h.launches == 1); h.unlock(); h.run(3000); h.setOn(true); h.run(1000); check("[ohne]    und nach dem Entsperren ist sie wieder da", h.shown() && h.disturbed == 0);
        h = calm(false); h.raiseWorks = false; h.run(12000); h.setOn(true); h.run(1800); check("[ohne]    Nach vorn holen geht gar nicht: neu öffnen", h.shown() && h.launches == 2 && h.disturbed == 0);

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
