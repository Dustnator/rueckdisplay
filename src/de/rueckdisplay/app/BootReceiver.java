package de.rueckdisplay.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Holt den Hauptscreen nach einem Neustart des Handys oder einem Update der App von selbst zurück. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        Scene.migrate(c);
        if (KeeperService.running() || !App.auto(c) || !App.prefs(c).getBoolean("on", false)) return;
        try { // startForegroundService gibt es erst ab Android 8, daher per Reflection
            Context.class.getMethod("startForegroundService", Intent.class).invoke(c, new Intent(c, KeeperService.class).setAction(KeeperService.BOOT));
        } catch (Throwable t) { App.log("Autostart: " + t); }
    }
}
