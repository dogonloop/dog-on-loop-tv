package com.dogonloop.playerone;
import android.app.Activity;
import android.content.*;
import android.media.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.net.Socket;
import java.nio.ByteBuffer;
/** The phone's screen, live. The phone sends H.264 pictures and its sound over one line, and every picture is shown the moment it is ready. */
public class Mirror extends Activity implements SurfaceHolder.Callback {
  private static volatile Mirror me; private static volatile Surface target; private static volatile Socket line; private static final Object door = new Object(); private static volatile int wide = 1920, high = 1080;
  @Override protected void onCreate(Bundle b) { super.onCreate(b); me = this; getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); SurfaceView v = new SurfaceView(this); v.getHolder().addCallback(this); v.setBackgroundColor(0); setContentView(v); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); if (line == null) finish(); }
  @Override public void surfaceCreated(SurfaceHolder h) { } @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int k) { synchronized (door) { target = h.getSurface(); door.notifyAll(); } } @Override public void surfaceDestroyed(SurfaceHolder h) { synchronized (door) { target = null; } hang(); }
  @Override protected void onStop() { super.onStop(); hang(); finish(); Hub.uncovered(this); } @Override protected void onDestroy() { if (me == this) me = null; super.onDestroy(); }
  @Override public boolean onKeyDown(int k, KeyEvent e) { if (k == KeyEvent.KEYCODE_BACK) { hang(); finish(); return true; } return super.onKeyDown(k, e); }
  static boolean showing() { return me != null && line != null; }
  private static void hang() { Socket s = line; line = null; if (s != null) try { s.close(); } catch (IOException e) { /* closed */ } }

  /** One phone at a time; a newer one takes over. Blocks until the phone stops. */
  static void run(PhoneService c, Socket s, InputStream raw) throws IOException {
    hang(); line = s; s.setTcpNoDelay(true); s.setSoTimeout(6000); s.setReceiveBufferSize(1 << 19); OutputStream o = s.getOutputStream(); if (!Hub.get(c).awake()) c.wake(); Music.makeRoom(c); if (!Apps.start(c, new Intent(c, Mirror.class))) { o.write(0); return; } o.write("HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n".getBytes("UTF-8")); o.flush();
    DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 1 << 17)); MediaCodec v = null; AudioTrack a = null; Thread out = null; boolean[] live = {true}; byte[] b = new byte[1 << 19];
    try {
      Surface t; synchronized (door) { long end = SystemClock.elapsedRealtime() + 6000; while ((t = target) == null && SystemClock.elapsedRealtime() < end) door.wait(200); } if (t == null) return;
      while (line == s) {
        int kind = in.readUnsignedByte(), n = in.readInt(); long at = in.readLong(); if (n < 0 || n > 6_000_000) return; if (n > b.length) b = new byte[n]; in.readFully(b, 0, n);
        if (kind == 0) { wide = b[0] << 8 & 0xFF00 | b[1] & 255; high = b[2] << 8 & 0xFF00 | b[3] & 255; int rate = (b[4] & 255) << 16 | (b[5] & 255) << 8 | b[6] & 255; if (rate > 0) { int size = Math.max(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT), rate / 12 * 4); a = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build(), new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build(), size, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE); a.play(); } }
        else if (kind == 1 || kind == 2) { // 2: the settings of the pictures, which come first
          if (v == null) { if (kind != 2) continue; MediaFormat f = MediaFormat.createVideoFormat("video/avc", wide, high); f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1 << 21); f.setInteger("priority", 0); f.setInteger("low-latency", 1); v = MediaCodec.createDecoderByType("video/avc"); v.configure(f, t, null, 0); v.start(); MediaCodec x = v; out = new Thread(() -> { MediaCodec.BufferInfo i = new MediaCodec.BufferInfo(); while (live[0]) try { int k = x.dequeueOutputBuffer(i, 20_000); if (k < 0) continue; int later; while ((later = x.dequeueOutputBuffer(i, 0)) >= 0) { x.releaseOutputBuffer(k, false); k = later; } x.releaseOutputBuffer(k, true); } catch (IllegalStateException e) { return; } }, "Mirror out"); out.setPriority(Thread.MAX_PRIORITY); out.start(); }
          int k = v.dequeueInputBuffer(kind == 2 ? 200_000 : 60_000); if (k < 0) continue; ByteBuffer q = v.getInputBuffer(k); q.clear(); q.put(b, 0, Math.min(n, q.capacity())); v.queueInputBuffer(k, 0, Math.min(n, q.capacity()), at, kind == 2 ? MediaCodec.BUFFER_FLAG_CODEC_CONFIG : 0);
        } else if (kind == 3 && a != null) a.write(b, 0, n, AudioTrack.WRITE_NON_BLOCKING);
      }
    } catch (InterruptedException | RuntimeException e) { android.util.Log.w("Mirror", e); } finally { live[0] = false; if (out != null) try { out.join(300); } catch (InterruptedException e) { /* leaving */ } if (v != null) try { v.release(); } catch (RuntimeException e) { /* gone */ } if (a != null) a.release(); if (line == s) line = null; Mirror m = me; if (m != null && line == null) m.runOnUiThread(m::finish); }
  }
}
