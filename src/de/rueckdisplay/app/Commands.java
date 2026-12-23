package de.rueckdisplay.app;

/** Feste Befehle für Shizuku. Ohne Android, damit testbar. */
final class Commands {
    private static final String THEMES = "/storage/emulated/0/Android/data/com.android.thememanager/files/MIUI";
    static final String SLOTS = THEMES + "/.ai_wallpaper/maml";

    /**
     * Erlaubnisse nur für diese App: über anderen Apps öffnen, Fenster aus dem Hintergrund öffnen (HyperOS 10021),
     * nach Neustart starten (HyperOS 10008), nicht vom Akkusparen beendet werden.
     */
    static String setup(String pkg) {
        return "for o in SYSTEM_ALERT_WINDOW 10021 10008; do r=$(appops set " + pkg + " $o allow 2>&1); [ -z \"$r\" ] && echo \"$o ok\" || echo \"$o: ${r%%:*}\"; done; "
                + "dumpsys deviceidle whitelist +" + pkg + "; appops get " + pkg + " 2>/dev/null | grep -E '100(08|21)'";
    }

    /** Zugriff auf Mitteilungen nur für diese App. Ohne ihn gibt Android die Musik anderer Apps nicht heraus. */
    static String listen(String component) { return "cmd notification allow_listener " + component; }

    /** Legt Originale zurück, die Version 1.3 beim Einbauen gesichert hat. */
    static String restore(String slots) {
        return "rm -f /data/local/tmp/rueckdisplay_guard; n=0; for b in '" + slots + "'/*/rearscreen.bak; do [ -f \"$b\" ] || continue; "
                + "f=\"${b%.bak}\"; cat \"$b\" > \"$f\" && rm -f \"$b\" && n=$((n+1)); done; echo \"ZURUECK $n\"";
    }

    /** Nur lesen: Wäre auf diesem Handy ein echter Eintrag in Xiaomis Liste möglich? */
    static String look() {
        String x = "com.xiaomi.subscreencenter";
        return "echo '[versionen]'; for p in " + x + " com.android.thememanager; do echo $p $(dumpsys package $p | grep -m 1 versionName); done; id; "
                + "echo '[ki]'; ls -la '" + THEMES + "/.ai_wallpaper' '" + SLOTS + "' 2>&1 | head -n 14; "
                + "echo '[geladen]'; ls -la '" + THEMES + "/theme/.data/content/rearscreen' 2>&1 | head -n 12; "
                + "echo '[system]'; for d in /data/system/theme /data/system/theme/rearScreen /data/system/theme_magic/users/0/rearScreen /data/system/theme_magic/users/0/subscreencenter/config; do ls -ldZ $d 2>&1; "
                + "ls -la $d 2>&1 | head -n 9; if [ -w $d ]; then echo beschreibbar; else echo nur-lesen; fi; done; "
                + "echo '[vorlagen]'; for j in /product/media/rearscreen/template/normal/rearScreen.json /system/media/rearscreen/template/normal/rearScreen.json; do "
                + "[ -r $j ] && grep -o -e '\"type\" *: *\"[^\"]*\"' -e '\"resName\" *: *\"[^\"]*\"' $j | head -n 90 | tr '\\n' ' '; done; echo; "
                + "echo '[aktiv]'; settings get secure theme_rear_widget 2>&1 | head -c 500; echo; "
                + "echo '[dienste]'; dumpsys activity services " + x + " 2>&1 | grep -E 'ServiceRecord|intent=|permission=' | head -n 24; "
                + "echo '[strom]'; for k in subscreen_aod subscreen_display_time; do echo $k $(settings get system $k) $(settings get secure $k); done; "
                + "dumpsys power 2>&1 | grep -E 'mWakefulness=|WAKE_LOCK +|Display Group|Power Group' | head -n 16; "
                + "echo '[hinten]'; am stack list 2>&1 | grep -A 4 'displayId=1' | head -n 14";
    }

    private Commands() {}
}
