package com.dogonloop.playerone;
import android.os.SystemClock;
import android.view.*;
import java.io.*;
import java.lang.reflect.Method;
import java.net.*;
/** A small helper that runs beside the app, started by the TV's own debugging service, because Android lets no app press buttons in another one. It listens only on this TV itself, only to whoever knows the secret of this start, and it can do three things: press a button, type, and hand over the sound that the TV is playing. It ends when the app is updated or removed. */
public final class Keys {
  private static Object to; private static Method inject;
  public static void main(String[] none) {
    String secret = System.getenv("DOL_SECRET"), home = System.getenv("CLASSPATH"); if (secret == null || secret.length() < 24 || home == null) System.exit(2);
    if (android.os.Looper.getMainLooper() == null) android.os.Looper.prepareMainLooper(); try {
      try { to = Class.forName("android.hardware.input.InputManagerGlobal").getMethod("getInstance").invoke(null); } catch (ReflectiveOperationException e) { to = Class.forName("android.hardware.input.InputManager").getMethod("getInstance").invoke(null); } inject = to.getClass().getMethod("injectInputEvent", InputEvent.class, int.class);
      ServerSocket s = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")); s.setSoTimeout(60_000); System.out.println("port " + s.getLocalPort()); System.out.flush();
      while (true) { Socket x; try { x = s.accept(); } catch (SocketTimeoutException e) { if (!new File(home).exists()) System.exit(0); continue; } new Thread(() -> talk(x, secret)).start(); }
    } catch (Exception e) { System.out.println("no " + e); System.out.flush(); System.exit(1); }
  }
  private static void talk(Socket x, String secret) {
    try (Socket s = x) {
      s.setSoTimeout(4000); s.setTcpNoDelay(true); BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"), 512); OutputStream o = s.getOutputStream(); String l = r.readLine(); if (l == null || !java.security.MessageDigest.isEqual(l.getBytes("UTF-8"), secret.getBytes("UTF-8"))) return; o.write(("ok " + System.getenv("DOL_APP") + "\n").getBytes("UTF-8")); s.setSoTimeout(0);
      while ((l = r.readLine()) != null) { if (l.equals("a")) { sound(s, o); return; } boolean ok = false; try { if (l.startsWith("k ")) ok = press(Integer.parseInt(l.substring(2)), 0); else if (l.startsWith("h ")) ok = press(Integer.parseInt(l.substring(2)), 650); else if (l.startsWith("t ")) ok = type(l.substring(2)); else ok = l.equals("p"); } catch (Exception e) { /* then it says no */ } o.write((ok ? "ok\n" : "no\n").getBytes("UTF-8")); }
    } catch (Exception e) { /* the app went away and comes back when it needs to */ }
  }
  /** The mix of all apps as it is, in stereo. While somebody listens here, Android itself keeps the speakers quiet. Only newer versions of Android let their debugging service do this. */
  private static void sound(Socket s, OutputStream o) throws Exception {
    android.media.AudioRecord r; try { if (android.os.Build.VERSION.SDK_INT < 31) throw new IOException("too old"); if (android.os.Looper.myLooper() == null) android.os.Looper.prepare(); r = Shell.record(); r.startRecording(); if (r.getRecordingState() != android.media.AudioRecord.RECORDSTATE_RECORDING) { r.release(); throw new IOException("not recording"); } } catch (Exception | LinkageError e) { Throwable w = e; while (w.getCause() != null) w = w.getCause(); o.write(("no " + String.valueOf(w).replace('\n', ' ') + "\n").getBytes("UTF-8")); return; }
    try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); o.write("ok\n".getBytes("UTF-8")); Shell.full(); byte[] b = new byte[480 * 4]; for (int n; (n = r.read(b, 0, b.length)) > 0; ) o.write(b, 0, n); } finally { Shell.hush(); r.release(); }
  }
  private static boolean send(InputEvent e) throws Exception { return (Boolean) inject.invoke(to, e, 0); }
  private static boolean press(int code, int hold) throws Exception {
    long t = SystemClock.uptimeMillis(); boolean ok = send(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD)); if (hold > 0) { Thread.sleep(hold); long n = SystemClock.uptimeMillis(); send(new KeyEvent(t, n, KeyEvent.ACTION_DOWN, code, 1, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_LONG_PRESS, InputDevice.SOURCE_KEYBOARD)); }
    return send(new KeyEvent(t, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD)) && ok;
  }
  private static boolean type(String s) throws Exception { KeyEvent[] e = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(s.toCharArray()); if (e == null) return false; for (KeyEvent k : e) { long t = SystemClock.uptimeMillis(); send(KeyEvent.changeTimeRepeat(k, t, 0)); } return true; }
}
