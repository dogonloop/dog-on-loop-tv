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
  static int take(Context c, String who) { return take(c, who, true); }
  /** quiet: this app mutes the TV. The digital way does that by itself, and would hear nothing from a muted TV. */
  private static int take(Context c, String who, boolean quiet) { Tap.stop(c); Hub h = Hub.get(c); int me; synchronized (Scope.class) { me = ++turn; owner = who; if (!ours) { Tap.before = silent(h) ? h.prefs.getInt("silentFrom", 0) : h.really(); ours = true; h.prefs.edit().putBoolean("mutedFor", true).remove("silentFrom").commit(); if (quiet) h.muteNow(true); else h.force(1); /* nearly nothing, until the speakers are out of it */ } } h.ui.post(h.changed); return me; }
  static void give(Context c, int me) { synchronized (Scope.class) { if (me == turn) back(c); } }
  /** Pieces of sound on their way to the phone. When the Wi-Fi pauses for a moment they wait here, and nothing is lost. */
  private static final class Queue { private final java.util.ArrayDeque<byte[]> q = new java.util.ArrayDeque<>(); private int frames; private boolean over; synchronized void put(int kind, int n, byte[] d, int from, int len) { byte[] b = new byte[3 + len]; b[0] = (byte) kind; if (kind > NOTHING) { b[1] = (byte) (n >> 8); b[2] = (byte) n; q.add(b); notifyAll(); return; } b[1] = (byte) (n >> 8); b[2] = (byte) n; if (len > 0) System.arraycopy(d, from, b, 3, len); q.add(b); frames += n; while (frames > 48 * 1500 && q.size() > 1) { byte[] x = q.peek(); if (x[0] > NOTHING) break; q.poll(); frames -= (x[1] & 255) << 8 | x[2] & 255; } notifyAll(); } synchronized byte[] take() throws InterruptedException { while (q.isEmpty() && !over) wait(400); byte[] b = q.poll(); if (b != null && b[0] <= NOTHING) frames -= (b[1] & 255) << 8 | b[2] & 255; return b; } synchronized void end() { over = true; notifyAll(); } }
  static final int MONO8 = 1, STEREO16 = 2, NOTHING = 3, GAIN = 4, DEAF = 5, SPEED = 6;
  /** For newer phones: the best sound this TV gives away, in small numbered pieces. */
  static void feed(Context c, java.net.Socket s, String who) throws Exception {
    boolean way = android.os.Build.VERSION.SDK_INT >= 31 && Hand.ready(); int me = take(c, who, !way); java.net.Socket digital = way ? Hand.sound(c) : null; if (way && digital == null) Hub.get(c).muteNow(true); /* the speakers are quiet before anything else happens, and stay so whatever breaks */ s.setTcpNoDelay(true); s.setSoTimeout(0); try { s.setTrafficClass(0xB8); } catch (Exception e) { /* only a wish */ } Queue q = new Queue();
    Thread ear = new Thread(() -> { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); try { if (digital != null) wire(digital, q, me); else meter(c, q, me); } catch (Exception e) { android.util.Log.i("Scope", "ended: " + e); } finally { q.end(); } }, "Ear");
    try { OutputStream o = new java.io.BufferedOutputStream(s.getOutputStream(), 1 << 13); o.write(("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nX-Sound: v2\r\nX-Way: " + (digital != null ? "digital" : "meter") + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.flush(); ear.start(); for (byte[] b; me == turn && (b = q.take()) != null; ) { o.write(b); o.flush(); } }
    finally { q.end(); if (digital != null && me == turn) Hub.get(c).muteNow(true); /* first silence, then the speakers get the line back */ try { if (digital != null) digital.close(); } catch (java.io.IOException e) { /* closed */ } leave(c, me); }
  }
  private static void wire(java.net.Socket d, Queue q, int me) throws Exception { java.io.InputStream in = d.getInputStream(); d.setSoTimeout(0); byte[] b = new byte[480 * 4]; while (me == turn) { int n = 0; for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k; if (n < b.length) return; q.put(STEREO16, 480, b, 0, n); } }
  /** The sound meter: one channel with 8 bits. It gives what was playing in the last 21 ms, so it is asked every few milliseconds, and each new piece is laid exactly onto the end of the one before. Quiet scenes are lifted before they are measured, and the phone lowers them again: that leaves less noise. */
  private static void meter(Context c, Queue q, int me) throws Exception {
    Visualizer v = null; LoudnessEnhancer up = null; try {
      try { up = new LoudnessEnhancer(0); up.setTargetGain(0); up.setEnabled(true); } catch (RuntimeException e) { up = null; }
      v = new Visualizer(0); v.setEnabled(false); v.setCaptureSize(Visualizer.getCaptureSizeRange()[1]); v.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED); v.setEnabled(true); boolean heard = false, deaf = false; android.media.AudioManager am = (android.media.AudioManager) c.getSystemService(Context.AUDIO_SERVICE); long mute = System.nanoTime(); int hz = Math.max(8000, v.getSamplingRate() / 1000), n = v.getCaptureSize(), lift = 0, top = 0, calm = 0; if (n <= JOIN + FADE) throw new IllegalStateException("too short"); byte[] a = new byte[n], b = new byte[n], tail = new byte[FADE], out = new byte[n]; java.util.Arrays.fill(tail, (byte) 128); q.put(SPEED, hz / 10, null, 0, 0); v.getWaveForm(a); long last = System.nanoTime(), fed = last, looked = last;
      while (me == turn) {
        Thread.sleep(3); if (v.getWaveForm(b) != Visualizer.SUCCESS) throw new IllegalStateException("the meter stopped"); long t = System.nanoTime(); int due = (int) Math.min(n - FADE, (t - last) * hz / 1_000_000_000L), best = -1;
        for (int d = 0; d <= n - JOIN; d++) { int p = n - d - JOIN; if (best >= 0 && Math.abs(d - due) >= Math.abs(best - due)) { if (d > due) break; continue; } int k = JOIN - 1; while (k >= 0 && b[p + k] == a[n - JOIN + k]) k--; if (k < 0) best = d; }
        if (best == 0) { if (t - fed > 30_000_000L) { int w = (int) Math.min(9600, (t - fed) * hz / 1_000_000_000L); q.put(NOTHING, w, null, 0, 0); fed = last = t; } continue; } // nothing new: the app is paused
        int fresh = Math.min(n - FADE, best < 0 ? Math.max(due, 64) : best), at = n - fresh - FADE; System.arraycopy(b, at, out, 0, fresh); if (best < 0) for (int i = 0; i < Math.min(FADE, fresh); i++) out[i] = (byte) (((tail[i] & 255) * (FADE - i) + (out[i] & 255) * i) / FADE); // a piece is missing: the two ends melt into each other instead of clicking
        System.arraycopy(b, n - FADE, tail, 0, FADE); q.put(MONO8, fresh, out, 0, fresh); byte[] x = a; a = b; b = x; last = fed = t; int now = 0; for (int i = 0; i < fresh; i++) now = Math.max(now, Math.abs((out[i] & 255) - 128)); if (now > 1) heard = true; if (!heard && !deaf && t - mute > 1_500_000_000L) { if (am.isMusicActive()) { deaf = true; q.put(DEAF, 0, null, 0, 0); android.util.Log.i("Scope", "this TV shares nothing while it is muted, and it stays muted"); } else mute = t; } top = Math.max(top, now); calm = now < 8 ? calm + fresh : 0;
        if (up != null && t - looked > 3_000_000_000L) { int to = top > 112 ? Math.max(0, lift - 1) : top < 26 && lift < 2 ? lift + 1 : lift; if (to != lift && (to < lift || calm > 1500)) { up.setTargetGain(to * 600); lift = to; q.put(GAIN, to, null, 0, 0); looked = t; top = 0; } else if (to == lift) { looked = t; top = 0; } }
      }
    } finally { if (v != null) { v.setEnabled(false); v.release(); } if (up != null) { up.setEnabled(false); up.release(); } }
  }
  private static final int FADE = 96;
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
  /**
   * The phone is gone: it has stopped, lost its Wi-Fi, or its headphones were pulled out. The TV stays silent. Nobody around should suddenly hear what is on,
   * so its sound only comes back when somebody turns it up or asks for it.
   */
  static void leave(Context c, int me) { Hub h = Hub.get(c); synchronized (Scope.class) { if (me != turn || !ours) return; ours = false; int v = Tap.before; Tap.before = -1; h.prefs.edit().putInt("silentFrom", Math.max(0, v)).commit(); if (h.really() > 0) h.muteNow(true); } h.ui.post(h.changed); if (h.prefs.getInt("silentFrom", 0) > 0) HomeActivity.note("The TV stays silent. Volume up brings the sound back"); }
  /** Silent because a phone was listening, and nobody has turned it up since. */ static boolean silent(Hub h) { if (h.prefs.getInt("silentFrom", 0) <= 0) return false; if (h.really() == 0) return true; if (!ours) h.prefs.edit().remove("silentFrom").remove("mutedFor").apply(); return false; }
  /** Somebody wants to hear the TV again, as loud as it was. */ static void loud(Hub h) { int v = h.prefs.getInt("silentFrom", 0); h.prefs.edit().remove("silentFrom").remove("mutedFor").apply(); if (v > 0) h.force(v); h.muteNow(false); h.ui.post(h.changed); }
  /** Gives the sound back to the TV. */
  static void back(Context c) { Hub h = Hub.get(c); if (ours) { ours = false; int v = Tap.before; Tap.before = -1; if (v > 0) { h.force(v); h.muteNow(false); } } h.prefs.edit().remove("mutedFor").apply(); h.ui.post(h.changed); }
}
