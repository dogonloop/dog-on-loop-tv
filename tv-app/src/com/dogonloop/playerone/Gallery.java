package com.dogonloop.playerone;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/** An album from the phone. The TV follows the finger on the phone, and keeps the photos, so a slideshow goes on when the phone is put away. */
final class Gallery extends Part {
  /** What the phone last asked for. It waits here until the home screen is there to show it. */
  private static volatile Gallery me; private static volatile Job next; private static final class Job { String s = "", title = "", key = ""; int n, at; boolean[] have, film; File dir; }
  private Job j = new Job(); private int at, every = 5; private boolean play; private final Spring pos = new Spring(0, 210, 1); private float drag, mix = 1, sx = .5f, sy = .5f, size = 1, tx = .5f, ty = .5f, to = 1; private int old = -1; private long since, moved; private final Map<Integer, Bitmap[]> ready = new ConcurrentHashMap<>(); private final Set<Integer> busy = Collections.newSetFromMap(new ConcurrentHashMap<>()), up = new HashSet<>(); private final ExecutorService work = Executors.newFixedThreadPool(2, r -> { Thread t = new Thread(r, "Gallery"); t.setPriority(4); return t; });
  /** The part that was zoomed into, sent again in full sharpness. */ private volatile Bitmap crop; private volatile float[] place; private int cropOf = -1, cropNo; private long cropKey;
  Gallery(Ui u) { super(u); me = this; }

  // ---- from the phone, on any thread
  static String begin(PhoneService c, String s, int n, int at, String title, String key) {
    if (!s.matches("[0-9a-f]{4,16}") || n < 1 || n > 20_000) return "Couldn't open the album"; File all = new File(c.getCacheDir(), "album"), d = new File(all, s); if (c.getCacheDir().getUsableSpace() < 400_000_000L) return "The TV's memory is full"; File[] l = all.listFiles(); if (l != null) for (File x : l) { File[] in = x.listFiles(); if (in != null) for (File f : in) f.delete(); x.delete(); } d.mkdirs();
    Job j = new Job(); j.s = s; j.n = n; j.at = Math.max(0, Math.min(n - 1, at)); j.title = title.length() > 60 ? title.substring(0, 60) : title; j.key = key; j.have = new boolean[n]; j.film = new boolean[n]; j.dir = d; next = j; if (!Hub.get(c).awake()) c.wake(); Gallery m = me; if (HomeActivity.showing && m != null) { Hub.get(c).ui.post(() -> { m.u.home(); m.start(); }); return "ok"; } return Apps.start(c, new Intent(c, HomeActivity.class).putExtra("album", 1)) ? "ok" : "The TV couldn't open the album";
  }
  /** One photo, already in the TV's size. rect says which part of the photo it is, when it is only a part. */
  static String photo(PhoneService c, String s, int i, boolean film, String rect, InputStream in, long len) throws IOException {
    Job j = next; if (j == null || !j.s.equals(s) || i < 0 || i >= j.n || len < 100 || len > 12_000_000) return "gone"; byte[] b = new byte[(int) len]; int n = 0, k; while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; if (n < b.length) return "The transfer stopped early"; Gallery m = me;
    if (!rect.isEmpty()) { String[] r = rect.split(","); Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length); if (x != null && r.length == 4 && m != null) Hub.get(c).ui.post(() -> { if (m.j != j || m.at != i) return; m.crop = x; m.cropOf = i; m.cropNo++; m.place = new float[]{Float.parseFloat(r[0]), Float.parseFloat(r[1]), Float.parseFloat(r[2]), Float.parseFloat(r[3])}; m.u.layers.poke(); }); return "ok"; }
    File f = new File(j.dir, i + ".new"); try (OutputStream o = new FileOutputStream(f)) { o.write(b); } f.renameTo(new File(j.dir, i + ".jpg")); j.film[i] = film; j.have[i] = true; if (m != null) Hub.get(c).ui.post(() -> m.u.layers.poke()); Live.poke(); return "ok";
  }
  static String order(String v) { Gallery m = me; if (m == null) return "ok"; String[] x = v.split(" "); m.u.hub.ui.post(() -> { try { m.act(x); } catch (RuntimeException e) { /* a wrong number */ } }); return "ok"; }
  /** For the phones. Empty when no album is open. */
  static JSONObject state() { Gallery m = me; JSONObject o = new JSONObject(); if (m != null && m.open) try { int got = 0; for (boolean b : m.j.have) if (b) got++; o.put("s", m.j.s).put("at", m.at).put("n", m.j.n).put("play", m.play).put("every", m.every).put("got", got); } catch (JSONException e) { /* cannot happen */ } return o; }
  static boolean waits() { return next != null && me != null && me.j != next; }

  // ---- on the TV
  void start() { Job x = next; if (x == null || x == j) return; clean(); j = x; at = j.at; pos.jump(at); drag = 0; old = -1; mix = 1; play = false; flat(true); since = moved = SystemClock.elapsedRealtime(); open(); Live.poke(); }
  private void clean() { for (int i : up) { u.layers.drop(tag(i, 0)); u.layers.drop(tag(i, 1)); } up.clear(); ready.clear(); busy.clear(); }
  @Override void close() { super.close(); play = false; next = null; Live.poke(); }
  private void act(String[] x) {
    if (!open) return; u.touch(); switch (x[0]) {
      case "at": go(Integer.parseInt(x[1])); break; case "drag": drag = Math.max(-1, Math.min(1, Float.parseFloat(x[1]))); break; case "zoom": to = Math.max(1, Math.min(9, Float.parseFloat(x[1]))); tx = Float.parseFloat(x[2]); ty = Float.parseFloat(x[3]); break;
      case "play": play = x[1].equals("1"); since = moved = SystemClock.elapsedRealtime(); flat(false); break; case "every": every = Math.max(2, Math.min(60, Integer.parseInt(x[1]))); break; case "end": close(); break;
    } Live.poke();
  }
  private void flat(boolean now) { to = 1; tx = ty = .5f; if (now) { size = 1; sx = sy = .5f; } crop = null; place = null; }
  private void go(int n) { n = Math.max(0, Math.min(j.n - 1, n)); drag = 0; if (n == at) return; if (Math.abs(n - pos.v) > 1.6f) fade(n); else at = n; flat(false); since = moved = SystemClock.elapsedRealtime(); Live.poke(); }
  private void fade(int n) { old = at; at = n; mix = 0; pos.jump(n); }
  private long tag(int i, int what) { return Layers.id("album" + j.s + "/" + i + "/" + what); }
  /** The photo as it is drawn, and its soft background. */
  private Layers.Tex[] tex(Layers l, int i, boolean calm) {
    if (i < 0 || i >= j.n) return null; Layers.Tex p = l.have(tag(i, 0)), b = l.have(tag(i, 1)); if (p != null && b != null) return new Layers.Tex[]{p, b}; Bitmap[] r = calm || i == at ? ready.remove(i) : null; if (r != null) { up.add(i); busy.remove(i); return new Layers.Tex[]{l.put(tag(i, 0), r[0]), l.put(tag(i, 1), r[1])}; }
    if (j.have[i] && !ready.containsKey(i) && busy.add(i)) { Job q = j; work.execute(() -> { Bitmap x = null; try { BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; String f = new File(q.dir, i + ".jpg").getPath(); BitmapFactory.decodeFile(f, o); o.inSampleSize = o.outWidth > 2600 || o.outHeight > 1500 ? 2 : 1; o.inJustDecodeBounds = false; x = BitmapFactory.decodeFile(f, o); } catch (Throwable e) { /* it stays empty */ } if (x == null || q != j) return; Bitmap s = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(x, 12, 7, true), 40, 23, true), 160, 90, true); ready.put(i, new Bitmap[]{x, s}); u.hub.ui.post(() -> u.layers.poke()); }); } return null;
  }
  private boolean one(Layers l, int i, float off, float a, float zoom, boolean calm) {
    if (i < 0 || i >= j.n || a < .01f || Math.abs(off) >= Ui.W + 30) return false; Layers.Tex[] t = tex(l, i, calm); if (t == null) { if (i == at) u.text(l, j.have[i] ? "" : "Coming from your phone", 18, Type.medium, 480 + off, 276, Ui.SUB, a * clamp((SystemClock.elapsedRealtime() - moved - 500) / 400f), Layers.CENTRE, 0); return false; }
    l.push(off * d, 0, 1); l.pic(t[1], 0, 0, Ui.W * d, Ui.H * d, 0, 0xFF707070, a); float k = Math.min(Ui.W / (float) t[0].w, Ui.H / (float) t[0].h) * zoom, w = t[0].w * k, h = t[0].h * k, x = zoom > 1.001f && i == at && !play ? 480 - sx * w : 480 - w / 2, y = zoom > 1.001f && i == at && !play ? 270 - sy * h : 270 - h / 2;
    l.pic(t[0], x * d, y * d, w * d, h * d, 0, -1, a); if (i == cropOf && crop != null && place != null && zoom > 1.05f) { long ck = Layers.id("albumcrop" + cropNo); if (ck != cropKey) { l.drop(cropKey); cropKey = ck; } Layers.Tex c = l.put(ck, crop); l.pic(c, (x + place[0] * w) * d, (y + place[1] * h) * d, place[2] * w * d, place[3] * h * d, 0, -1, a * l.fresh(c)); }
    if (j.film[i] && zoom < 1.3f) { u.glass(l, 480 - 38, 270 - 38, 76, 76, 38, 0x8C0E1118, a); u.icon(l, Icons.PLAY, 482, 270, 34, -1, a); } l.pop(); return true;
  }
  @Override void paint(Layers l, float dt, float a) {
    if (j.n == 0) return; long now = SystemClock.elapsedRealtime(); pos.to = at - drag; pos.step(dt); size = near(size, to, 16, dt); sx = near(sx, tx, 18, dt); sy = near(sy, ty, 18, dt); if (Math.abs(size - to) > .0005f || Math.abs(sx - tx) > .0002f || Math.abs(sy - ty) > .0002f) l.poke(); u.box(l, 0, 0, Ui.W, Ui.H, 0, 0xFF000000, a); boolean calm = Math.abs(pos.v - pos.to) < .02f && mix >= 1;
    int n = at + 1 >= j.n ? 0 : at + 1; if (play) { l.poke(); if (now - since > every * 1000L && j.n > 1 && (l.have(tag(n, 0)) != null || ready.containsKey(n))) { fade(n); since = now; Live.poke(); } else if (now - since > every * 1000L && !j.have[n] && has(0) && n != 0 && now - since > every * 1000L + 9000) { fade(0); since = now; Live.poke(); } }
    if (mix < 1) { mix = Math.min(1, mix + dt / (play ? 1.15f : .3f)); l.poke(); } float e = mix * mix * (3 - 2 * mix), slow = play ? 1 + .05f * clamp((now - since) / (every * 1000f + 1200)) : 1;
    if (mix < 1 && old >= 0) one(l, old, 0, a, play ? 1.05f : 1, false); if (play || mix < 1) one(l, at, 0, a * e, play ? slow : size, true); else { int f = (int) Math.floor(pos.v); for (int i = f; i <= f + 1; i++) one(l, i, (i - pos.v) * (Ui.W + 26), a, i == at ? size : 1, calm); }
    if (calm) { tex(l, at, true); tex(l, n, true); tex(l, at - 1, true); for (Iterator<Integer> q = up.iterator(); q.hasNext(); ) { int i = q.next(); if (Math.abs(i - at) > 1 && i != n && i != old) { l.drop(tag(i, 0)); l.drop(tag(i, 1)); q.remove(); } } Net.drop(ready.keySet(), i -> { boolean far = Math.abs(i - at) > 2 && i != n; if (far) busy.remove(i); return far; }); if (mix >= 1) old = -1; }
    float c = clamp((2600 - (now - moved)) / 500f) * a; if (c > .01f) { l.poke(); String s = (at + 1) + " of " + j.n; float w = u.width(l, s, 14, Type.medium), q = j.title.isEmpty() ? 0 : u.width(l, j.title, 14, Type.medium) + 14; u.box(l, 40, 482, w + q + 32, 32, 16, 0x99080A0F, c); if (q > 0) u.text(l, j.title, 14, Type.medium, 56, 503, -1, c); u.text(l, s, 14, Type.medium, 56 + q, 503, Ui.SUB, c); }
  }
  private boolean has(int i) { return i >= 0 && i < j.n && j.have[i]; }
  @Override void key(int k, int n) {
    if (k == Ui.BACK) { close(); return; } if (k == Ui.LEFT || k == Ui.RIGHT) { if (n > 0 && SystemClock.elapsedRealtime() - moved < 260) return; int x = at + (k == Ui.LEFT ? -1 : 1); if (x < 0 || x >= j.n) return; u.sounds.tick(); play = false; go(x); }
    else if (k == Ui.OK) { if (j.film[at]) { try { if (!Live.ask(j.key, new JSONObject().put("what", "video").put("at", at).put("s", j.s))) u.say("Open Dog on Loop on your phone to play the video"); } catch (JSONException e) { /* cannot happen */ } } else act(new String[]{"play", play ? "0" : "1"}); }
  }
}
