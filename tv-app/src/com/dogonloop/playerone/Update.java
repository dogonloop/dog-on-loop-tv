package com.dogonloop.playerone;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import java.io.*;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;
/** New versions. The project's page on GitHub has a small file that names the newest one; if this TV is older, it offers the update. The phone app comes with it and updates from the TV. */
final class Update extends Part {
  private static final int ASK = 0, LOAD = 1, WRONG = 2, NEWEST = 3, LOOK = 4; private static volatile Update me; private volatile JSONObject found; private volatile int state = ASK; private volatile float done; private volatile String wrong = ""; private int at; private float hx, bar; private long looked; /** The version its owner has been told about. */ private int told; private final Dog dog;
  Update(Ui u) { super(u); me = this; dog = new Dog(u); String s = u.hub.prefs.getString("update", null); if (s != null) try { found = new JSONObject(s); } catch (JSONException e) { /* it is fetched again */ } }
  static String[] places(Context c) { try (InputStream in = c.getAssets().open("update.txt")) { return new String(Net.all(in), "UTF-8").trim().split("\\s+"); } catch (IOException e) { return new String[]{"", ""}; } }
  static int code(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (PackageManager.NameNotFoundException e) { return 0; } }
  static String name(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { return ""; } }
  private boolean newer() { JSONObject f = found; return f != null && f.optInt("code") > code(u.act) && f.optInt("sdk", 0) <= Build.VERSION.SDK_INT; }

  /** The name of a newer version, for the phone. */ static String waiting() { Update x = me; return x != null && x.newer() ? x.found.optString("name") : ""; }
  private static final long EVERY = 1_800_000;
  /** The TV has just been switched on: is there something new? */ void woke() { if (looked != 0 && SystemClock.elapsedRealtime() - looked > 300_000) looked = SystemClock.elapsedRealtime() - EVERY + 9000; }
  /** Once a second from the home screen. Looks every half hour, and when the TV is switched on; free says that nobody is in the middle of something. */
  void second(boolean free) {
    long t = SystemClock.elapsedRealtime(); if (looked == 0) { looked = t - EVERY + 40_000; int was = u.hub.prefs.getInt("ran", 0), is = code(u.act); if (was != is) { u.hub.prefs.edit().putInt("ran", is).apply(); if (was > 0 && is > was) u.say("Updated to version " + name(u.act)); } }
    if (t - looked > EVERY) look(null); if (free && newer() && told != found.optInt("code") && System.currentTimeMillis() > u.hub.prefs.getLong("updateLater", 0)) { told = found.optInt("code"); state = ASK; open(); u.sounds.win(); }
  }
  private void look(Runnable then) {
    looked = SystemClock.elapsedRealtime(); new Thread(() -> { boolean ok = false; try { JSONObject o = Net.json(places(u.act)[0] + "version.json"); if (o.getInt("code") > 0 && o.getString("sha256").length() == 64) { found = o; ok = true; Live.poke(); u.hub.prefs.edit().putString("update", o.toString()).apply(); } } catch (Exception e) { android.util.Log.i("Update", "no answer: " + e.getClass().getSimpleName()); } boolean yes = ok; if (then != null) u.hub.ui.post(() -> { if (yes) then.run(); else fail("GitHub isn't answering. Try again later."); }); }).start();
  }
  /** From the quick panel. */
  void ask() { state = LOOK; open(); look(() -> { state = newer() ? ASK : NEWEST; at = 0; u.layers.poke(); }); }
  private void fail(String s) { wrong = s; state = WRONG; at = 0; u.layers.poke(); }
  @Override void open() { super.open(); at = 0; hx = 0; bar = 0; dog.say(state == ASK ? "Something new!" : "Let me look."); }

  private void load() {
    JSONObject f = found; if (Build.VERSION.SDK_INT >= 26 && !u.act.getPackageManager().canRequestPackageInstalls()) { u.say("Allow it once, then choose Update again"); Apps.start(u.act, new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + u.act.getPackageName()))); return; }
    state = LOAD; done = 0; dog.say("Fetching it."); new Thread(() -> {
      File to = new File(u.act.getCacheDir(), "update.apk"); try {
        MessageDigest h = MessageDigest.getInstance("SHA-256"); String url = f.getString("apk"); if (!url.startsWith("http")) url = places(u.act)[0] + url; HttpURLConnection x = Net.open(url); try { long all = Math.max(1, f.optLong("size", x.getContentLength())), n = 0; if (u.act.getCacheDir().getUsableSpace() < all * 3) throw new IOException("room"); byte[] b = new byte[65536]; try (InputStream in = x.getInputStream(); OutputStream o = new FileOutputStream(to)) { for (int k; (k = in.read(b)) > 0; ) { o.write(b, 0, k); h.update(b, 0, k); n += k; done = Math.min(1, n / (float) all); } } } finally { x.disconnect(); }
        StringBuilder s = new StringBuilder(); for (byte q : h.digest()) s.append(String.format("%02x", q)); if (!s.toString().equalsIgnoreCase(f.getString("sha256"))) throw new IOException("other file"); install(u.act.getApplicationContext(), to);
      } catch (Exception e) { android.util.Log.w("Update", e); String m = String.valueOf(e.getMessage()); u.hub.ui.post(() -> fail(m.equals("room") ? "The TV needs more free space for the update." : m.equals("other file") ? "The download was damaged, so I left it. Try again." : "The download stopped. Try again.")); } finally { to.delete(); }
    }).start();
  }
  private static void install(Context c, File f) throws IOException {
    PackageInstaller i = c.getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); p.setAppPackageName(c.getPackageName()); p.setSize(f.length()); if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED); int id = i.createSession(p);
    try (PackageInstaller.Session s = i.openSession(id)) { try (InputStream in = new FileInputStream(f); OutputStream o = s.openWrite("app", 0, f.length())) { byte[] b = new byte[65536]; for (int k; (k = in.read(b)) > 0; ) o.write(b, 0, k); s.fsync(o); } s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Done.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender()); }
  }
  /** Android's answer. It asks the owner once more; only then is anything replaced. */
  public static final class Done extends BroadcastReceiver {
    @SuppressWarnings("deprecation") @Override public void onReceive(Context c, Intent i) { int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99); if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent q = i.getParcelableExtra(Intent.EXTRA_INTENT); if (q != null) Apps.start(c, q); } else if (s != PackageInstaller.STATUS_SUCCESS && me != null) { String m = s == PackageInstaller.STATUS_FAILURE_ABORTED ? "Not updated. You can do it any time." : s == PackageInstaller.STATUS_FAILURE_STORAGE ? "The TV needs more free space for the update." : "The TV didn't accept the update."; android.util.Log.w("Update", s + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); Update x = me; x.u.hub.ui.post(() -> x.fail(m)); } }
  }

  private String[] buttons() { return state == ASK ? new String[]{"Update now", "Later"} : state == LOAD || state == LOOK ? new String[0] : state == WRONG && newer() ? new String[]{"Try again", "Close"} : new String[]{"Close"}; }
  @Override void paint(Layers l, float dt, float a) {
    JSONObject f = found; l.box(0, 0, l.W, l.H, 0, 0xFF000000, a * .35f); l.push(0, (1 - a) * 40 * d, .95f + .05f * a, 480 * d, 270 * d, a); JSONArray n = f == null ? null : f.optJSONArray("notes"); int lines = state != ASK || n == null ? 0 : Math.min(5, n.length()); float h = 214 + Math.max(1, lines) * 27, x = 220, y = 270 - h / 2; l.glow(480 * d, 270 * d, 760 * d, u.accent, .22f, 0); u.glass(l, x, y, 520, h, 34, 0xB80E1118, 1);
    u.text(l, state == ASK ? "Update available" : state == LOAD ? done < 1 ? "Getting the update" : "Installing" : state == LOOK ? "Looking for updates" : state == NEWEST ? "You have the newest version" : "That didn't work", 28, Type.bold, x + 34, y + 56, -1, 1, Layers.LEFT, 450); String v = f == null ? "" : f.optString("name"); u.text(l, state == ASK || state == LOAD ? "Version " + v + ". Yours is " + name(u.act) : "Version " + name(u.act), 14.5f, Type.regular, x + 35, y + 82, Ui.SUB, 1);
    for (int i = 0; i < lines; i++) { u.box(l, x + 36, y + 115 + i * 27, 6, 6, 3, u.accent, 1); u.text(l, n.optString(i), 15.5f, Type.medium, x + 54, y + 123.5f + i * 27, -1, 1, Layers.LEFT, 430); }
    if (state == LOAD || state == LOOK) { l.poke(); bar = near(bar, state == LOOK ? .5f + .5f * (float) Math.sin(u.time * 3) : done, 9, dt); u.box(l, x + 36, y + 122, 448, 8, 4, 0x33FFFFFF, 1); u.box(l, x + 36, y + 122, Math.max(8, 448 * bar), 8, 4, u.accent, 1); if (state == LOAD) u.text(l, done < 1 ? Math.round(done * 100) + "%" : "If your TV asks once more: press down, then right to \"Install\", then OK. This screen starts again by itself.", 14, Type.regular, x + 36, y + 158, Ui.SUB, 1, Layers.LEFT, 448); } else if (state == WRONG) l.para(wrong, 16, Type.regular, (x + 36) * d, (y + 104) * d, 440 * d, 3, -1, 1, false);
    String[] b = buttons(); float bx = x + 34, by = y + h - 72; for (int i = 0; i < b.length; i++) { float w = u.width(l, b[i], 16, Type.bold) + 52; if (i == at) { if (hx == 0) hx = bx; hx = near(hx, bx, 20, dt); u.glass(l, bx, by, w, 44, 22, Ui.PANE, 1); u.box(l, hx, by, w, 44, 22, u.accent, 1); } else u.glass(l, bx, by, w, 44, 22, Ui.PANE, 1); u.text(l, b[i], 16, Type.bold, bx + w / 2, by + 28, i == at ? Ui.DARK : -1, 1, Layers.CENTRE, 0); bx += w + 12; } l.pop();
  }
  @Override void key(int k, int n) {
    if (n > 0) return; if (state == LOAD) { if (k == Ui.BACK) close(); return; } String[] b = buttons(); if (k == Ui.BACK) { later(); return; } if (k == Ui.LEFT && at > 0 || k == Ui.RIGHT && at < b.length - 1) { at += k == Ui.LEFT ? -1 : 1; u.sounds.tick(); } else if (k == Ui.OK && b.length > 0) { u.sounds.drop(); if (at == 0 && b.length == 2) load(); else later(); }
  }
  /** Asks again tomorrow. */ private void later() { if (newer()) { u.hub.prefs.edit().putLong("updateLater", System.currentTimeMillis() + 20 * 3_600_000L).apply(); told = 0; } close(); }
}
