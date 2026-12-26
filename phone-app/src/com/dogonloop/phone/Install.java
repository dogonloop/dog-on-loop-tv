package com.dogonloop.phone;
import java.io.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.regex.*;
/** Puts the home screen on a TV through a Cable: copies it, gives it what it needs, and makes it the home screen. The TV's own one is only switched off, and only after ours has opened and stayed open. Whatever goes wrong, the TV gets its own back. */
final class Install {
  static final String PKG = "com.dogonloop.playerone"; private static final String HOME = PKG + "/" + PKG + ".HomeActivity", EAR = PKG + "/" + PKG + ".MusicListener", MAIN = " -a android.intent.action.MAIN -c android.intent.category.HOME";
  private static final String[] STOCK = {"com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher", "com.google.android.tungsten.setupwraith"};   // the last one takes over when launcherx is off
  /** A sentence for the person. */ static final class Said extends Exception { Said(String s) { super(s); } }
  interface Told { void step(String what, int percent); }
  private final Cable c; private final Told t; private int sdk; private String user = "0"; String name = "TV", key; /** Everything is there, but the Home button still opens the TV's own screen. */ boolean guest;
  Install(Cable c, Told t) { this.c = c; this.t = t; }

  /** Before anything is copied. */
  void check() throws Exception {
    String v = c.shell("getprop ro.build.version.sdk"); if (!v.matches("\\d+")) throw new Said("This TV gives no answer. Start it again and try once more."); sdk = Integer.parseInt(v);
    name = (c.shell("getprop ro.product.manufacturer") + " " + c.shell("getprop ro.product.model")).trim(); String u = c.shell("am get-current-user"); if (u.matches("\\d+")) user = u;
    if (sdk < 23) throw new Said("This TV has Android " + c.shell("getprop ro.build.version.release") + ". Dog on Loop needs Android 6 or newer. Nothing was changed.");
    if (!Pattern.compile("android\\.software\\.leanback|android\\.hardware\\.type\\.television").matcher(c.shell("pm list features")).find()) throw new Said("This is a phone or a tablet, not a TV. Nothing was changed.");
  }
  void run(File apk, String phone) throws Exception {
    List<String> off = new ArrayList<>(); if (has(PKG, "")) for (String p : STOCK) if (has(p, "-d")) off.add(p); boolean open = false; for (String p : homes()) if (!off.contains(p) && has(p, "-d")) off.add(p); if (!off.isEmpty()) guard(off, 2700);   // an update while the TV's own one is off: the new version has to prove itself first
    try {
      copy(apk); t.step("Setting it up", -1); allow(); t.step("Making it quick", -1); if (sdk >= 24) try { c.shell("cmd package compile -m speed -f " + PKG, 240); } catch (java.net.SocketTimeoutException e) { throw new Said("The TV stopped answering. Start it again and try once more."); }
      if (phone != null) { byte[] r = new byte[12]; new SecureRandom().nextBytes(r); StringBuilder b = new StringBuilder(); for (byte x : r) b.append(String.format("%02x", x)); key = b.toString(); }
      t.step("Opening it on the TV", -1); open = open(); if (!open) { c.shell("input keyevent 3"); throw new Said("It was copied, but it doesn't stay open on this TV. Your TV's own home screen is still there."); }
      if (key != null && !c.shell("am broadcast -n " + PKG + "/.Known --es key " + key + " --es name '" + phone.replaceAll("[^\\p{L}\\p{N} .()-]", "") + "'").contains("result=1")) key = null;
      calm();
    } catch (Exception e) { if (!off.isEmpty()) { if (open) calm(); else back(off, null); } throw e; }
    t.step("Making it your home screen", -1); home();
  }
  /** The other way round: the TV gets its own home screen back, also when it shows nothing at all any more. With away, Dog on Loop leaves the TV. */
  void undo(boolean away) throws Exception {
    t.step("Waking its own home screen", -1); if (has(PKG, "")) c.shell("am broadcast -n " + PKG + "/.Known --es leave 1"); List<String> all = new ArrayList<>(homes()); all.addAll(0, Arrays.asList(STOCK)); for (String l : c.shell("pm list packages -d --user " + user).split("\n")) { String p = l.replace("package:", "").trim(); if (p.matches("[\\w.]*(launcher|tvhome)[\\w.]*") && !all.contains(p)) all.add(p); }
    String on = null; for (String p : all) if (has(p, "-d")) { c.shell("pm enable --user " + user + " " + p); if (!has(p, "-e")) c.shell("pm enable " + p); } for (String p : all) if (on == null && has(p, "-e")) on = p; if (on == null) throw new Said("I can't find another home screen on this TV, so I left everything as it is. Otherwise the Home button would do nothing."); calm();
    if (sdk >= 24) { String n = ""; for (String l : c.shell("cmd package resolve-activity --brief" + MAIN + " " + on).split("\n")) if (l.trim().matches("[\\w.]+/[\\w.$]+")) n = l.trim(); if (!n.isEmpty() && !ours(n)) c.shell("cmd package set-home-activity --user " + user + " " + n); }
    if (away && has(PKG, "")) { t.step("Taking Dog on Loop off the TV", -1); c.shell("pm uninstall " + PKG, 90); if (has(PKG, "")) throw new Said("Its own home screen is back, but Dog on Loop didn't want to go. You can remove it in the TV's settings, under Apps."); }
    c.shell("input keyevent 224"); c.shell("input keyevent 3"); nap(1500);
  }
  /** The remote for every app: starts the TV's small helper with the yes that this phone got when it installed Dog on Loop. */
  static void hand(Cable c) throws Exception {
    byte[] r = new byte[18]; new SecureRandom().nextBytes(r); StringBuilder k = new StringBuilder(); for (byte x : r) k.append(String.format("%02x", x)); String f = "/data/local/tmp/keys-dol";
    c.shell("[ -e " + f + ".pid ] && p=$(cat " + f + ".pid) && grep -q dogonloop /proc/$p/cmdline && kill $p; rm -f " + f + ".pid " + f + ".out; a=$(pm path " + PKG + "); export DOL_SECRET=" + k + " CLASSPATH=${a#package:}; v=$(dumpsys package " + PKG + " | grep -m1 -oE 'versionCode=[0-9]+'); export DOL_APP=${v#versionCode=}-$(stat -c %Y $CLASSPATH); nohup $(which setsid) sh -c 'echo $$ > " + f + ".pid; exec app_process /system/bin " + PKG + ".Keys' </dev/null >" + f + ".out 2>/dev/null & sleep 1");
    String s = ""; for (int i = 0; i < 24 && !s.startsWith("port"); i++) { nap(400); s = c.shell("cat " + f + ".out"); } Matcher m = Pattern.compile("^port (\\d+)").matcher(s); if (!m.find()) throw new IOException("no helper"); c.shell("am broadcast -n " + PKG + "/.Known --es hand " + m.group(1) + ":" + k);
  }
  /** Debugging was only needed for this. */
  void lock() throws IOException { try { c.shell("settings put global adb_enabled 0", 4); } catch (IOException e) { /* the line goes with it */ } }

  private void copy(File apk) throws Exception {
    long free = room(c.shell("df -k /data")), need = apk.length() / 1_000_000 * (sdk < 24 ? 3 : 2) + 200; if (free >= 0 && free < need) throw new Said("The TV has only " + free + " MB of free space, and " + need + " MB are needed. Remove an app you don't use and try again. Nothing was changed.");
    t.step("Copying it to the TV", 0); String s = c.shell("pm install-create -r -S " + apk.length()); Matcher m = Pattern.compile("\\[(\\d+)]").matcher(s); if (!m.find()) throw new Said("The TV doesn't accept new apps right now. Start it again and try once more."); String id = m.group(1), a;
    try (InputStream i = new BufferedInputStream(new FileInputStream(apk), 1 << 18)) { a = c.feed("pm install-write -S " + apk.length() + " " + id + " base.apk -", i, apk.length(), x -> t.step("Copying it to the TV", x)); } catch (IOException e) { throw new Said("The connection broke while copying. Try again. Nothing was changed."); }
    t.step("The TV unpacks it", -1); if (!a.contains("Success")) { c.shell("pm install-abandon " + id); throw new Said(why(a)); } a = c.shell("pm install-commit " + id, 300); if (!a.contains("Success") || !has(PKG, "")) { if (a.contains("VERSION_DOWNGRADE")) return; throw new Said(why(a)); }
  }
  private static String why(String s) {
    if (s.contains("UPDATE_INCOMPATIBLE") || s.contains("signatures do not match")) return "Another version of Dog on Loop, made by someone else, is on this TV. Remove it there first, then try again."; if (s.contains("INSUFFICIENT_STORAGE") || s.contains("not enough space")) return "The TV has too little free space. Remove an app you don't use and try again."; if (s.matches("(?s).*(USER_RESTRICTED|VERIFICATION_FAILURE|ABORTED|REJECTED).*")) return "The TV refused the app. If it shows a question, choose “Install anyway”, then try again.";
    Matcher m = Pattern.compile("INSTALL_\\w+").matcher(s); return "The TV didn't take the app" + (m.find() ? " (" + m.group() + ")" : "") + ". Start the TV again and try once more.";
  }
  private void allow() throws IOException {
    if (sdk >= 26) c.shell("cmd notification allow_listener " + EAR); String now = c.shell("settings get secure enabled_notification_listeners"); if (!now.contains(PKG) && sdk < 27) c.shell("settings put secure enabled_notification_listeners '" + (now.isEmpty() || now.equals("null") ? "" : now + ":") + EAR + "'");
    c.shell("pm grant " + PKG + " android.permission.WRITE_SECURE_SETTINGS"); c.shell("appops set " + PKG + " WRITE_SETTINGS allow"); if (sdk >= 26) c.shell("appops set " + PKG + " REQUEST_INSTALL_PACKAGES allow"); c.shell("appops set " + PKG + " SYSTEM_ALERT_WINDOW allow");
  }

  // ---- the Home button
  private void home() throws Exception {
    String was = resolved(), f = button(); if (ours(f)) return; if (!was.contains("/") || was.startsWith("android") || ours(was)) was = null; List<String> mine = new ArrayList<>();
    try {
      if (sdk >= 24) c.shell("cmd package set-home-activity --user " + user + " " + HOME); f = button();
      while (!ours(f)) {
        String p = next(f, mine); if (p == null) throw new IOException("Home opens " + f); if (p.equals(STOCK[2]) && mine.isEmpty() && !has(STOCK[0], "")) throw new IOException("only the setup app");
        mine.add(p); guard(mine, 180); c.shell("pm disable-user --user " + user + " " + p); if (!has(p, "-d")) throw new IOException("stays on: " + p); if (!open()) throw new IOException("did not stay open"); f = button();
      }
      calm(); for (String p : mine) if (!has(p, "-d")) throw new IOException("came back: " + p);
    } catch (IOException e) { android.util.Log.i("Install", "home: " + e); back(mine, was); guest = true; open(); }
  }
  /** The home screen that is in the way: the one the Home button opens, whatever its maker calls it. */
  private String next(String f, List<String> mine) throws IOException {
    String g = f.contains("/") ? f.substring(0, f.indexOf('/')) : "", any = null; for (String x : STOCK) if (!mine.contains(x) && has(x, "-e")) { if (g.equals(x)) return x; if (any == null) any = x; }
    return !g.isEmpty() && !mine.contains(g) && !g.equals("android") && !g.matches(".*(settings|provision|setup).*") && has(g, "-s") ? g : any;
  }
  private void back(List<String> these, String was) throws IOException { for (String p : these) { c.shell("pm enable --user " + user + " " + p); if (!has(p, "-e")) c.shell("pm enable " + p); } if (was != null && sdk >= 24) c.shell("cmd package set-home-activity --user " + user + " " + was); calm(); }
  /** If the phone or the Wi-Fi drops out, the TV brings its own home screen back by itself. */
  private void guard(List<String> these, int seconds) throws Exception {
    String f = "/data/local/tmp/dol-" + Long.toHexString(System.nanoTime() & 0xFFFFFFFFL); StringBuilder on = new StringBuilder(); for (String p : these) on.append("pm enable --user ").append(user).append(' ').append(p).append("; ");
    if (!c.shell("nohup $(which setsid) sh -c 'echo on > " + f + "; sleep " + seconds + "; [ -e " + f + " ] && { rm -f " + f + "; " + on + "}' </dev/null >/dev/null 2>&1 & sleep 1; ls " + f).contains(f) || c.shell("ls " + f).contains("No such")) throw new IOException("no safety timer");
  }
  private void calm() throws IOException { c.shell("rm -f /data/local/tmp/dol-*"); }
  /** Every home screen that was on this TV, also the ones that sleep. */
  private List<String> homes() throws IOException { List<String> l = new ArrayList<>(); for (String p : new String[]{"com.google.android.leanbacklauncher", "com.mitv.tvhome.atv", "com.amazon.tv.launcher"}) if (has(p, "")) l.add(p); return l; }
  private static boolean ours(String f) { return f.equals(PKG + "/.HomeActivity") || f.equals(HOME); }
  private boolean has(String p, String how) throws IOException { return ("\n" + c.shell("pm list packages " + how + " --user " + user + " " + p) + "\n").contains("\npackage:" + p + "\n"); }
  private String front() throws IOException { String best = ""; for (String l : c.shell("dumpsys activity activities | grep -i resumedactivity").split("\n")) { Matcher m = Pattern.compile("([\\w.]+)/([\\w.$]+)").matcher(l); if (m.find() && (best.isEmpty() || l.contains("topResumed"))) best = m.group(1) + "/" + m.group(2); } return best; }
  private boolean open() throws Exception {
    c.shell("input keyevent 224"); c.shell("am start -n " + HOME); for (int i = 0; i < 8; i++) { nap(2500); if (!ours(front())) continue; String a = number(); nap(4000); if (ours(front()) && a.equals(number())) return true; } return false;   // another process number means it crashed and came back
  }
  /** The number of the running app. Old TVs have no way to ask for just one. */ private String number() throws IOException { return sdk < 26 ? c.shell("ps | grep " + PKG).replaceAll("^\\S+\\s+(\\d+)(?s).*", "$1") : c.shell("pidof " + PKG); }
  private String resolved() throws IOException { if (sdk < 24) return ""; String r = ""; for (String l : c.shell("cmd package resolve-activity --brief" + MAIN).split("\n")) if (l.trim().matches("[\\w.]+/[\\w.$]+")) r = l.trim(); return r; }
  /** Where the Home button leads. On newer TVs nothing of this is seen. */
  private String button() throws Exception {
    if (sdk >= 24) { String r = resolved(); if (r.contains("/") && !ours(r)) return r; if (ours(r)) { c.shell("am start -n " + HOME); nap(1000); c.shell("input keyevent 3"); nap(2500); String f = front(); if (f.isEmpty()) { nap(2500); f = front(); } return f; } }
    c.shell("am start -a android.settings.SETTINGS"); nap(3000); c.shell("input keyevent 3"); nap(3500); String f = front(); if (f.isEmpty()) { nap(3500); f = front(); } return f;
  }
  private static void nap(long t) throws InterruptedException { Thread.sleep(t); }
  /** Free megabytes from what df says. Old TVs write it differently. */
  static long room(String s) {
    String[] l = s.trim().split("\n"); if (l.length < 2) return -1; String[] h = l[0].trim().split("\\s+"), v = s.trim().substring(l[0].length()).trim().split("\\s+"); int at = -1; for (int i = 0; i < h.length; i++) if (h[i].matches("Available|Avail|Free")) at = i; if (at < 0 || at >= v.length) return -1;
    Matcher m = Pattern.compile("([\\d.]+)([KMGT]?)").matcher(v[at]); if (!m.matches()) return -1; double n = Double.parseDouble(m.group(1)); switch (m.group(2)) { case "M": return (long) n; case "G": return (long) (n * 1024); case "T": return (long) (n * 1048576); default: return (long) (n / 1024); }
  }
}
