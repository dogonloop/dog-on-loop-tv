package com.dogonloop.playerone;
import android.content.Context;
import android.media.*;
import java.util.*;
/** Picks up what the TV itself is playing, from the inside of the TV and not through a microphone, so a phone can play it. */
final class Tap {
  static final int RATE = 48000, LOOP = 0x80000000 | 0x40000; // Android's inner name for "sound the TV plays"
  /** Every input this TV has, by its inner number. */
  static List<Object[]> inputs() throws Exception {
    ArrayList<Object> ports = new ArrayList<>(); AudioManager.class.getMethod("listAudioDevicePorts", ArrayList.class).invoke(null, ports); List<Object[]> l = new ArrayList<>();
    for (Object p : ports) { int type = (int) p.getClass().getMethod("type").invoke(p); if (type >= 0) continue; Class<?> k = p.getClass(); java.lang.reflect.Constructor<?> n = AudioDeviceInfo.class.getDeclaredConstructor(k); n.setAccessible(true); l.add(new Object[]{type, p.getClass().getMethod("name").invoke(p), n.newInstance(p)}); } return l;
  }
  /** Android opens no input at all on a TV without a microphone. So one is announced while a phone listens, but only the inner tap is ever used. */
  private static void mic(boolean on) throws Exception { Class.forName("android.media.AudioSystem").getMethod("setDeviceConnectionState", int.class, int.class, String.class, String.class).invoke(null, 0x80000004, on ? 1 : 0, "", ""); }
  static AudioRecord open() throws Exception {
    AudioDeviceInfo in = null; for (Object[] o : inputs()) if ((int) o[0] == LOOP) in = (AudioDeviceInfo) o[2]; if (in == null) throw new Exception("this TV has no inner sound tap");
    mic(true); AudioRecord r = new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()).setBufferSizeInBytes(RATE / 5 * 4).build();
    if (!r.setPreferredDevice(in)) { r.release(); throw new Exception("the tap can't be chosen"); } return r;
  }
  static boolean allowed(Context c) { return c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == 0; }
  private static volatile int turn; /** The volume the TV had before a phone started listening, or -1. */ static volatile int before = -1;
  /** How loud the TV itself stays while a phone listens. The tap follows the speakers' volume, so it can't be silent. (Unplugging the speakers in Android's sound system kept the tap alive, but froze this TV so hard that it restarted. Never again.) */ private static final int FIT = 6;
  /** How much to lift the sound at this TV volume. Measured on the KDL-43W800D: 3 gives 7, 9 gives 64, 18 gives 240, 30 gives 456. */
  private static float boost(int v) { v = Math.max(3, v); double level = v < 18 ? 240 * Math.pow(v / 18., 1.97) : 240 * Math.pow(v / 18., 1.26); return (float) Math.min(260, 4600 / level); }
  /** Lifts the sound and eases off before anything could crackle. */
  private static float louder(byte[] b, int n, float k, float hold) { int top = 1; for (int i = 0; i + 1 < n; i += 2) top = Math.max(top, Math.abs((short) (b[i] & 255 | b[i + 1] << 8))); float room = Math.min(1, 31000f / (top * k)), to = room < hold ? room : Math.min(room, hold + .004f), step = (to - hold) / Math.max(1, n / 8f); if (room < hold) step *= 4; float g = hold; for (int i = 0; i + 1 < n; i += 2) { if (i % 4 == 0 && i > 0) { g += step; if (step < 0 && g < to || step > 0 && g > to) g = to; } int s = Math.round((short) (b[i] & 255 | b[i + 1] << 8) * k * g); s = Math.max(-32768, Math.min(32767, s)); b[i] = (byte) s; b[i + 1] = (byte) (s >> 8); } return to; }
  /** Sends the TV's sound to one phone, 10 ms at a time, until the phone hangs up or another one starts. */
  /** The other way of listening takes over. */ static void stop(Context c) { synchronized (Tap.class) { if (before >= 0 && !Scope.on()) { turn++; back(c); } } }
  static void stream(Context c, java.net.Socket s) throws Exception {
    Scope.stop(c);
    int me; Hub h = Hub.get(c); s.setTcpNoDelay(true); s.setSoTimeout(0); s.setSendBufferSize(1 << 14); try { s.setTrafficClass(0xB8); } catch (Exception e) { /* only a wish */ } AudioRecord r; synchronized (Tap.class) { me = ++turn; if (before < 0) { before = h.muted ? 0 : h.volume; h.prefs.edit().putInt("quietFrom", before + 1).commit(); if (h.muted) h.muteNow(false); h.force(FIT); } r = open(); } int at = FIT; android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); h.ui.post(h.changed);
    try { java.io.OutputStream o = s.getOutputStream(); o.write(("HTTP/1.1 200 OK\r\nContent-Type: audio/L16;rate=" + RATE + ";channels=2\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); r.startRecording(); byte[] b = new byte[RATE / 200 * 4]; float hold = 1; while (me == turn) { int k = r.read(b, 0, b.length); if (k <= 0) break; hold = louder(b, k, boost(at), hold); o.write(b, 0, k); } }
    finally { r.release(); synchronized (Tap.class) { if (me == turn) back(c); } }
  }
  /** Gives the sound back to the TV, as loud as it was. */
  static void back(Context c) { Hub h = Hub.get(c); int v = before; try { mic(false); } catch (Exception e) { /* Android puts it right when the TV restarts */ } before = -1; if (v >= 0) { h.force(v); } h.prefs.edit().remove("quietFrom").apply(); h.ui.post(h.changed); }
}
