package de.rueckdisplay.app;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Was gerade spielt: findet die passende Mediensitzung, liest Titel, Cover und Stand und steuert sie. Eine
 * geschlossene Musik-App lässt ihre Sitzung oft angehalten oder sogar "spielend" zurück, daher zählt, ob Ton kommt.
 */
final class Music implements MediaSessionManager.OnActiveSessionsChangedListener {
    private static final String[] PICTURES = {MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};
    private static final long GAP_MS = 1500; // zwischen zwei Titeln melden manche Apps kurz nichts
    private static final long LOOK_MS = 10000; // dass der Ton aufhört, meldet niemand
    private static final long PLAYS = -1;
    /** Seit wann es still ist. Bleibt über einen neuen Hauptscreen hinweg bestehen, sonst begänne die Frist von vorn. */
    private static final Map<MediaSession.Token, Long> QUIET = new HashMap<MediaSession.Token, Long>();
    private final Context c;
    private final Runnable changed;
    private final MediaSessionManager manager;
    private final AudioManager audio;
    private final List<Session> all = new ArrayList<Session>();
    private MediaController now;
    private boolean on, reread, told;
    private long lostAt = -1;
    private Track track;
    private final Runnable update = new Runnable() { public void run() { update(false); }};

    Music(Context c, Runnable changed) {
        this.c = c;
        this.changed = changed;
        manager = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    /** Der laufende oder eben angehaltene Titel, sonst null. */
    Track track() { return track; }

    void start() {
        if (on) return;
        try {
            ComponentName me = new ComponentName(c, Inbox.class);
            manager.addOnActiveSessionsChangedListener(this, me, App.MAIN);
            on = true;
            onActiveSessionsChanged(manager.getActiveSessions(me));
        } catch (Throwable t) { App.log("Musik: kein Zugriff (" + t + ")"); }
    }

    void stop() {
        App.MAIN.removeCallbacks(update);
        if (on) manager.removeOnActiveSessionsChangedListener(this);
        on = false;
        drop();
        now = null;
        track = null;
    }

    private void drop() {
        for (Session s : all) s.m.unregisterCallback(s);
        all.clear();
    }

    /** Eine Musik-App. Der Titel wird gemerkt, denn jede Abfrage überträgt auch das Cover. */
    private final class Session extends MediaController.Callback {
        final MediaController m;
        String title;
        Session(MediaController m) { this.m = m; title = title(m.getMetadata()); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { soon(false); }
        @Override public void onMetadataChanged(MediaMetadata d) { title = title(d); soon(true); }
        @Override public void onSessionDestroyed() { soon(true); }
    }

    @Override public void onActiveSessionsChanged(List<MediaController> list) {
        if (!on) return;
        drop();
        Set<MediaSession.Token> there = new HashSet<MediaSession.Token>();
        if (list != null) for (MediaController m : list) {
            there.add(m.getSessionToken());
            if (c.getPackageName().equals(m.getPackageName())) continue;
            Session s = new Session(m);
            m.registerCallback(s, App.MAIN);
            all.add(s);
        }
        QUIET.keySet().retainAll(there);
        reread = true;
        update(false);
    }

    /** Titel, Cover und Stand kommen oft einzeln kurz nacheinander. */
    private void soon(boolean other) {
        reread |= other;
        App.MAIN.removeCallbacks(update);
        App.MAIN.postDelayed(update, 80);
    }

    /** Hat sich etwas geändert? Beim Einschalten sofort, denn Zeitgeber stehen, während das Handy schläft. */
    void look(boolean atOnce) { if (atOnce) update(true); else soon(false); }

    /** Kommt wirklich Ton? Bei einem Lautsprecher im Netz lässt sich das hier nicht hören, dann gilt die Meldung. */
    private boolean loud(MediaController m, int state) {
        if (!Track.active(state)) return false;
        MediaController.PlaybackInfo i = m.getPlaybackInfo();
        return (i != null && i.getPlaybackType() == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) || audio.isMusicActive();
    }

    /** Wie lange es schon still ist. Eine Pause von vorher zählt ab ihrem Beginn, eine miterlebte ab jetzt. */
    private long quiet(MediaController m, PlaybackState s, boolean loud, long t) {
        MediaSession.Token k = m.getSessionToken();
        Long since = QUIET.get(k);
        if (loud) since = PLAYS;
        else if (since == null) since = Track.active(s.getState()) ? t : s.getLastPositionUpdateTime();
        else if (since == PLAYS) since = t;
        QUIET.put(k, since);
        return loud ? 0 : t - since;
    }

    private void update(boolean atOnce) {
        App.MAIN.removeCallbacks(update);
        if (!on) return;
        long t = SystemClock.elapsedRealtime(), again = -1;
        MediaController best = null;
        PlaybackState state = null;
        String gone = "Sitzung beendet";
        for (Session x : all) {
            PlaybackState s = x.title.isEmpty() ? null : x.m.getPlaybackState();
            if (s == null) continue;
            boolean active = Track.active(s.getState()), loud = loud(x.m, s.getState());
            long quiet = quiet(x.m, s, loud, t);
            Boolean open = Inbox.player(x.m.getPackageName());
            if (active) again = loud || quiet >= Track.SILENT_MS ? LOOK_MS : Track.SILENT_MS - quiet + 50;
            if (track != null && same(x.m)) gone = "Zustand " + s.getState() + ", still seit " + quiet / 1000 + " s, Mitteilung " + open;
            // Was spielt, geht vor. Bei Gleichstand gilt die Reihenfolge des Systems.
            if (Track.show(s.getState(), loud, quiet, open) && (best == null || (active && !Track.active(state.getState())))) { best = x.m; state = s; }
        }
        if (best == null) {
            if (track != null) {
                if (lostAt < 0) lostAt = t;
                long left = atOnce ? 0 : GAP_MS - (t - lostAt);
                if (left > 0) { App.MAIN.postDelayed(update, left); return; }
                App.log("Musikkarte weg: " + gone);
                now = null;
                track = null;
                told = false;
                changed.run();
            }
            if (again > 0) App.MAIN.postDelayed(update, again); // der Ton kann ohne Meldung wiederkommen
            return;
        }
        lostAt = -1;
        boolean other = !same(best);
        now = best;
        if (other || reread || track == null) track = read(best, track);
        reread = false;
        track.playing = Track.active(state.getState());
        track.position = state.getPosition();
        track.at = state.getLastPositionUpdateTime() > 0 ? state.getLastPositionUpdateTime() : t;
        track.speed = !Track.moving(state.getState()) ? 0 : state.getPlaybackSpeed() != 0 ? state.getPlaybackSpeed() : 1;
        track.next = (state.getActions() & PlaybackState.ACTION_SKIP_TO_NEXT) != 0;
        track.prev = (state.getActions() & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0;
        App.MAIN.postDelayed(update, track.playing ? again : Math.max(500, Track.PAUSED_MS - quiet(best, state, false, t) + 50));
        if (!told) { told = true; App.log("Musik von " + track.pkg + ", Cover " + (track.art != null ? "ja" : "nein") + ", Aktionen " + Long.toHexString(state.getActions())); }
        changed.run();
    }

    private boolean same(MediaController m) { return now != null && now.getSessionToken().equals(m.getSessionToken()); }

    static String title(MediaMetadata d) {
        if (d == null) return "";
        String s = Notice.clean(d.getText(MediaMetadata.METADATA_KEY_TITLE));
        return s.isEmpty() ? Notice.clean(d.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)) : s;
    }

    private Track read(MediaController m, Track old) {
        MediaMetadata d = m.getMetadata();
        Track t = new Track();
        t.pkg = m.getPackageName();
        t.app = Inbox.label(c, t.pkg);
        if (d == null) return t; // gerade weggefallen, gleich kommt die nächste Meldung
        t.title = title(d);
        t.artist = Notice.clean(d.getText(MediaMetadata.METADATA_KEY_ARTIST));
        if (t.artist.isEmpty()) t.artist = Notice.clean(d.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
        if (t.artist.isEmpty()) t.artist = Notice.clean(d.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE));
        t.length = d.getLong(MediaMetadata.METADATA_KEY_DURATION);
        for (String k : PICTURES) if (t.art == null) t.art = Inbox.square(d.getBitmap(k));
        if (t.art == null) t.art = Inbox.cover(c, t.pkg);
        // Das neue Cover kommt manchmal erst nach dem Titel. Bei demselben Titel nicht noch einmal verlieren.
        if (t.art == null && old != null && old.pkg.equals(t.pkg) && old.title.equals(t.title)) t.art = old.art;
        if (t.art != null) {
            int[] px = new int[144];
            Bitmap.createScaledBitmap(t.art, 12, 12, true).getPixels(px, 0, 12, 0, 0, 12, 12);
            t.tint = Track.tint(px);
        }
        return t;
    }

    void toggle() {
        if (now == null || track == null) return;
        if (track.playing) now.getTransportControls().pause(); else now.getTransportControls().play();
    }
    void next() { if (now != null) now.getTransportControls().skipToNext(); }
    void previous() { if (now != null) now.getTransportControls().skipToPrevious(); }
}
