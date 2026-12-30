package com.dogonloop.playerone;
import android.content.*;
import android.os.*;
import android.widget.Toast;
/**
 * Good night: the sound gets quieter and the picture darker, so slowly that nobody notices, and then the TV switches itself off.
 * Whoever is still awake just turns the volume up. Afterwards everything is as loud and as bright as before.
 */
final class Night {
  static final int[] AFTER = {15, 30, 45, 60, 90}; /** At the end of the video that a phone has sent. */ static final int FILM = 0;
  private static final Handler h = new Handler(Looper.getMainLooper()); private static final int STEP = 4000; private static long end, fade; private static boolean film, warned, down; private static int from = -1, last = -1;
  /** 1 is the normal brightness. Dim multiplies with it. */ static volatile float light = 1;

  static boolean on() { return end > 0 || film; }
  /** For the tile, the phone and the settings. */ static String words() { if (!on()) return ""; if (film) return "After this video"; long m = Math.max(1, Math.round((end - SystemClock.elapsedRealtime()) / 60_000.0)); return "Off in " + m + " min"; }
  /** Main thread. */ static void start(Context x, int minutes) { Context c = x.getApplicationContext(); clear(c); if (minutes == FILM && Cinema.showing()) film = true; else { long all = Math.max(1, minutes == FILM ? 30 : minutes) * 60_000L; end = SystemClock.elapsedRealtime() + all; fade = Math.min(10 * 60_000L, all / 2); } warned = false; Dim.ask(Hub.get(c)); h.removeCallbacksAndMessages(null); h.postDelayed(() -> tick(c), STEP); Hub.get(c).changed.run(); }
  static void stop(Context x) { Context c = x.getApplicationContext(); boolean was = on(); clear(c); if (was) Hub.get(c).changed.run(); }
  /** Everything as it was. */
  private static void clear(Context c) { h.removeCallbacksAndMessages(null); end = 0; film = down = false; Hub b = Hub.get(c); if (from >= 0 && Tap.before < 0 && !b.muted && b.really() <= Math.max(last, 0)) b.force(from); /* a TV that somebody has muted stays muted */ from = last = -1; b.prefs.edit().remove("nightFrom").apply(); if (light != 1) { light = 1; Dim.apply(c); } }
  /** The app was closed in the middle of it: the TV must not stay quiet. */ static void mend(Context c) { Hub b = Hub.get(c); int v = b.prefs.getInt("nightFrom", -1); if (v < 0) return; b.prefs.edit().remove("nightFrom").apply(); if (Tap.before < 0 && !b.muted && b.prefs.getInt("silentFrom", 0) == 0 && b.really() < v) b.force(v); }

  private static void tick(Context c) {
    if (!on()) return; Hub b = Hub.get(c); if (!b.awake()) { clear(c); b.changed.run(); return; } if (film) { if (!Cinema.showing()) { film = false; end = SystemClock.elapsedRealtime() + 60_000; fade = 60_000; } h.postDelayed(() -> tick(c), STEP); return; }
    long left = end - SystemClock.elapsedRealtime(); if (left <= 0) { off(c); return; }
    if (left < fade) { float k = left / (float) fade; boolean lent = Tap.before >= 0 || b.muted; int now = b.really(); if (!lent) { if (from < 0) { from = now; last = now; b.prefs.edit().putInt("nightFrom", now).apply(); } if (now > last) { String s = "Staying awake. Good night is off"; from = -1; clear(c); say(c, s); b.changed.run(); return; } int v = Math.max(from > 0 ? 1 : 0, Math.round(from * (.15f + .85f * k))); if (v < now) b.force(v); last = Math.min(now, v); } light = .22f + .78f * k; Dim.apply(c); }
    if (left < 60_000 && !warned) { warned = true; say(c, "Switching off in a minute. Turn the volume up to stay awake"); } if (left > 60_000) b.ui.post(b.changed); h.postDelayed(() -> tick(c), Math.min(STEP, Math.max(200, left)));
  }
  /** The video from the phone is over, or its next episode would start now. True when nothing more should play. */
  static boolean over(Context c) { if (!film) return false; film = false; end = SystemClock.elapsedRealtime() + 20_000; fade = 20_000; h.removeCallbacksAndMessages(null); h.post(() -> tick(c.getApplicationContext())); return true; }
  private static void say(Context c, String s) { if (HomeActivity.showing) HomeActivity.note(s); else Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }
  /** Whatever plays stops first, so it goes on tomorrow where it was. A TV that doesn't let itself be switched off gets a black screen. */
  private static void off(Context c) {
    if (down) return; down = true; end = 1; Hub b = Hub.get(c); if (Cinema.showing()) Cinema.tell("pause", ""); Music m = Music.now(c); if (m != null && m.playing) try { MusicListener.mine(); m.player.getTransportControls().pause(); } catch (RuntimeException e) { /* it has no such button */ }
    new Thread(() -> { SystemClock.sleep(700); if (!Bravia.press(c, "Off")) Hand.press(c, "Off"); SystemClock.sleep(6000); h.post(() -> { Runnable back = () -> { clear(c); b.changed.run(); }; if (!b.awake()) { back.run(); return; } Apps.start(c, new Intent(c, HomeActivity.class).putExtra("go", "black")); /* first the app has to be gone, then the volume may come back */ h.postDelayed(back, 4000); }); }, "Good night").start();
  }
}
