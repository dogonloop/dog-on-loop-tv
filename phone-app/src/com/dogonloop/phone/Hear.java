package com.dogonloop.phone;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import java.io.*;
import java.net.Socket;
import java.util.ArrayDeque;
/** Plays whatever the TV is playing on this phone, so headphones connected to the phone work for every app on the TV. Keeps going with the screen off. */
public class Hear extends Service {
  static volatile boolean on; static volatile String note = ""; static Tv tv; static Runnable changed = () -> { }; private static volatile int round; private final Handler ui = new Handler(Looper.getMainLooper()); private PowerManager.WakeLock awake; private android.net.wifi.WifiManager.WifiLock air, air2; private AudioManager audio; /** This phone has had the sound already, so it only asks to go on. */ private volatile boolean had; private Object asked;
  private final AudioManager.OnAudioFocusChangeListener focus = f -> { if (f == AudioManager.AUDIOFOCUS_LOSS || f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stopSelf(); };
  private final BroadcastReceiver pulled = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { stopSelf(); } };
  static void start(Context c, Tv t, Runnable r) { tv = t; changed = r; on = true; note = "Getting the TV's sound"; Intent i = new Intent(c, Hear.class); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); r.run(); }
  static void stop(Context c) { on = false; note = ""; c.stopService(new Intent(c, Hear.class)); }
  @Override public IBinder onBind(Intent i) { return null; }
  @Override public int onStartCommand(Intent i, int f, int id) {
    NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE); if (i != null && "stop".equals(i.getAction()) || tv == null) { front(n); stopSelf(); return START_NOT_STICKY; } front(n); audio = (AudioManager) getSystemService(AUDIO_SERVICE);
    if (awake == null) { awake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dog:hear"); awake.acquire(6 * 3_600_000L); air = ((android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(Build.VERSION.SDK_INT >= 29 ? android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY : android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "dog:hear"); air.acquire(); /* the first one only counts while the screen is on */ air2 = ((android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "dog:hear2"); air2.acquire(); registerReceiver(pulled, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); }
    if (Build.VERSION.SDK_INT >= 26) { AudioFocusRequest q = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(kind()).setOnAudioFocusChangeListener(focus, ui).build(); asked = q; audio.requestAudioFocus(q); } else audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
    int me = ++round; on = true; had = false; new Thread(() -> play(me), "hear").start(); return START_NOT_STICKY;
  }
  private static AudioAttributes kind() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build(); }
  private void front(NotificationManager n) {
    Notification.Builder b; if (Build.VERSION.SDK_INT >= 26) { NotificationChannel c = new NotificationChannel("hear", "TV sound on this phone", NotificationManager.IMPORTANCE_LOW); n.createNotificationChannel(c); b = new Notification.Builder(this, "hear"); } else b = new Notification.Builder(this);
    int fix = PendingIntent.FLAG_IMMUTABLE; b.setSmallIcon(R.drawable.i_ears).setContentTitle("TV sound on this phone").setContentText("Tap to open").setOngoing(true).setContentIntent(PendingIntent.getActivity(this, 1, new Intent(this, Main.class), fix)).addAction(new Notification.Action.Builder(null, "Stop", PendingIntent.getService(this, 2, new Intent(this, Hear.class).setAction("stop"), fix)).build());
    if (Build.VERSION.SDK_INT >= 29) startForeground(7, b.build(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(7, b.build());
  }
  private void say(String s) { note = s; ui.post(() -> changed.run()); }
  private static String line(InputStream in) throws IOException { StringBuilder b = new StringBuilder(); int c; while ((c = in.read()) >= 0 && c != '\n') if (c != '\r') b.append((char) c); if (c < 0 && b.length() == 0) throw new IOException("gone"); return b.toString(); }
  private void play(int me) {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); int miss = 0;
    while (on && me == round && miss < 60) {
      if (tv.playing() && lead(me)) { miss = 0; continue; } if (!on || me != round) break;
      try (Socket s = tv.ears("/ears", had)) {
        BufferedInputStream in = new BufferedInputStream(s.getInputStream(), 1 << 16); String l = line(in); if (l.contains(" 410")) break; if (l.contains(" 409")) { say("Press Allow on the TV"); miss++; Thread.sleep(1500); continue; } if (!l.contains(" 200")) throw new IOException(l); boolean parts = false; for (String h; !(h = line(in)).isEmpty(); ) if (h.equals("X-Sound: v2")) parts = true;
        miss = 0; had = true; Ring q = new Ring(); boolean p = parts; Thread feeder = new Thread(() -> { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); try { feed(in, q, p); } catch (IOException e) { /* the line broke */ } finally { q.end(); } }, "hear-in"); feeder.start(); say("Playing on this phone"); flow(q, me);
      } catch (Exception e) { if (!on || me != round) break; miss++; say("Connecting to the TV's sound"); try { Thread.sleep(400); } catch (InterruptedException x) { break; } }
    }
    if (me == round) ui.post(this::stopSelf);
  }
  // ---- the TV's sound, live
  /** Two seconds of sound, two channels. The network fills it whenever something arrives, the player empties it evenly. */
  private static final class Ring {
    static final int SIZE = 1 << 17; private final short[] d = new short[SIZE * 2]; private long in; private double out; volatile int rate = 48000; private boolean over;
    synchronized void add(short[] x, int frames) { if (in + frames - (long) out > SIZE - 8) out = in + frames - SIZE / 2.; for (int i = 0; i < frames; i++, in++) { int k = (int) (in & SIZE - 1) * 2; d[k] = x[i * 2]; d[k + 1] = x[i * 2 + 1]; } notifyAll(); }
    synchronized void end() { over = true; notifyAll(); } synchronized boolean over() { return over; } synchronized int fill() { return (int) (in - (long) out); } synchronized void skip(int frames) { out += frames; } synchronized void waits(long ms) throws InterruptedException { if (!over) wait(ms); }
    /** Takes frames at a speed that is nearly one. Between two samples it follows a smooth curve, so nobody hears the difference. */
    synchronized void take(short[] x, int frames, double speed) { for (int i = 0; i < frames; i++, out += speed) { long n = (long) out; float f = (float) (out - n); for (int c = 0; c < 2; c++) { float a = at(n - 1, c), b = at(n, c), e = at(n + 1, c), g = at(n + 2, c), v = b + .5f * f * (e - a + f * (2 * a - 5 * b + 4 * e - g + f * (3 * (b - e) + g - a))); x[i * 2 + c] = (short) Math.max(-32768, Math.min(32767, Math.round(v))); } } }
    private float at(long n, int c) { return n < 0 ? 0 : d[(int) (n & SIZE - 1) * 2 + c]; }
  }
  /** Turns what arrives into sound: small pieces of different kinds from newer TVs, or a plain stream from older ones. */
  private void feed(InputStream in, Ring q, boolean parts) throws IOException {
    byte[] b = new byte[1 << 16]; short[] x = new short[1 << 17]; float low = 0, env = 0, gate = 1, lift = 1, now = 1; if (!parts) while (true) { full(in, b, 960); for (int i = 0; i < 480; i++) x[i] = (short) (b[i * 2] & 255 | b[i * 2 + 1] << 8); q.add(x, 240); }
    while (true) {
      full(in, b, 3); int kind = b[0], n = (b[1] & 255) << 8 | b[2] & 255; switch (kind) {
        case 1: full(in, b, n); for (int i = 0; i < n; i++) { float v = ((b[i] & 255) - 128) * 256f; now += (lift - now) * .002f; env = Math.max(Math.abs(v), env * .9997f); gate += ((env < 420 ? 0 : env < 1100 ? .5f : 1) - gate) * .0015f; low += (v * now * gate - low) * .86f; /* the hiss of 8 bits goes when nothing else is there */ x[i * 2] = x[i * 2 + 1] = (short) Math.max(-32768, Math.min(32767, low)); } q.add(x, n); break;
        case 2: full(in, b, n * 4); for (int i = 0; i < n * 2; i++) x[i] = (short) (b[i * 2] & 255 | b[i * 2 + 1] << 8); q.add(x, n); break;
        case 3: java.util.Arrays.fill(x, 0, n * 2, (short) 0); q.add(x, n); break;
        case 4: lift = (float) Math.pow(10, -6 * n / 20.); break; case 5: say("This TV keeps the sound of this app to itself"); break; case 6: q.rate = n * 10; break; default: throw new IOException("lost the thread");
      }
    }
  }
  /** Plays evenly, whatever the Wi-Fi does. It keeps a small reserve: more after a stumble, slowly less when all is calm. Too much or too little is evened out by playing a trace faster or slower. */
  private void flow(Ring q, int me) throws InterruptedException {
    AudioTrack t = null; int rate = 0, step = 0, want = 0; short[] x = null; boolean filling = true; int soft = 0; double mean = 0; long calm = SystemClock.elapsedRealtime(), told = calm; short l = 0, r = 0; int dry = 0; long dryAt = 0; try { while (on && me == round && !tv.playing()) {
      if (t == null || rate != q.rate) { if (t != null) t.release(); int was = rate; rate = q.rate; step = rate / 100; want = was == 0 ? rate * 9 / 100 : (int) ((long) want * rate / was); x = new short[step * 2]; int small = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT); t = new AudioTrack.Builder().setAudioAttributes(kind()).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(Math.max(small, rate * 6 / 100 * 4)).build(); t.play(); filling = true; }
      int fill = q.fill(); long now = SystemClock.elapsedRealtime(); if (filling) { if (dryAt > 0 && fill > step) { want = (int) Math.min(rate * 45L / 100, Math.max(want, (now - dryAt) * rate / 1000 + rate / 9)); dryAt = 0; } /* now it knows how long this Wi-Fi can pause */ if (fill < want) { if (q.over()) return; for (int i = 0; i < step; i++) { l *= .97f; r *= .97f; x[i * 2] = l; x[i * 2 + 1] = r; } t.write(x, 0, step * 2); continue; } filling = false; mean = fill; soft = 0; }
      if (fill < step + 4) { filling = true; dry++; dryAt = now; want = Math.min(rate * 45 / 100, want * 3 / 2 + rate / 50); calm = now; continue; } // dry: a soft end, a larger reserve, and a soft start
      if (now - calm > 20_000) { calm = now; want = Math.max(rate * 7 / 100, want - rate / 200); } mean += (fill - mean) * .02; if (fill > want + rate * 4 / 10) { q.skip(fill - want); mean = want; soft = 0; } // a long pause is over and everything came at once: back to now
      double speed = 1 + Math.max(-.004, Math.min(.004, (mean - want) / rate * .12)); q.take(x, step, speed); if (soft < 480) for (int i = 0; i < step; i++, soft++) { float g = Math.min(1, soft / 480f); x[i * 2] *= g; x[i * 2 + 1] *= g; } l = x[step * 2 - 2]; r = x[step * 2 - 1]; t.write(x, 0, step * 2);
      if (now - told > 5000) { told = now; exact = String.format(java.util.Locale.ROOT, "live: %d ms in reserve, wants %d, speed %.4f, dry %d times, %d Hz", fill * 1000L / rate, want * 1000L / rate, speed, dry, rate); android.util.Log.i("Hear", exact); }
    } } finally { if (t != null) t.release(); }
  }
  /** How far the sound is off right now, for the curious and for tests. */ static volatile String exact = "";
  private static final class Piece { long at; int rate, from; byte[] pcm; }
  /**
   * A film from this app. The TV sends its sound early and says which moment the picture shows. This phone knows when a sample it writes now will really
   * leave the headphones, so every piece is played when its picture is there. False when the TV has no film of ours.
   */
  private boolean lead(int me) {
    AudioTrack a = null; Object lock = new Object(); ArrayDeque<Piece> q = new ArrayDeque<>(); long[] clock = new long[2]; boolean[] go = {false, false}; float[] speed = {1}; long[] off = {0, Long.MAX_VALUE, 0};
    try (Socket s = tv.ears("/lead", had)) {
      BufferedInputStream raw = new BufferedInputStream(s.getInputStream(), 1 << 17); String l = line(raw); if (l.contains(" 410")) { on = false; return true; } if (!l.contains(" 200")) { Thread.sleep(300); return false; } while (!line(raw).isEmpty()) { /* the rest of the greeting */ } DataInputStream in = new DataInputStream(raw); DataOutputStream out = new DataOutputStream(s.getOutputStream());
      had = true; new Thread(() -> { // what the TV says
        try { while (true) switch (in.readByte()) {
          case 1: { Piece p = new Piece(); p.at = in.readLong(); p.rate = in.readInt(); p.pcm = new byte[in.readInt()]; in.readFully(p.pcm); synchronized (lock) { q.add(p); while (q.size() > 400) q.poll(); lock.notifyAll(); } break; }
          case 2: { long t = in.readLong(), m = in.readLong(); boolean g = in.readBoolean(); float v = in.readFloat(); synchronized (lock) { clock[0] = t; clock[1] = m; go[0] = g; speed[0] = v; lock.notifyAll(); } break; }
          case 3: synchronized (lock) { q.clear(); go[0] = false; } break;
          case 4: { long mine = in.readLong(), theirs = in.readLong(), now = System.nanoTime(), trip = now - mine; synchronized (lock) { if (trip < off[1] + 400_000 || now - off[2] > 20_000_000_000L) { off[0] = theirs - mine - trip / 2; off[1] = Math.min(trip, off[1] == Long.MAX_VALUE || now - off[2] > 20_000_000_000L ? trip : off[1]); off[2] = now; } } break; }
          default: throw new IOException("lost the thread");
        } } catch (IOException e) { synchronized (lock) { go[1] = true; lock.notifyAll(); } }
      }, "lead-in").start();
      Thread beat = new Thread(() -> { try { for (int i = 0; ; i++) { synchronized (out) { out.writeLong(System.nanoTime()); out.flush(); } Thread.sleep(i < 12 ? 60 : 900); } } catch (Exception e) { /* over */ } }, "lead-clock"); beat.start();
      int rate = 0, step = 0; long written = 0, looked = 0, heard = 0; AudioTimestamp ts = new AudioTimestamp(); double late = 0, slip = 0; boolean known = false; long since = 0; byte[] silence = null, block = null; say("Playing on this phone"); int quiet = 0;
      while (on && me == round) {
        Piece p; long t0, m0; boolean g; float v; long d; synchronized (lock) { if (go[1]) break; if (q.isEmpty() || !go[0] || off[1] == Long.MAX_VALUE) { lock.wait(40); if (go[1]) break; } p = q.peek(); t0 = clock[0]; m0 = clock[1]; g = go[0]; v = speed[0]; d = off[0]; }
        if (!g || p == null || off[1] == Long.MAX_VALUE) { if (a != null && ++quiet > 2 && a.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) { a.pause(); a.flush(); written = 0; known = false; } continue; } quiet = 0;
        if (a == null || p.rate != rate) { if (a != null) a.release(); rate = p.rate; step = rate / 100; int small = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT); a = new AudioTrack.Builder().setAudioAttributes(kind()).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(Math.max(small, rate / 8 * 4)).build(); silence = new byte[step * 4]; block = new byte[step * 4]; written = 0; known = false; }
        if (a.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) { a.play(); written = 0; known = false; late = 0; } if (Math.abs(a.getPlaybackParams().getSpeed() - v) > .01f) a.setPlaybackParams(new PlaybackParams().setSpeed(v).setPitch(1));
        long now = System.nanoTime(); double hz = rate * v; if (now - looked > 90_000_000L) { looked = now; if (a.getTimestamp(ts) && ts.framePosition > 0 && now - ts.nanoTime < 1_000_000_000L) { heard = ts.nanoTime - (long) (ts.framePosition * 1e9 / hz); known = true; } } // when this track's first sample left the headphones
        if (!known) { a.write(silence, 0, silence.length); written += step; since = written; continue; } boolean start = written - since < rate * 2L; // in the first two seconds it jumps into place, later it only glides
        long out0 = heard + (long) (written * 1e9 / hz), want = m0 + (long) ((out0 + d - t0) / 1000. * v) + LAMP * 1000L, have = p.at + p.from / 4 * 1_000_000L / rate, err = have - want;
        if (err > (start ? 7_000 : 45_000)) { int n = (int) Math.min(step, Math.max(1, err * rate / 1_000_000)); a.write(silence, 0, n * 4); written += n; late = 0; continue; } // too early: wait a little
        if (err < (start ? -7_000 : -45_000)) { long skip = -err * rate / 1_000_000; synchronized (lock) { while (skip > 0 && (p = q.peek()) != null) { int n = (int) Math.min(skip, (p.pcm.length - p.from) / 4); p.from += n * 4; skip -= n; if (p.from >= p.pcm.length) q.poll(); } } late = 0; continue; } // too late: jump ahead
        late += (err - late) * .06; slip += Math.max(-.006, Math.min(.006, -late / 1e6 * .5)) * step; int take = step + (int) slip; slip -= (int) slip; // the last millisecond is closed by taking a few samples more or less, which nobody hears
        byte[] b = new byte[take * 4]; int n = 0; synchronized (lock) { while (n < b.length && (p = q.peek()) != null) { int k = Math.min(b.length - n, p.pcm.length - p.from); System.arraycopy(p.pcm, p.from, b, n, k); n += k; p.from += k; if (p.from >= p.pcm.length) q.poll(); } } if (take == step) a.write(b, 0, b.length); else { for (int i = 0; i < step; i++) { double x = i * (take - 1) / (double) (step - 1); int i0 = (int) x, i1 = Math.min(take - 1, i0 + 1); double f = x - i0; for (int c = 0; c < 2; c++) { int y0 = (short) (b[i0 * 4 + c * 2] & 255 | b[i0 * 4 + c * 2 + 1] << 8), y1 = (short) (b[i1 * 4 + c * 2] & 255 | b[i1 * 4 + c * 2 + 1] << 8), z = (int) (y0 + (y1 - y0) * f); block[i * 4 + c * 2] = (byte) z; block[i * 4 + c * 2 + 1] = (byte) (z >> 8); } } a.write(block, 0, block.length); } written += step;
        exact = String.format(java.util.Locale.ROOT, "off by %.1f ms, way to the ears %d ms, clock %.1f ms, %d pieces ahead", late / 1000, (out0 - now) / 1_000_000, off[1] / 1e6, q.size()); if (written % (rate * 2L) < step) android.util.Log.i("Hear", exact);
      } beat.interrupt();
    } catch (Exception e) { android.util.Log.i("Hear", "lead ended: " + e); try { Thread.sleep(200); } catch (InterruptedException x) { return true; } } finally { if (a != null) a.release(); }
    return on && me == round;
  }
  /** A TV shows a picture a little after it was handed over. */ private static final int LAMP = -60;
  private static void full(InputStream in, byte[] b, int all) throws IOException { for (int n = 0; n < all; ) { int k = in.read(b, n, all - n); if (k < 0) throw new IOException("gone"); n += k; } }
  @Override public void onDestroy() { on = false; note = ""; round++; if (audio != null) if (Build.VERSION.SDK_INT >= 26 && asked != null) audio.abandonAudioFocusRequest((AudioFocusRequest) asked); else audio.abandonAudioFocus(focus); if (awake != null) { if (awake.isHeld()) awake.release(); air.release(); air2.release(); unregisterReceiver(pulled); awake = null; } ui.post(() -> changed.run()); super.onDestroy(); }
}
