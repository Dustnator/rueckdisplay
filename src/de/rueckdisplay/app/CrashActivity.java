package de.rueckdisplay.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Stürzt die App ab, steht hier beim nächsten Öffnen der Grund zum Kopieren. Bewusst schlicht, damit nicht auch das noch schiefgeht. */
public class CrashActivity extends Page {
    static String report = ""; // vom letzten Mal, "" wenn alles gut ging

    private static File file(Context c) { return new File(c.getFilesDir(), "absturz.txt"); }
    /** Ab jetzt aufpassen. Der Bericht bleibt auf dem Handy, bis ihn jemand gesehen hat. */
    static void watch(Context c) {
        final File f = file(c);
        report = read(f);
        final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { public void uncaughtException(Thread t, Throwable e) {
            try {
                StringWriter s = new StringWriter();
                e.printStackTrace(new PrintWriter(s));
                FileOutputStream o = new FileOutputStream(f);
                try { o.write((Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", App " + MainActivity.VERSION + "\n" + s + "\n" + App.logText()).getBytes("UTF-8")); } finally { o.close(); }
            } catch (Throwable ignored) {} // etwa kein Speicher mehr: Dann eben ohne Bericht
            if (system != null) system.uncaughtException(t, e);
        }});
    }
    private static String read(File f) {
        if (!f.isFile()) return "";
        try {
            FileInputStream in = new FileInputStream(f);
            try {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0;) o.write(b, 0, n);
                return o.toString("UTF-8");
            } finally { in.close(); }
        } catch (IOException e) { return ""; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root.setGravity(Gravity.CENTER_VERTICAL);
        head(t("Die App ist abgestürzt", "The app crashed"));
        text(t("Bitte kopiere den Bericht und schicke ihn mit, wenn du den Fehler meldest. Sonst bleibt er auf dem Handy.", "Please copy the report and include it when you report the problem. Otherwise it stays on the phone."));
        add(Ui.pill(this, t("Bericht kopieren", "Copy report"), true, new Runnable() { public void run() {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(t("Bericht", "Report"), report));
            Toast.makeText(CrashActivity.this, t("Kopiert", "Copied"), Toast.LENGTH_SHORT).show();
        }}), 28);
        add(Ui.pill(this, t("Weiter", "Continue"), false, new Runnable() { public void run() {
            report = "";
            file(CrashActivity.this).delete();
            startActivity(new Intent(CrashActivity.this, MainActivity.class));
            finish();
        }}), 10);
        fill(root);
    }
    @Override void inset(int top) {}
    @Override void changed(String key) {}
}
