package de.rueckdisplay.app;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Process;
import android.provider.Settings;

/** Die drei Erlaubnisse, mit denen der Hauptscreen von selbst wiederkommt. Zwei davon gibt es nur bei HyperOS. */
final class Permits {
    static final int COUNT = 3;
    private static final int WINDOWS = 10021, AUTOSTART = 10008; // so zählt HyperOS sie
    private static final String GUARD = "com.miui.securitycenter";

    static String name(int i) {
        return i == 0 ? Lang.of("Über anderen Apps einblenden", "Display over other apps")
                : i == 1 ? Lang.of("Fenster im Hintergrund öffnen", "Open new windows while running in the background") : "Autostart";
    }

    /** Verrät das Gerät es nicht, zählt, ob die Seite dafür schon offen war. */
    static boolean has(Context c, int i) {
        if (i == 0) return Settings.canDrawOverlays(c);
        Boolean ok = asked(c, i == 1 ? WINDOWS : AUTOSTART);
        return ok != null ? ok : App.prefs(c).getBoolean("page" + i, false);
    }
    static boolean all(Context c) { return has(c, 0) && has(c, 1) && has(c, 2); }

    /** null: Dieses Gerät verrät es nicht. */
    private static Boolean asked(Context c, int op) {
        try {
            Object mode = AppOpsManager.class.getMethod("checkOpNoThrow", int.class, int.class, String.class)
                    .invoke(c.getSystemService(Context.APP_OPS_SERVICE), op, Process.myUid(), c.getPackageName());
            return ((Integer) mode) == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return null; }
    }
    /** Fürs Protokoll. */
    static String state(Context c) { return Settings.canDrawOverlays(c) + " " + asked(c, WINDOWS) + " " + asked(c, AUTOSTART); }

    /** Öffnet die passende Seite in den Einstellungen. */
    static void open(Activity a, int i) {
        Uri self = Uri.parse("package:" + a.getPackageName());
        App.prefs(a).edit().putBoolean("page" + i, true).apply();
        try {
            a.startActivity(i == 0 ? new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, self)
                    : i == 1 ? new Intent("miui.intent.action.APP_PERM_EDITOR").setClassName(GUARD, "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", a.getPackageName())
                    : new Intent().setClassName(GUARD, "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        } catch (Exception e) {
            App.log("Einstellungsseite: " + e);
            a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self));
        }
    }

    private Permits() {}
}
