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
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.Surface;
import java.util.UUID;

/** Führt aus, was Brain entscheidet: Fenster nach hinten bringen, Kamera oder Xiaomis Anzeige öffnen. */
public class KeeperService extends Service implements DisplayManager.DisplayListener, Brain.Device {
    static final String STOP = "stop", XIAOMI_SCREEN = "xiaomi", BOOT = "boot";
    private static final String CAMERA = "com.android.camera";
    static KeeperService instance;
    static String token;
    private final Brain brain = new Brain(this);
    private boolean stopping, wasLit, wasMain;
    private boolean misplaced; // das Fenster landete auf dem Hauptdisplay: nicht von selbst noch einmal probieren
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

    /** HyperOS hat das Fenster vorn geöffnet statt hinten. */
    static void onOpenedOnMain() {
        KeeperService s = instance;
        if (s == null || App.rear(s) == null) return;
        s.misplaced = true;
        s.brain.onMisplaced();
    }

    static void onCreatedOnRear(int id) {
        if (instance == null) return;
        App.log("Läuft auf Display " + id);
        instance.brain.onCreated();
    }

    // Brain.Device

    @Override public long now() { return SystemClock.elapsedRealtime(); }
    @Override public boolean lit() { Display r = App.rear(this); return r != null && r.getState() == Display.STATE_ON; }
    @Override public boolean unlocked() { return !((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked(); }
    @Override public boolean shown() { RearActivity a = RearActivity.current; return a != null && a.started && a.onRear(); }
    @Override public boolean alive() { RearActivity a = RearActivity.current; return a != null && a.onRear(); }
    @Override public boolean canLaunch() { return !misplaced && (Page.visible() || shown() || Settings.canDrawOverlays(this)); }
    @Override public boolean mayLight() { return App.lit(this) && upright(); }

    /** Das ist kein neuer Start: Unser Fenster liegt noch unter Xiaomis Uhr, sein Task kommt nur wieder nach oben. */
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
        try {
            startActivity(new Intent(this, RearActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("token", token).putExtra("wake", wake), onDisplay(rear.getDisplayId()));
            App.log("Start auf Display " + rear.getDisplayId() + (attempt > 0 ? ", Versuch " + (attempt + 1) : ""));
        } catch (Throwable t) { App.log("Start abgelehnt: " + t); }
    }

    private static Bundle onDisplay(int id) throws Exception {
        ActivityOptions o = ActivityOptions.makeBasic();
        ActivityOptions.class.getMethod("setLaunchDisplayId", int.class).invoke(o, id);
        return o.toBundle();
    }

    /** Öffnet Xiaomis Kamera hinten, mit demselben Aufruf wie Xiaomis eigene Anzeige. */
    @Override public void openCamera() {
        Display rear = App.rear(this);
        if (rear == null) { brain.openFailed(); return; }
        try {
            Context c = RearActivity.current != null ? RearActivity.current : this;
            c.startActivity(new Intent().setClassName(CAMERA, CAMERA + ".Camera").addFlags(0x30a08000), onDisplay(rear.getDisplayId()));
            App.log("Kamera geöffnet");
        } catch (Throwable t) {
            App.log("Kamera ging nicht auf: " + t);
            brain.openFailed();
        }
    }

    /** Xiaomis eigene Anzeige (Uhr, Karten, Benachrichtigungen) liegt unter unserem Fenster. */
    @Override public void openXiaomi() { if (RearActivity.current != null) RearActivity.current.moveTaskToBack(true); }

    private void shutdown() {
        stopping = true;
        brain.stop();
        token = null;
        App.MAIN.removeCallbacks(tick);
        if (RearActivity.current != null) RearActivity.current.finish();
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
        else hold();
    }

    /** Kurz wach bleiben: Sonst schläft das Handy ein, bevor die Animation hinten wieder vorn ist. */
    private void hold() {
        try { ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Rueckdisplay:zurueck").acquire(5000); }
        catch (Throwable t) { App.log("Wachbleiben: " + t); }
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
