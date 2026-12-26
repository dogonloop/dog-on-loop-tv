package com.dogonloop.playerone;
import android.content.*;
import android.provider.Settings;
import java.io.*;
import java.net.*;
import java.util.*;
/** The phone's buttons in every app and on every screen, on every TV: the app's side of Keys. The owner says yes on the TV once ("Allow debugging?"); after that the helper starts by itself, also when the TV has been off. */
final class Hand {
  private static final Map<String, Integer> CODE = new HashMap<>(); static { Object[] k = {"Up", 19, "Down", 20, "Left", 21, "Right", 22, "OK", 23, "Back", 4, "Home", 3, "VolUp", 24, "VolDown", 25, "Mute", 164, "Play", 85, "Pause", 127, "Rewind", 89, "Forward", 90, "Prev", 88, "Next", 87, "Options", 82, "Del", 67, "Input", 178, "Off", 223, "On", 224, "Subtitles", 175, "Red", 183, "Green", 184, "Yellow", 185, "Blue", 186}; for (int i = 0; i < k.length; i += 2) CODE.put((String) k[i], (Integer) k[i + 1]); for (int i = 0; i < 10; i++) CODE.put("" + i, 7 + i); }
  private static Socket line; private static BufferedReader in; private static OutputStream out; private static volatile boolean ready, busy; private static long tried;
  static boolean ready() { return ready; }
  private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p1", 0); }
  /** Whether its owner has allowed it before, so nothing has to be asked. */ static boolean allowed(Context c) { return prefs(c).getBoolean("hand", false); }

  static synchronized boolean press(Context c, String name) { Integer k = CODE.get(name); return k != null && order(c, "k " + k); } static synchronized boolean hold(Context c) { return order(c, "h 23"); } static synchronized boolean type(Context c, String s) { return order(c, "t " + s.replace('\n', ' ')); }
  private static boolean order(Context c, String s) {
    for (int i = 0; i < 2; i++) { if (line == null && !join(c)) return false; try { out.write((s + "\n").getBytes("UTF-8")); String a = in.readLine(); if (a == null) throw new EOFException(); return a.equals("ok"); } catch (IOException e) { drop(); } } return false;
  }
  /** The helper belongs to exactly this version of the app. After an update a new one takes over. */ private static String mine(Context c) { return "ok " + Update.code(c) + "-" + new File(c.getApplicationInfo().sourceDir).lastModified() / 1000; }
  private static void drop() { boolean was = ready; ready = false; try { if (line != null) line.close(); } catch (IOException e) { /* closed */ } line = null; if (was) Live.poke(); }
  /** The helper lives longer than this app sometimes does: then only the line has to be opened again. */
  private static boolean join(Context c) {
    int port = prefs(c).getInt("handPort", 0); String key = prefs(c).getString("handKey", null); if (port == 0 || key == null) return false; Socket s = new Socket();
    try { s.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 1500); s.setTcpNoDelay(true); s.setSoTimeout(3000); OutputStream o = s.getOutputStream(); o.write((key + "\n").getBytes("UTF-8")); BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"), 256); if (!mine(c).equals(r.readLine())) throw new IOException("another one"); line = s; in = r; out = o; boolean was = ready; ready = true; if (!was) Live.poke(); return true; } catch (IOException e) { try { s.close(); } catch (IOException x) { /* closed */ } return false; }
  }
  /** The TV's digital sound: 16 bits, stereo, 48000 a second. Null when this TV can't. */
  static Socket sound(Context c) {
    if (android.os.Build.VERSION.SDK_INT < 31 || !allowed(c)) return null; int port = prefs(c).getInt("handPort", 0); String key = prefs(c).getString("handKey", null); if (port == 0 || key == null) return null; Socket s = new Socket();
    try { s.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 1500); s.setTcpNoDelay(true); s.setSoTimeout(4000); s.getOutputStream().write((key + "\na\n").getBytes("UTF-8")); InputStream i = s.getInputStream(); for (int k = 0; k < 2; k++) { StringBuilder b = new StringBuilder(); for (int x; (x = i.read()) >= 0 && x != '\n' && b.length() < 300; ) b.append((char) x); if (!b.toString().equals(k == 0 ? mine(c) : "ok")) throw new IOException(b.toString()); } return s; } catch (IOException e) { android.util.Log.i("Hand", "no digital sound: " + e.getMessage()); try { s.close(); } catch (IOException x) { /* closed */ } return null; }
  }
  /** Starts the helper. quiet: only if nobody has to be asked. "ok", or why not. */
  static String start(Context x, boolean quiet) {
    Context c = x.getApplicationContext(); synchronized (Hand.class) { if (busy) return "busy"; if (line == null) join(c); if (line != null) return "ok"; busy = true; }
    try (Adb a = quiet ? Adb.quiet(c) : Adb.open(c, () -> { })) {
      StringBuilder k = new StringBuilder(); byte[] b = new byte[18]; new java.security.SecureRandom().nextBytes(b); for (byte q : b) k.append(String.format("%02x", q)); String f = "/data/local/tmp/keys-dol", me = c.getPackageName();
      a.shell("[ -e " + f + ".pid ] && p=$(cat " + f + ".pid) && grep -q dogonloop /proc/$p/cmdline && kill $p; rm -f " + f + ".pid " + f + ".out; export DOL_APP=" + mine(c).substring(3) + " DOL_SECRET=" + k + " CLASSPATH=" + c.getApplicationInfo().sourceDir + "; nohup $(which setsid) sh -c 'for g in /acct /dev/cg2_bpf /sys/fs/cgroup; do [ -w $g/cgroup.procs ] && echo $$ > $g/cgroup.procs; done; echo $$ > " + f + ".pid; exec app_process /system/bin " + me + ".Keys' </dev/null >" + f + ".out 2>/dev/null & sleep 1");
      String s = ""; for (int i = 0; i < 24 && !s.startsWith("port") && !s.startsWith("no"); i++) { Thread.sleep(400); s = a.shell("cat " + f + ".out"); } if (!s.matches("(?s)port \\d+.*")) throw new IOException(s.isEmpty() ? "it didn't start" : s); int port = Integer.parseInt(s.replaceAll("(?s)^port (\\d+).*", "$1")); prefs(c).edit().putInt("handPort", port).putString("handKey", k.toString()).putBoolean("hand", true).commit();
    } catch (Exception e) { android.util.Log.i("Hand", "not started: " + e); return String.valueOf(e.getMessage()).equals("not allowed") || e instanceof SocketTimeoutException ? "ask" : "no"; } finally { busy = false; }
    /* debugging may have been switched off again just now, and some TVs then end everything it has started */ android.os.SystemClock.sleep(900); synchronized (Hand.class) { if (join(c)) { android.util.Log.i("Hand", "ready"); return "ok"; } } return "off";
  }
  static boolean asked(Context c) { return prefs(c).getBoolean("handAsked", false); }
  /** A button that can't reach the app in front. The first time, the TV asks its owner by itself; nobody has to look for a switch. */
  static String need(Context c) {
    if (ready) return "The TV didn't accept that button"; if (busy) return "One moment, the remote is getting ready"; boolean can = Settings.Global.getInt(c.getContentResolver(), "adb_enabled", 0) == 1 || c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    if (!can || asked(c)) return "Unlock the full remote to use this here"; prefs(c).edit().putBoolean("handAsked", true).apply(); new Thread(() -> { if (start(c, false).equals("ok")) prefs(c).edit().remove("handAsked").apply(); Live.poke(); }, "Hand").start(); return "Choose Allow on the TV. After that, the remote works in every app";
  }
  /** A phone that had the TV's yes already has started the helper. */ static void given(Context c, String s) { if (!s.matches("\\d{4,5}:[0-9a-f]{24,80}")) return; int i = s.indexOf(':'); prefs(c).edit().putInt("handPort", Integer.parseInt(s.substring(0, i))).putString("handKey", s.substring(i + 1)).commit(); new Thread(() -> { synchronized (Hand.class) { drop(); join(c); } }).start(); }
  /** The owner taps Unlock on the phone. keep: debugging stays on, because this TV ends the helper together with it. */
  static String unlock(Context c, boolean keep) { if (keep) try { Settings.Global.putInt(c.getContentResolver(), "adb_enabled", 1); } catch (SecurityException e) { return "no"; } String s = start(c, false); for (int i = 0; i < 90 && s.equals("busy"); i++) { android.os.SystemClock.sleep(1000); s = start(c, false); } return s; }
  /** After the TV has started, and whenever it is missed. Never with a question. */
  static void soon(Context c) { long t = android.os.SystemClock.elapsedRealtime(); if (ready || busy || tried > 0 && t - tried < 60_000) return; if (!allowed(c) && Settings.Global.getInt(c.getContentResolver(), "adb_enabled", 0) != 1) return; tried = t; new Thread(() -> start(c, true), "Hand").start(); }
}
