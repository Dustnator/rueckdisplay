package de.rueckdisplay.app;

import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.Surface;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

/** Führt aus, was Brain entscheidet: Fenster nach hinten bringen, Kamera oder Xiaomis Anzeige öffnen. */
public class KeeperService extends Service implements DisplayManager.DisplayListener, Brain.Device {
    static final String STOP = "stop", XIAOMI_SCREEN = "xiaomi", BOOT = "boot";
    private static final String XIAOMI = "com.xiaomi.subscreencenter", XIAOMI_OLD = "com.xiaomi.mirror", CAMERA = "com.android.camera";
    static KeeperService instance;
    static String token;
    private final Brain brain = new Brain(this);
    private boolean stopping, wakeWanted, wasLit, wasMain;
    private boolean misplaced; // ohne Shizuku landete das Fenster auf dem Hauptdisplay: nicht von selbst noch einmal probieren
    private long litAt; // hinten eingeschaltet, Animation noch nicht gesehen
    private final Runnable missing = new Runnable() { public void run() {
        if (litAt != 0 && !stopping) App.log("Hinten an, aber Xiaomis Anzeige ist vorn" + (unlocked() ? "" : " (gesperrt)"));
        litAt = 0;
    }};
    private final Runnable tick = new Runnable() { public void run() { if (!stopping) brain.tick(); }};
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) { brain.onUnlock(); return; }
            String why = i.getStringExtra("reason");
            if ("homekey".equals(why) || "fs_gesture".equals(why) || "recentapps".equals(why)) brain.onHome();
        }
    };

    static boolean running() { return instance != null; }

    /** Auswahl oder Einstellung geändert: Ist das Fenster hinten zu sehen, reicht ein Überblenden. */
    static boolean refreshed() {
        RearActivity a = RearActivity.current;
        if (instance == null || a == null || !a.started || !a.onRear()) return false;
        a.reload();
        return true;
    }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        try { startForeground(1, note()); }
        catch (Throwable t) { App.log("Dienst darf gerade nicht starten: " + t); stopSelf(); }
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).registerDisplayListener(this, App.MAIN);
        wasMain = mainOn();
        wasLit = lit();
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        registerReceiver(receiver, f);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        if (STOP.equals(a)) { App.prefs(this).edit().putBoolean("on", false).apply(); shutdown(); return START_NOT_STICKY; }
        App.prefs(this).edit().putBoolean("on", true).apply();
        if (XIAOMI_SCREEN.equals(a)) brain.swipe(Rules.OTHER, false);
        else if (i == null) { App.log("Vom System neu gestartet"); brain.arrive(); } // kein Knopfdruck, also vorn nicht stören
        else if (BOOT.equals(a)) App.MAIN.postDelayed(new Runnable() { public void run() { // Xiaomis Anzeige erst fertig starten lassen
            if (!stopping && !shown()) { App.log("Start nach Neustart oder Update"); brain.arrive(); }
        }}, 9000);
        else { misplaced = false; brain.start(); }
        return App.auto(this) ? START_STICKY : START_NOT_STICKY;
    }

    /** Sprache gewechselt: Die laufende Mitteilung bekommt den neuen Text. */
    static void relabel() {
        if (instance == null) return;
        try { ((NotificationManager) instance.getSystemService(NOTIFICATION_SERVICE)).notify(1, instance.note()); }
        catch (Throwable t) { App.log("Mitteilung: " + t); }
    }

    private Notification note() {
        try { // Kanal-Klassen gibt es erst ab Android 8, daher per Reflection
            Class<?> ch = Class.forName("android.app.NotificationChannel");
            Object channel = ch.getConstructor(String.class, CharSequence.class, int.class).newInstance("run", Lang.of("Rückdisplay aktiv", "Rear display active"), 2);
            NotificationManager.class.getMethod("createNotificationChannel", ch).invoke(getSystemService(NOTIFICATION_SERVICE), channel);
            Notification.Builder b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(this, "run");
            int f = PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000; // FLAG_IMMUTABLE
            return b.setSmallIcon(R.drawable.ic_note).setContentTitle(Lang.of("Rückdisplay ist aktiv", "Rückdisplay is active")).setOngoing(true)
                    .setContentText(Lang.of("Hinten lange drücken: Hauptscreen wählen", "Long press on the back: choose a scene"))
                    .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), f))
                    .addAction(action(Lang.of("Xiaomi-Anzeige", "Xiaomi's screen"), XIAOMI_SCREEN, 2, f))
                    .addAction(action(Lang.of("Stoppen", "Stop"), STOP, 1, f))
                    .build();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private Notification.Action action(String label, String what, int code, int flags) {
        return new Notification.Action.Builder(R.drawable.ic_note, label,
                PendingIntent.getService(this, code, new Intent(this, KeeperService.class).setAction(what), flags)).build();
    }

    // Ereignisse vom Fenster auf dem Rückdisplay

    static void swiped(int s) {
        if (instance == null) return;
        App.log(s == Rules.SIDE ? "Gewischt: Kamera" : "Gewischt: Xiaomi-Anzeige");
        instance.brain.swipe(s, true);
    }
    static void onHidden() { if (instance != null && !instance.stopping) instance.brain.onHidden(); }
    static void onShownOnRear() {
        KeeperService s = instance;
        if (s == null) return;
        s.brain.onShown();
        s.seen();
    }
    static void onTouched() { if (instance != null) instance.brain.onTouched(); }

    /** Fürs Protokoll: Wie schnell ist nach dem Einschalten die Animation zu sehen? */
    private void seen() {
        if (litAt == 0 || !shown() || !lit()) return;
        App.log("Hinten an, Animation nach " + (now() - litAt) + " ms" + (unlocked() ? "" : " (gesperrt)"));
        litAt = 0;
        App.MAIN.removeCallbacks(missing);
    }

    /** false: Von hier kommt das Fenster nicht weiter und soll sich schließen. Unsichtbar würde es vorn alles blockieren. */
    static boolean onOpenedOnMain(int task) {
        KeeperService s = instance;
        Display rear = s == null ? null : App.rear(s);
        if (rear == null) return false;
        if (!Shell.ready()) { s.misplaced = true; s.brain.onMisplaced(); return false; }
        Shell.run("Verschieben nach hinten", "am display move-stack " + task + " " + rear.getDisplayId());
        return true;
    }

    static void onCreatedOnRear(final int id) {
        final KeeperService s = instance;
        if (s == null) return;
        App.log("Läuft auf Display " + id);
        s.brain.onCreated();
        if (!Shell.ready()) return;
        if (s.wakeWanted) s.light(id);
        // Liegt Xiaomis Starter darunter, holt er sich das Display bei jedem Abdunkeln zurück.
        // Einmal neu starten: Xiaomis App läuft dann weiter, aber ohne diesen Starter.
        Shell.run("am stack list", new Shell.Result() { public void done(boolean ok, String out) {
            if (s.stopping || s.brain.yielding() || RearActivity.current == null) return;
            String launcher = Rules.find(out, id, XIAOMI, "launcher");
            if (Rules.safe(launcher)) App.prefs(s).edit().putString("launcher", launcher).apply();
            if (!Rules.pkg(Rules.front(out, id)).equals(s.getPackageName()) || Rules.find(out, id, XIAOMI, null).isEmpty()) return;
            Shell.run("Xiaomi-Rückdisplay neu starten", "am force-stop " + XIAOMI);
            // Das dunkelt das Rückdisplay manchmal kurz ab, dann noch einmal einschalten.
            if (s.wakeWanted) App.MAIN.postDelayed(new Runnable() { public void run() {
                if (!s.stopping && !s.lit() && !s.brain.yielding() && RearActivity.current != null) s.light(id);
            }}, 1800);
        }});
    }

    /** Anruf: Rückdisplay einschalten, falls es dunkel ist. Das Hauptdisplay geht erst einen Moment nach der Mitteilung an. */
    static void ringing() {
        final KeeperService s = instance;
        if (s == null || !Shell.ready()) return;
        App.MAIN.postDelayed(new Runnable() { public void run() {
            Display rear = App.rear(s);
            if (rear != null && !s.stopping && !s.lit() && s.alive()) s.light(rear.getDisplayId());
        }}, 1200);
    }

    private void light(int id) { if (upright()) Shell.run("Rückdisplay einschalten", "input -d " + id + " keyevent KEYCODE_WAKEUP"); }

    // Brain.Device

    @Override public long now() { return SystemClock.elapsedRealtime(); }
    @Override public boolean lit() { Display r = App.rear(this); return r != null && r.getState() == Display.STATE_ON; }
    @Override public boolean unlocked() { return !((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked(); }
    @Override public boolean shown() { RearActivity a = RearActivity.current; return a != null && a.started && a.onRear(); }
    @Override public boolean alive() { RearActivity a = RearActivity.current; return a != null && a.onRear(); }
    @Override public boolean canLaunch() { return Shell.ready() || (!misplaced && (Page.visible() || shown() || Settings.canDrawOverlays(this))); }
    @Override public boolean mayLight() { return App.lit(this) && upright(); }
    @Override public boolean shell() { return Shell.ready(); }

    /** Nur ohne Shizuku. Das ist kein neuer Start: Unser Fenster liegt noch unter Xiaomis Uhr, sein Task kommt nur wieder nach oben. */
    @Override public boolean raise() {
        RearActivity a = RearActivity.current;
        if (a == null || !a.onRear()) return false;
        try {
            for (ActivityManager.AppTask t : ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getAppTasks())
                if (t.getTaskInfo().persistentId == a.getTaskId()) { t.moveToFront(); return true; }
            App.log("Nach vorn holen: eigenes Fenster nicht gefunden");
        } catch (Throwable t) { App.log("Nach vorn holen: " + t); }
        return false;
    }
    @Override public void later(long ms) { App.MAIN.removeCallbacks(tick); App.MAIN.postDelayed(tick, Math.max(0, ms)); }
    @Override public void log(String s) { App.log(s); }

    private Display main() { return ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY); }
    @Override public boolean mainOn() { Display m = main(); return m != null && m.getState() == Display.STATE_ON; }

    /** Hauptdisplay an und nicht quer: Sonst legt HyperOS beim Einschalten einen Hinweis über das Rückdisplay. */
    private boolean upright() {
        Display m = main();
        return m != null && m.getState() == Display.STATE_ON && m.getRotation() != Surface.ROTATION_90 && m.getRotation() != Surface.ROTATION_270;
    }

    @Override public void launch(boolean wake, int attempt) {
        Display rear = App.rear(this);
        if (rear == null) { App.log("Kein Rückdisplay gefunden"); return; }
        if (RearActivity.current != null) RearActivity.current.finish();
        token = UUID.randomUUID().toString();
        wakeWanted = wake;
        if (Shell.ready()) { // jeder zweite Versuch nimmt den Umweg über das Hauptdisplay
            int target = attempt % 2 == 1 ? Display.DEFAULT_DISPLAY : rear.getDisplayId();
            Shell.run("Start auf Display " + target, "am start --display " + target + " -n " + getPackageName() + "/.RearActivity --es token " + token);
            return;
        }
        try {
            startActivity(new Intent(this, RearActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("token", token).putExtra("wake", wake), onDisplay(rear.getDisplayId()));
            App.log("Start ohne Shizuku auf Display " + rear.getDisplayId() + (attempt > 0 ? ", Versuch " + (attempt + 1) : ""));
        } catch (Throwable t) { App.log("Start ohne Shizuku abgelehnt: " + t); }
    }

    private static Bundle onDisplay(int id) throws Exception {
        ActivityOptions o = ActivityOptions.makeBasic();
        ActivityOptions.class.getMethod("setLaunchDisplayId", int.class).invoke(o, id);
        return o.toBundle();
    }

    @Override public void front(final Brain.Front f) {
        final Display rear = App.rear(this);
        if (rear == null || !Shell.ready()) { f.is(Brain.UNKNOWN); return; }
        Shell.run("am stack list", new Shell.Result() { public void done(boolean ok, String out) {
            String p = Rules.pkg(Rules.front(out, rear.getDisplayId()));
            f.is(!ok || p.isEmpty() ? Brain.UNKNOWN : p.equals(getPackageName()) ? Brain.OWN
                    : p.equals(XIAOMI) || p.equals(XIAOMI_OLD) ? Brain.XIAOMI : Brain.APP);
        }});
    }

    /** Öffnet Xiaomis Kamera hinten, mit demselben Aufruf wie Xiaomis eigene Anzeige. */
    @Override public void openCamera() {
        Display rear = App.rear(this);
        if (rear == null) { brain.openFailed(); return; }
        final int id = rear.getDisplayId();
        if (!Shell.ready()) { cameraDirect(id); return; }
        Shell.run("am start --display " + id + " -n " + CAMERA + "/.Camera -f 0x30a08000", new Shell.Result() { public void done(boolean ok, String out) {
            App.log("Kamera öffnen: " + (ok ? "ok" : Shell.shorten(out)));
            if (ok) return;
            Shell.run("am start --display " + id + " -a android.media.action.STILL_IMAGE_CAMERA -p " + CAMERA, new Shell.Result() { public void done(boolean ok2, String out2) {
                App.log("Kamera, zweiter Weg: " + (ok2 ? "ok" : Shell.shorten(out2)));
                if (!ok2) cameraDirect(id);
            }});
        }});
    }
    private void cameraDirect(int id) {
        try {
            Context c = RearActivity.current != null ? RearActivity.current : this;
            c.startActivity(new Intent().setClassName(CAMERA, CAMERA + ".Camera").addFlags(0x30a08000), onDisplay(id));
            App.log("Kamera direkt geöffnet");
        } catch (Throwable t) {
            App.log("Kamera ging nicht auf: " + t);
            brain.openFailed();
        }
    }

    /** Rückdisplay ist dunkel: eine hinten vergessene Kamera schließen, wie es Xiaomi sonst selbst macht. */
    @Override public void closeCamera(final Runnable then) {
        final Display rear = App.rear(this);
        if (rear == null || !Shell.ready()) { then.run(); return; }
        Shell.run("am stack list", new Shell.Result() { public void done(boolean ok, String out) {
            if (lit() || !Rules.pkg(Rules.front(out, rear.getDisplayId())).equals(CAMERA)) { then.run(); return; }
            Shell.run("am force-stop " + CAMERA, new Shell.Result() { public void done(boolean ok2, String out2) {
                App.log("Kamera hinten geschlossen");
                then.run();
            }});
        }});
    }

    /** Holt Xiaomis eigene Anzeige (Uhr, Karten, Benachrichtigungen) nach vorn. */
    @Override public void openXiaomi() {
        Display rear = App.rear(this);
        if (rear == null) return;
        if (!Shell.ready()) { toBack(); return; }
        Shell.run(xiaomiCommand(rear.getDisplayId()), new Shell.Result() { public void done(boolean ok, String out) {
            App.log("Xiaomi-Anzeige: " + Shell.shorten(out.replace('\n', ' ')));
            if (!out.contains("ok ")) toBack();
        }});
    }
    private void toBack() { if (RearActivity.current != null) RearActivity.current.moveTaskToBack(true); }

    /** Der Name des Starters unterscheidet sich je nach HyperOS: erst der hier gesehene, dann die bekannten. */
    private String xiaomiCommand(int id) {
        LinkedHashSet<String> names = new LinkedHashSet<String>();
        names.add(App.prefs(this).getString("launcher", ""));
        names.add(XIAOMI + "/.SubScreenLauncher");
        names.add(XIAOMI + "/.subscreenlauncher.SubScreenLauncherActivity");
        try {
            PackageInfo p = getPackageManager().getPackageInfo(XIAOMI, PackageManager.GET_ACTIVITIES);
            if (p.activities != null) for (ActivityInfo a : p.activities)
                if (a.exported && a.name.toLowerCase(Locale.ROOT).contains("launcher")) names.add(XIAOMI + "/" + a.name);
        } catch (Exception ignored) {}
        StringBuilder b = new StringBuilder("for c in");
        for (String n : names) if (Rules.safe(n)) b.append(" '").append(n).append('\'');
        return b + "; do o=$(am start --display " + id + " -n \"$c\" 2>&1); case \"$o\" in *Error*|*Exception*) echo \"nein $c\";; "
                + "*) echo \"ok $c\"; exit 0;; esac; done; input -d " + id + " keyevent KEYCODE_HOME; echo home";
    }

    private void shutdown() {
        stopping = true;
        brain.stop();
        token = null;
        App.MAIN.removeCallbacks(tick);
        Display rear = App.rear(this);
        if (RearActivity.current != null) RearActivity.current.finish();
        if (rear != null && Shell.ready()) Shell.run("Xiaomi-Anzeige zurück", xiaomiCommand(rear.getDisplayId()));
        App.log("Gestoppt");
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() {
        stopping = true;
        brain.stop();
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).unregisterDisplayListener(this);
        unregisterReceiver(receiver);
        App.MAIN.removeCallbacks(tick);
        App.MAIN.removeCallbacks(missing);
        if (instance == this) instance = null;
        super.onDestroy();
    }
    @Override public void onDisplayAdded(int id) {}
    @Override public void onDisplayRemoved(int id) {}
    @Override public void onDisplayChanged(int id) {
        if (stopping) return;
        if (id == Display.DEFAULT_DISPLAY) {
            boolean on = mainOn();
            if (on == wasMain) return;
            wasMain = on;
            if (brain.onMainChanged(on)) hold();
            return;
        }
        boolean now = lit();
        if (now == wasLit) return; // sonst melden Bildwechselraten mehrmals pro Sekunde
        wasLit = now;
        brain.onLitChanged();
        App.MAIN.removeCallbacks(missing);
        litAt = now ? now() : 0;
        if (now) { seen(); App.MAIN.postDelayed(missing, 1500); }
        else if (!Shell.ready()) hold();
    }

    /** Kurz wach bleiben: Sonst schläft das Handy ein, bevor die Animation hinten wieder vorn ist. */
    private void hold() {
        try { ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Rueckdisplay:zurueck").acquire(5000); }
        catch (Throwable t) { App.log("Wachbleiben: " + t); }
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
