package de.rueckdisplay.app;

import android.os.Bundle;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuApplication;
import moe.shizuku.server.IShizukuService;

/** Verbindung zu Shizuku und die wenigen festen Befehle, die darüber laufen. */
final class Shell {
    interface Result { void done(boolean ok, String out); }

    private static volatile IShizukuService service;
    private static volatile boolean granted;
    static Runnable stateListener;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private static final IShizukuApplication.Stub CLIENT = new IShizukuApplication.Stub() {
        @Override public void bindApplication(Bundle data) {
            granted = data.getBoolean("shizuku:attach-reply-permission-granted", false);
            App.log("Shizuku verbunden, Version " + data.getInt("shizuku:attach-reply-version", -1)
                    + (granted ? ", erlaubt" : ", noch nicht erlaubt"));
            changed();
        }
        @Override public void dispatchRequestPermissionResult(int code, Bundle data) {
            granted = data.getBoolean("shizuku:request-permission-reply-allowed", false);
            App.log(granted ? "Shizuku-Zugriff erlaubt" : "Shizuku-Zugriff abgelehnt");
            changed();
        }
        @Override public void showPermissionConfirmation(int uid, int pid, String pkg, int code) {}
    };

    static void onBinder(final IBinder binder, String pkg) {
        IShizukuService old = service;
        if (old != null && old.asBinder().pingBinder()) return;
        final IShizukuService s = IShizukuService.Stub.asInterface(binder);
        try {
            binder.linkToDeath(new IBinder.DeathRecipient() { public void binderDied() {
                if (service != s) return; // gehört zu einer früheren Verbindung, Shizuku läuft schon wieder
                service = null; granted = false;
                App.log("Shizuku wurde beendet");
                changed();
            }}, 0);
            service = s;
            Bundle args = new Bundle();
            args.putInt("shizuku:attach-api-version", 13);
            args.putString("shizuku:attach-package-name", pkg);
            s.attachApplication(CLIENT, args);
        } catch (Throwable t) {
            App.log("Shizuku-Verbindung fehlgeschlagen: " + t);
        }
        changed();
    }

    private static void changed() {
        App.MAIN.post(new Runnable() { public void run() {
            if (stateListener != null) stateListener.run();
        }});
    }

    /** Wird vom Hauptthread sehr oft gefragt, daher ohne Rückfrage beim anderen Prozess. Endet der, meldet sich binderDied. */
    static boolean connected() { IShizukuService s = service; return s != null && s.asBinder().isBinderAlive(); }
    static boolean ready() { return connected() && granted; }

    static void requestPermission() {
        try { service.requestPermission(1); }
        catch (Throwable t) { App.log("Anfrage fehlgeschlagen: " + t); }
    }

    /** Führt einen Befehl aus. Aufrufer übergeben nur feste Texte und Zahlen. */
    static void run(String cmd, Result r) { run(cmd, 7000, r); }

    static void run(final String cmd, final long timeout, final Result r) {
        EXEC.execute(new Runnable() { public void run() {
            boolean ok = false;
            String out;
            Runnable kill = null;
            try {
                if (!ready()) throw new IllegalStateException("Shizuku nicht bereit");
                final IRemoteProcess p = service.newProcess(new String[]{"sh", "-c", cmd + " 2>&1"}, null, null);
                kill = new Runnable() { public void run() {
                    try { p.destroy(); } catch (Throwable ignored) {}
                }};
                App.MAIN.postDelayed(kill, timeout);
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(p.getInputStream());
                try {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                } finally { in.close(); }
                int code = p.waitFor();
                out = b.toString("UTF-8").trim();
                ok = code == 0 && !out.contains("Error") && !out.contains("Exception");
            } catch (Throwable t) {
                out = t.toString();
            } finally { if (kill != null) App.MAIN.removeCallbacks(kill); }
            final boolean fok = ok;
            final String fout = out;
            App.MAIN.post(new Runnable() { public void run() { r.done(fok, fout); }});
        }});
    }

    static void run(final String what, String cmd) {
        run(cmd, new Result() { public void done(boolean ok, String out) {
            App.log(what + ": " + (ok ? "ok" : "Fehler: " + shorten(out)));
        }});
    }

    static String shorten(String s) { return s.length() > 300 ? s.substring(0, 300) + "..." : s; }
    private Shell() {}
}
