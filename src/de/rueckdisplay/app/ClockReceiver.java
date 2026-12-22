package de.rueckdisplay.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Weckt kurz zu jeder vollen Minute, solange die Uhr auf dem gedimmten Rückdisplay steht. */
public class ClockReceiver extends BroadcastReceiver {
    private static long due;

    static void set(Context c, boolean on) {
        AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 9, new Intent(c, ClockReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000); // FLAG_IMMUTABLE
        if (!on) {
            if (due != 0) a.cancel(p);
            due = 0;
            return;
        }
        long next = (System.currentTimeMillis() / 60000 + 1) * 60000;
        if (due == next) return;
        due = next;
        try { a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, p); }
        catch (SecurityException e) { a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, p); }
    }

    @Override public void onReceive(Context c, Intent i) {
        due = 0;
        RearActivity.minute();
    }
}
