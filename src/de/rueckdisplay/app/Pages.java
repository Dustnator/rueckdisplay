package de.rueckdisplay.app;

import java.io.UnsupportedEncodingException;

/** Kleine Seiten, in denen Bilder und Videos laufen. Ohne Android, damit sie sich im Browser testen lassen. */
final class Pages {
    static final String BAD = "VIDEO_FEHLER ", GOOD = "VIDEO_OK ";

    /** Dateiname für eine Adresse: Leerzeichen, Umlaute und Sonderzeichen verschlüsseln. */
    static String encode(String name) {
        StringBuilder s = new StringBuilder();
        try {
            for (byte b : name.getBytes("UTF-8")) {
                char c = (char) (b & 255);
                if (c < 128 && (Character.isLetterOrDigit(c) || "-_.~/".indexOf(c) >= 0)) s.append(c);
                else s.append('%').append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 15, 16));
            }
        } catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); }
        return s.toString();
    }

    private static String head(String tag, boolean fill) {
        return "<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><style>"
                + "html,body{margin:0;height:100%;background:#000;overflow:hidden}" + tag
                + "{position:fixed;left:0;top:0;width:100%;height:100%;display:block;object-fit:" + (fill ? "cover" : "contain") + "}</style></head><body>";
    }

    static String image(String name, boolean fill) {
        return head("img", fill) + "<img src=\"" + encode(name) + "\"></body></html>";
    }

    /**
     * Video stumm in Schleife. Prüft jede Sekunde, ob wirklich neue Bilder kommen, und meldet Erfolg oder Grund
     * über die Konsole. halt wird von der App gesetzt, solange das Display dunkel ist.
     */
    static String video(String name, boolean fill) {
        return head("video", fill) + "<video id=\"v\" muted autoplay loop playsinline preload=\"auto\" src=\"" + encode(name) + "\"></video><script>"
                + "var v=document.getElementById('v'),halt=0,ok=0,still=0,seen=-1,over=0,tries=0;v.muted=true;"
                + "function bad(t){if(over)return;over=1;clearInterval(timer);console.log('" + BAD + "'+t)}"
                + "function go(){if(!over&&!halt){var p=v.play();if(p)p.catch(function(e){if(e.name!=='AbortError'&&++tries>3)bad('Start: '+e.name)})}}"
                + "function run(on){halt=on?0:1;still=0;if(on)go();else v.pause()}"
                + "v.addEventListener('error',function(){var e=v.error;bad(e?'Code '+e.code+' '+(e.message||''):'unbekannt')});"
                + "var timer=setInterval(function(){if(halt||document.hidden)return;if(v.paused)go();"
                + "var q=v.getVideoPlaybackQuality?v.getVideoPlaybackQuality().totalVideoFrames:0,n=q+v.currentTime;"
                + "if(v.videoWidth>0&&v.readyState>1&&n!==seen){seen=n;still=0;if(!ok){ok=1;console.log('" + GOOD + "'+v.videoWidth+'x'+v.videoHeight+', '+Math.round(v.duration*10)/10+' s')}}"
                + "else if(++still>=8)bad('keine neuen Bilder, Zustand '+v.readyState+', '+v.videoWidth+'x'+v.videoHeight)},1000);go();"
                + "</script></body></html>";
    }

    private Pages() {}
}
