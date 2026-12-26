package com.dogonloop.playerone;
import android.content.Context;
import android.media.audiofx.*;
import java.io.OutputStream;
/** The TV's sound for a phone while the TV itself is muted. Android's sound meter hears the mix before the volume, in short overlapping pieces, which are joined here without gaps. */
final class Scope {
  private static final int JOIN = 160, RATE = 48; private static volatile int turn; private static volatile boolean ours;
  static boolean on() { return ours; }
  /** The other way of listening takes over. */ static void stop(Context c) { synchronized (Scope.class) { turn++; if (ours) back(c); } }
  private static volatile String owner = ""; /** Whether another phone has taken the sound since. Then the first one stops instead of snatching it back. */ static boolean lost(String who) { return ours && !owner.equals(who); }
  static int turn() { return turn; }
  /** A phone takes over the sound: the TV goes silent and remembers how loud it was. */
  static int take(Context c, String who) { Tap.stop(c); Hub h = Hub.get(c); int me; synchronized (Scope.class) { me = ++turn; owner = who; if (!ours) { Tap.before = h.really(); ours = true; h.prefs.edit().putBoolean("mutedFor", true).commit(); h.muteNow(true); } } h.ui.post(h.changed); return me; }
  static void give(Context c, int me) { synchronized (Scope.class) { if (me == turn) back(c); } }
  static void stream(Context c, java.net.Socket s, String who) throws Exception {
    int me = take(c, who); s.setTcpNoDelay(true); s.setSoTimeout(0); s.setSendBufferSize(1 << 14); Visualizer v = null; LoudnessEnhancer up = null; android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
    try {
      try { up = new LoudnessEnhancer(0); up.setTargetGain(600); up.setEnabled(true); } catch (RuntimeException e) { up = null; /* a little less clear then */ }
      v = new Visualizer(0); v.setEnabled(false); v.setCaptureSize(Visualizer.getCaptureSizeRange()[1]); v.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED); v.setEnabled(true); int n = v.getCaptureSize(); byte[] a = new byte[n], b = new byte[n], out = new byte[n * 4]; OutputStream o = s.getOutputStream();
      o.write(("HTTP/1.1 200 OK\r\nContent-Type: audio/L16;rate=48000;channels=2\r\nX-Sound: silent\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.flush(); v.getWaveForm(a); long last = System.nanoTime(), fed = last; float low = 0;
      while (me == turn) {
        Thread.sleep(4); if (v.getWaveForm(b) != Visualizer.SUCCESS) throw new IllegalStateException("the meter stopped"); long t = System.nanoTime(); int due = (int) Math.min(n, (t - last) * RATE / 1_000_000), best = -1;
        for (int d = 0; d <= n - JOIN; d++) { int p = n - d - JOIN; if (best >= 0 && Math.abs(d - due) >= Math.abs(best - due)) { if (d > due) break; continue; } int k = JOIN - 1; while (k >= 0 && b[p + k] == a[n - JOIN + k]) k--; if (k < 0) best = d; }
        if (best == 0) { if (t - fed > 60_000_000L) { java.util.Arrays.fill(out, (byte) 0); o.write(out, 0, 480 * 4); fed = t; } continue; } // nothing new: the app is paused
        int fresh = best < 0 ? Math.min(n, Math.max(due, 64)) : best, at = n - fresh; for (int i = 0; i < fresh; i++) { low += (((b[at + i] & 255) - 128) * 250f - low) * .82f; short x = (short) Math.max(-32768, Math.min(32767, low)); out[i * 4] = out[i * 4 + 2] = (byte) x; out[i * 4 + 1] = out[i * 4 + 3] = (byte) (x >> 8); }
        o.write(out, 0, fresh * 4); byte[] q = a; a = b; b = q; last = fed = t;
      }
    } finally { if (v != null) { v.setEnabled(false); v.release(); } if (up != null) { up.setEnabled(false); up.release(); } give(c, me); }
  }
  /** Gives the sound back to the TV. */
  static void back(Context c) { Hub h = Hub.get(c); if (ours) { ours = false; int v = Tap.before; Tap.before = -1; if (v > 0) { h.force(v); h.muteNow(false); } } h.prefs.edit().remove("mutedFor").apply(); h.ui.post(h.changed); }
}
