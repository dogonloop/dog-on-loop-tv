package com.dogonloop.playerone;
import android.content.Context;
import androidx.media3.common.*;
import androidx.media3.exoplayer.audio.*;
import java.io.*;
import java.net.Socket;
import java.nio.*;
import java.util.*;
/**
 * The sound of our own player, for a phone, ahead of time. The player hands sound over about a second before it is due, so the phone has all of it
 * early, and a clock that says which moment of the film the picture shows right now. The phone then plays every piece exactly when its picture appears,
 * however long its headphones take.
 */
final class Lead extends ForwardingAudioSink {
  /** One piece of sound: where it belongs in the film, and two channels of 16 bits. */
  private static final class Piece { long at; int rate; byte[] pcm; long end() { return at + pcm.length / 4 * 1_000_000L / rate; } }
  private static volatile Lead me; private final Object lock = new Object(); private final ArrayDeque<Piece> pieces = new ArrayDeque<>(); private int rate, channels, encoding, cuts, added; private boolean fits; private long held = Long.MIN_VALUE; private volatile long pos = Long.MIN_VALUE, posAt; private volatile boolean going; private volatile float speed = 1;
  Lead(AudioSink s) { super(s); me = this; }
  /** More than a second of sound waits in the TV, so the phone is never late. */
  static AudioSink sink(Context c) { return new Lead(new DefaultAudioSink.Builder(c).setAudioTrackBufferSizeProvider((min, enc, mode, frame, hz, bits, fast) -> enc == C.ENCODING_PCM_16BIT ? Math.max(min, (int) (hz * 1.25f) * frame) : DefaultAudioSink.AudioTrackBufferSizeProvider.DEFAULT.getBufferSizeInBytes(min, enc, mode, frame, hz, bits, fast)).build()); }
  static boolean ready() { Lead l = me; return Cinema.showing() && l != null && l.fits; }

  @Override public void configure(Format f, int size, int[] map) throws ConfigurationException { super.configure(f, size, map); synchronized (lock) { rate = f.sampleRate; channels = f.channelCount; encoding = f.pcmEncoding; fits = MimeTypes.AUDIO_RAW.equals(f.sampleMimeType) && (encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT) && rate > 0; } }
  @Override public boolean handleBuffer(ByteBuffer b, long at, int units) throws InitializationException, WriteException {
    if (fits && at != held) { held = at; add(b, at); } boolean done = super.handleBuffer(b, at, units); if (done) held = Long.MIN_VALUE; return done; // the same piece is offered again until there is room for it
  }
  private void add(ByteBuffer b, long at) {
    ByteBuffer x = b.duplicate().order(ByteOrder.nativeOrder()); boolean fl = encoding == C.ENCODING_PCM_FLOAT; int n = x.remaining() / (channels * (fl ? 4 : 2)); if (n == 0) return; Piece p = new Piece(); p.at = at; p.rate = rate; p.pcm = new byte[n * 4]; float[] s = new float[channels]; int start = x.position();
    if (!fl && channels == 2) x.get(p.pcm); else for (int i = 0, o = 0; i < n; i++) { for (int k = 0; k < channels; k++) s[k] = fl ? x.getFloat(start + (i * channels + k) * 4) * 32767 : x.getShort(start + (i * channels + k) * 2); float l = s[0], r = channels > 1 ? s[1] : s[0]; if (channels >= 6) { l = .5f * (l + .707f * s[2] + .707f * s[4]); r = .5f * (r + .707f * s[2] + .707f * s[5]); } int a = (int) Math.max(-32768, Math.min(32767, l)), c = (int) Math.max(-32768, Math.min(32767, r)); p.pcm[o++] = (byte) a; p.pcm[o++] = (byte) (a >> 8); p.pcm[o++] = (byte) c; p.pcm[o++] = (byte) (c >> 8); }
    synchronized (lock) { pieces.add(p); added++; long now = pos; while (pieces.size() > 2 && (now != Long.MIN_VALUE && pieces.peek().end() < now - 400_000 || pieces.size() > 260)) pieces.poll(); lock.notifyAll(); }
  }
  @Override public long getCurrentPositionUs(boolean ended) { long p = super.getCurrentPositionUs(ended); if (p != CURRENT_POSITION_NOT_SET) { pos = p; posAt = System.nanoTime(); } return p; }
  @Override public void play() { super.play(); going = true; tell(); } @Override public void pause() { super.pause(); going = false; tell(); }
  @Override public void flush() { super.flush(); cut(); } @Override public void reset() { super.reset(); cut(); going = false; }
  @Override public void setPlaybackParameters(PlaybackParameters p) { super.setPlaybackParameters(p); speed = p.speed; tell(); }
  private void cut() { synchronized (lock) { pieces.clear(); cuts++; held = Long.MIN_VALUE; pos = Long.MIN_VALUE; lock.notifyAll(); } } private void tell() { synchronized (lock) { lock.notifyAll(); } }

  /** Sends to one phone until it hangs up. 1: sound, 2: the film's clock, 3: everything before this is void, 4: answer to the phone's clock. */
  static void serve(Context c, Socket s, InputStream in, String who, boolean stays) throws IOException {
    int turn = Scope.take(c, who); s.setTcpNoDelay(true); s.setSoTimeout(0); DataOutputStream o = new DataOutputStream(new BufferedOutputStream(s.getOutputStream(), 1 << 15)); o.write("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".getBytes("UTF-8")); o.flush();
    new Thread(() -> { try { DataInputStream d = new DataInputStream(in); while (true) { long t = d.readLong(), mine = System.nanoTime(); synchronized (o) { o.writeByte(4); o.writeLong(t); o.writeLong(mine); o.flush(); } } } catch (IOException e) { try { s.close(); } catch (IOException x) { /* closed */ } } }, "lead").start();
    try {
      Lead was = null; int cut = -1, seen = 0; long told = 0; while (turn == Scope.turn() && !s.isClosed() && Cinema.showing()) {
        Lead l = me; if (l == null || !l.fits) { android.os.SystemClock.sleep(50); continue; } List<Piece> news = new ArrayList<>(); boolean fresh = false; synchronized (l.lock) { if (l != was || cut != l.cuts) { was = l; cut = l.cuts; seen = l.added - l.pieces.size(); fresh = true; } else if (seen >= l.added) try { l.lock.wait(60); } catch (InterruptedException e) { return; } if (cut == l.cuts && seen < l.added) { int skip = Math.max(0, l.pieces.size() - (l.added - seen)), i = 0; for (Piece p : l.pieces) if (i++ >= skip) news.add(p); seen = l.added; } }
        synchronized (o) { if (fresh) o.writeByte(3); for (Piece p : news) { o.writeByte(1); o.writeLong(p.at); o.writeInt(p.rate); o.writeInt(p.pcm.length); o.write(p.pcm); } long t = System.nanoTime(); if (fresh || t - told > 50_000_000L) { told = t; long p = l.pos; o.writeByte(2); o.writeLong(l.posAt); o.writeLong(p); o.writeBoolean(l.going && p != Long.MIN_VALUE && t - l.posAt < 400_000_000L); o.writeFloat(l.speed); } o.flush(); }
      }
    } finally { if (stays) Scope.leave(c, turn); else Scope.give(c, turn); try { s.close(); } catch (IOException e) { /* closed */ } }
  }
}
