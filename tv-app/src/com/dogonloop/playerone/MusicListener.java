package com.dogonloop.playerone;
import android.app.Notification;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.service.notification.NotificationListenerService;
import android.util.Log;
import java.util.*;
/**
 * Keeps the music honest. Being an enabled listener is what lets this app see the players; it reads no notifications.
 *
 * Spotify's TV app has a fault: when another app (YouTube) takes the sound and gives it back, Spotify's clock runs on but its
 * real sound stays paused. So: when another app interrupts the music, the music is paused properly; it comes back when you
 * are home or in the player again; and if a player ever claims to play while the TV is silent, it is woken up.
 */
public class MusicListener extends NotificationListenerService {
  private static final String TAG = "Music"; private static volatile MusicListener me;
  private final Handler main = new Handler(Looper.getMainLooper()); private MediaSessionManager sessions; private AudioManager audio; private final Map<MediaSession.Token, Ear> ears = new HashMap<>(); private boolean ready;
  /** The player whose music another app interrupted. */ static volatile String interrupted; private static volatile long mineUntil;
  /** Our own buttons did this, so it is not an interruption. */ static void mine() { mineUntil = SystemClock.elapsedRealtime() + 2500; }

  @Override public void onListenerConnected() { me = this; start(); }
  @Override public void onListenerDisconnected() { stop(); if (me == this) me = null; }
  @Override public void onDestroy() { stop(); if (me == this) me = null; super.onDestroy(); }
  private void start() {
    if (ready) return; ready = true; audio = (AudioManager) getSystemService(AUDIO_SERVICE); sessions = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE); ComponentName n = new ComponentName(this, MusicListener.class);
    try { sessions.addOnActiveSessionsChangedListener(change, n, main); listen(sessions.getActiveSessions(n)); } catch (SecurityException e) { Log.w(TAG, "no access to players yet"); }
    if (Build.VERSION.SDK_INT >= 26) { sound = new AudioManager.AudioPlaybackCallback() { @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) { check(350); } }; audio.registerAudioPlaybackCallback((AudioManager.AudioPlaybackCallback) sound, main); }
  }
  private void stop() { if (!ready) return; ready = false; main.removeCallbacksAndMessages(null); try { sessions.removeOnActiveSessionsChangedListener(change); } catch (Exception e) { /* already gone */ } for (Ear e : ears.values()) e.x.unregisterCallback(e); ears.clear(); if (Build.VERSION.SDK_INT >= 26 && sound != null) audio.unregisterAudioPlaybackCallback((AudioManager.AudioPlaybackCallback) sound); }
  private Object sound; private final MediaSessionManager.OnActiveSessionsChangedListener change = this::listen;
  /** Spotify's session leaves this list the moment another app takes the sound, so a player is watched until it is really gone. */
  private void listen(List<MediaController> l) {
    if (l != null) for (MediaController x : l) if (!ears.containsKey(x.getSessionToken())) { Ear e = new Ear(x); ears.put(x.getSessionToken(), e); x.registerCallback(e, main); } check(500);
  }
  private static boolean on(PlaybackState s) { return s != null && s.getState() == PlaybackState.STATE_PLAYING; }
  /** Only music players are looked after. Video apps manage themselves. */
  private static boolean cares(String p) { return p.matches(".*(spotify|youtube\\.tvmusic|gurbani|soundcloud|gaana|saavn|jiobeats|hungama|tunein|airplay|wynk|deezer|tidal|music).*"); }

  private final class Ear extends MediaController.Callback {
    final MediaController x; boolean was; Ear(MediaController x) { this.x = x; was = on(x.getPlaybackState()); }
    @Override public void onSessionDestroyed() { ears.remove(x.getSessionToken()); }
    @Override public void onMetadataChanged(MediaMetadata m) { film(); }
    /** Free episodes play in YouTube. Their place is written down when something changes, and every half minute. */
    private final Runnable later = this::film;
    private void film() {
      if (!x.getPackageName().equals("com.google.android.youtube.tv")) return; main.removeCallbacks(later); MediaMetadata m = x.getMetadata(); PlaybackState s = x.getPlaybackState(); if (m == null || s == null) return; long at = s.getPosition(); if (on(s)) { at += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()); main.postDelayed(later, 30_000); }
      CharSequence t = m.getDescription().getTitle(); if (t != null) Titles.heard(MusicListener.this, t.toString(), at, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
    }
    @Override public void onPlaybackStateChanged(PlaybackState s) {
      boolean now = on(s); String p = x.getPackageName(); film(); if (was && !now && cares(p) && away(p) && SystemClock.elapsedRealtime() > mineUntil) { Log.i(TAG, p + " was interrupted"); interrupted = p; mine(); x.getTransportControls().pause(); }
      if (now && p.equals(interrupted) && !away(p)) interrupted = null; if (now && !was) check(1500); was = now;
    }
  }
  /** The video that plays in this app, if it says so. */
  static String[] film(String pkg) { MusicListener m = me; if (m == null || cares(pkg)) return null; for (Ear e : m.ears.values()) { MediaMetadata d = e.x.getPackageName().equals(pkg) && on(e.x.getPlaybackState()) ? e.x.getMetadata() : null; CharSequence t = d == null ? null : d.getDescription().getTitle(); if (t == null || t.length() == 0) continue; String[] w = Titles.which(m, t.toString()); return w != null ? new String[]{w[0], w[1], pkg} : new String[]{t.toString(), "", pkg}; } return null; }
  /** Pauses everything that plays. Main thread. True when something did. */
  static boolean pause(String front) { MusicListener m = me; boolean did = false; if (m != null) for (Ear e : m.ears.values()) if (on(e.x.getPlaybackState())) { mine(); e.x.getTransportControls().pause(); did = true; } if (!did && front != null && Skips.films(front)) { did = true; Context c = Hub.get(m == null ? HomeActivity.ui().act : m).c; new Thread(() -> { if (!Hand.press(c, "Pause")) Bravia.press(c, "Pause"); }).start(); } return did; }
  /** What this app plays, and where it is: show, part, place, length. Null when it doesn't say, and for live TV. */
  static Object[] spot(String pkg) {
    MusicListener m = me; if (m == null || cares(pkg)) return null;
    for (Ear e : m.ears.values()) { PlaybackState s = e.x.getPlaybackState(); MediaMetadata d = e.x.getPackageName().equals(pkg) && on(s) ? e.x.getMetadata() : null; if (d == null) continue; long len = d.getLong(MediaMetadata.METADATA_KEY_DURATION), at = s.getPosition() + (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()); CharSequence t = d.getDescription().getTitle(), u = d.getDescription().getSubtitle(); if (t == null || t.length() == 0 || len < 240_000 || at < 60_000 || at > len) continue;
      String a = t.toString().trim(), b = u == null ? "" : u.toString().trim(); if (!b.isEmpty() && a.matches("(?i)(s\\d+|e\\d+|season \\d|episode \\d|ep\\.? ?\\d).*")) { String x = a; a = b; b = x; } return new Object[]{a, b.equals(a) ? "" : b, at, len}; } return null;
  }
  /** True while the person is in another app than home and the player itself. */
  private static boolean away(String p) { return !HomeActivity.showing && !p.equals(Hub.front); }

  /** Looks after this many milliseconds, or sooner if a look is already planned. Spotify reports many times a second, so a new report must never push it back. */
  private long due; private void check(long wait) { long t = SystemClock.uptimeMillis() + wait; if (due != 0 && due <= t) return; due = t; main.removeCallbacks(look); main.postAtTime(look, t); }
  /** What a player's sound looks like to Android, learned while it plays alone. Spotify's is known. */
  private final Map<String, Integer> look1 = new HashMap<>();
  private static int kind(AudioAttributes a) { return a.getUsage() * 16 + a.getContentType(); }
  /** 0: the TV is silent, 1: only other apps make sound, 2: this player can really be heard. */
  private int heard(String p) {
    if (Build.VERSION.SDK_INT < 26) return audio.isMusicActive() ? 2 : 0; int n = 0, last = 0; Integer mine = look1.get(p); if (mine == null && p.contains("spotify")) mine = AudioAttributes.USAGE_MEDIA * 16; boolean found = false;
    for (AudioPlaybackConfiguration c : audio.getActivePlaybackConfigurations()) { int u = c.getAudioAttributes().getUsage(); if (u != AudioAttributes.USAGE_MEDIA && u != AudioAttributes.USAGE_GAME && u != AudioAttributes.USAGE_UNKNOWN) continue; n++; last = kind(c.getAudioAttributes()); found |= mine != null && last == mine; }
    if (mine == null && n == 1 && !away(p)) { look1.put(p, last); return 2; } return n == 0 ? 0 : found || mine == null ? 2 : 1;
  }
  private int tries; private long silent; private String stuck;
  private final Runnable look = new Runnable() { @Override public void run() {
    due = 0;
    if (!ready) return; Ear e = null; for (Ear q : ears.values()) if (on(q.x.getPlaybackState()) && cares(q.x.getPackageName())) e = q; if (e == null) { silent = 0; tries = 0; return; }
    MediaController.PlaybackInfo i = e.x.getPlaybackInfo(); String p = e.x.getPackageName(); int h = heard(p);
    if (h == 2 || i != null && i.getPlaybackType() != MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL) { silent = 0; tries = 0; check(3000); return; }
    long t = SystemClock.elapsedRealtime(); if (silent == 0 || !p.equals(stuck)) { silent = t; stuck = p; check(700); return; } // a gap between two songs is shorter than this
    if (away(p)) { Log.i(TAG, "another app took the sound from " + p); interrupted = p; mine(); e.x.getTransportControls().pause(); silent = 0; return; }
    if (h == 1) { check(600); return; } if (tries >= 3) { Log.i(TAG, p + " stays silent"); return; } wake(e.x, tries++); silent = 0; check(3000);
  } };
  /** Only a real pause and play starts the sound again. */
  private void wake(MediaController x, int step) { Log.i(TAG, "waking " + x.getPackageName() + ", try " + (step + 1)); mine(); x.getTransportControls().pause(); main.postDelayed(() -> { mine(); Music.resume(x); }, 600); }
  /** Home or the player itself is in front again: the interrupted music goes on. */
  static void back(String front) {
    MusicListener m = me; String p = interrupted; if (m == null || p == null || front != null && !front.equals(p)) return; m.main.postDelayed(() -> { if (!p.equals(interrupted) || away(p)) return; for (Ear e : m.ears.values()) if (e.x.getPackageName().equals(p)) { interrupted = null; if (!on(e.x.getPlaybackState())) { Log.i(TAG, "music goes on: " + p); mine(); Music.resume(e.x); } else m.check(100); } m.check(3000); }, front == null ? 900 : 3000);
  }
}
