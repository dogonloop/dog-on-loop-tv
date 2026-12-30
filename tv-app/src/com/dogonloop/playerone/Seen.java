package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/** What was watched from the phone and where it stopped, so it can go on from the TV alone. One entry per show. */
final class Seen {
  static final class Spot { String show = "", part = ""; long at, len, when; JSONObject job; File pic; long seen; /** The app it goes on in, when that isn't our own player. */ String in() { return job.optString("in"); } String face() { return !job.optString("back").isEmpty() ? job.optString("back") : job.has("vid") ? "https://i.ytimg.com/vi/" + job.optString("vid") + "/hqdefault.jpg" : "file:" + pic.getPath() + "?" + seen; } float done() { return len > 0 ? Math.min(1, at / (float) len) : 0; } String left() { long m = Math.max(1, (len - at) / 60_000); return len <= 0 ? job.optString("note") : m >= 60 ? m / 60 + " h " + m % 60 + " min left" : m + " min left"; } }
  private static Seen me; static synchronized Seen get(Context c) { if (me == null) me = new Seen(c.getApplicationContext()); return me; }
  private final File file, dir; private final ExecutorService work = Executors.newSingleThreadExecutor(); volatile List<Spot> list = new ArrayList<>();
  private final Context app; private Seen(Context c) {
    app = c;     file = new File(c.getFilesDir(), "seen.json"); dir = new File(c.getFilesDir(), "seen"); dir.mkdirs(); List<Spot> l = new ArrayList<>(); if (file.exists()) try (InputStream in = new FileInputStream(file)) { JSONArray a = new JSONArray(new String(Net.all(in), "UTF-8")); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Spot s = new Spot(); s.show = o.getString("show"); s.part = o.optString("part"); s.at = o.optLong("at"); s.len = o.optLong("len"); s.when = o.optLong("when"); s.job = o.getJSONObject("job"); s.pic = pic(s.show); s.seen = s.pic.lastModified(); l.add(s); } } catch (Exception e) { /* it starts empty */ } list = l;
  }
  private static String key(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
  private File pic(String show) { return new File(dir, Integer.toHexString(key(show).hashCode()) + ".jpg"); }
  /** "Naruto  ·  Episode 70" is the show and the part. */
  static String[] split(String title) { int i = title.indexOf("  \u00B7  "); return i < 0 ? new String[]{title, ""} : new String[]{title.substring(0, i), title.substring(i + 5)}; }
  void put(Cinema.Job j, long at, long len, Bitmap look) {
    if (Hub.get(app).on(Hub.PRIVATE)) return; String[] n = split(j.title); if (len < 240_000 || j.raw == null || n[0].isEmpty()) return; if (at < 30_000) { boolean had = false; for (Spot x : list) had |= key(x.show).equals(key(n[0])); if (!had) return; } /* a show that was already there moves on to its next episode at once */ Spot s = new Spot(); s.show = n[0]; s.part = n[1]; s.at = at; s.len = len; s.when = System.currentTimeMillis(); s.job = j.raw; s.pic = pic(s.show); s.seen = s.when; List<Spot> l = new ArrayList<>(list); Net.drop(l, x -> key(x.show).equals(key(s.show))); if (j.next || at < len * .94f || len - at > 150_000) l.add(0, s); while (l.size() > 16) l.remove(16).pic.delete(); list = l;
    work.execute(() -> { try { if (look != null) try (OutputStream o = new FileOutputStream(s.pic)) { look.compress(Bitmap.CompressFormat.JPEG, 86, o); } JSONArray a = new JSONArray(); for (Spot x : l) a.put(new JSONObject().put("show", x.show).put("part", x.part).put("at", x.at).put("len", x.len).put("when", x.when).put("job", x.job)); File t = new File(file.getPath() + ".new"); try (OutputStream o = new FileOutputStream(t)) { o.write(a.toString().getBytes("UTF-8")); } t.renameTo(file); } catch (Exception e) { android.util.Log.w("Seen", e); } });
  }
  /** An episode in the YouTube app. Without a part, the show is finished. */
  void free(String show, String part, long at, long len, String list, String vid) {
    if (Hub.get(app).on(Hub.PRIVATE)) return; Spot o = null; for (Spot x : this.list) if (key(x.show).equals(key(show))) o = x; if (part == null) { if (o != null && o.job.has("vid")) drop(o); return; } boolean same = o != null && vid.equals(o.job.optString("vid")); if (at < 30_000 && (o == null || !o.job.has("vid") || same) || same && Math.abs(at - o.at) < 4000) return;
    Spot s = new Spot(); s.show = show; s.part = part; s.at = at; s.len = len; s.seen = s.when = System.currentTimeMillis(); s.pic = pic(show); try { s.job = new JSONObject().put("list", list).put("vid", vid); } catch (JSONException e) { return; } List<Spot> l = new ArrayList<>(this.list); Net.drop(l, x -> key(x.show).equals(key(show))); l.add(0, s); while (l.size() > 16) l.remove(16).pic.delete(); this.list = l; work.execute(() -> write(l));
  }
  /** Any other video in the YouTube app, once YouTube is connected. The latest three stay. */
  void tube(String vid, String name, long at, long len) {
    if (Hub.get(app).on(Hub.PRIVATE) || name.isEmpty()) return; Spot o = null; for (Spot x : list) if (vid.equals(x.job.optString("vid"))) o = x; if (o != null && !o.job.has("tube")) return; if (at > len * .94f) { if (o != null) drop(o); return; } if (o != null && Math.abs(at - o.at) < 4000) return;
    try { put(name, "", at, len, new JSONObject().put("vid", vid).put("tube", 1).put("in", "YouTube"), "tube", 3, null); } catch (JSONException e) { /* cannot happen */ }
  }
  /** A film or an episode in Netflix, Prime Video and the like. The app itself knows the place; this opens the right page there. */
  void app(String pkg, String show, String part, long at, long len) {
    if (Hub.get(app).on(Hub.PRIVATE) || show.isEmpty()) return; Spot o = null; for (Spot x : list) if (key(x.show).equals(key(show))) o = x; if (o != null && !o.job.has("app")) return; boolean over = at > len * .94f; if (over && part.isEmpty()) { if (o != null) drop(o); return; } if (o != null && o.part.equals(part) && Math.abs(at - o.at) < 20_000) return;
    try { JSONObject j = new JSONObject().put("app", pkg).put("in", label(pkg)); if (o != null) j.put("back", o.job.optString("back")).put("uri", o.job.optString("uri")).put("found", o.job.optBoolean("found")); boolean ask = !j.optBoolean("found"); j.put("found", true); if (over) j.put("note", "The next episode"); put(show, part, over ? 0 : at, over ? 0 : len, j, "app", 8, Hub.arts.get(pkg));
      if (ask) new Thread(() -> { Titles t = Titles.me; String[] f = t == null ? null : t.place(show, pkg); if (f == null) return; Hub.get(app).ui.post(() -> { for (Spot x : list) if (key(x.show).equals(key(show)) && x.job.has("app")) try { x.job.put("back", f[0]).put("uri", f[1]); } catch (JSONException e) { /* cannot happen */ } list = new ArrayList<>(list); List<Spot> l = list; work.execute(() -> write(l)); Hub.get(app).changed.run(); }); }, "Seen").start();
    } catch (JSONException e) { /* cannot happen */ }
  }
  private String label(String pkg) { try { android.content.pm.PackageManager m = app.getPackageManager(); return m.getApplicationLabel(m.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return "another app"; } }
  private void put(String show, String part, long at, long len, JSONObject job, String kind, int max, Bitmap look) { Spot s = new Spot(); s.show = show; s.part = part; s.at = at; s.len = len; s.seen = s.when = System.currentTimeMillis(); s.pic = pic(show); s.job = job; List<Spot> l = new ArrayList<>(list); Net.drop(l, x -> key(x.show).equals(key(show))); l.add(0, s); int n = 0; for (int i = 0; i < l.size(); i++) if (l.get(i).job.has(kind) && ++n > max || i >= 16) l.remove(i--).pic.delete(); list = l; work.execute(() -> { if (look != null && !s.pic.exists()) try (OutputStream o = new FileOutputStream(s.pic)) { look.compress(Bitmap.CompressFormat.JPEG, 86, o); } catch (Exception e) { /* without a picture */ } write(l); }); }
  private void write(List<Spot> l) { try { JSONArray a = new JSONArray(); for (Spot x : l) a.put(new JSONObject().put("show", x.show).put("part", x.part).put("at", x.at).put("len", x.len).put("when", x.when).put("job", x.job)); File t = new File(file.getPath() + ".new"); try (OutputStream o = new FileOutputStream(t)) { o.write(a.toString().getBytes("UTF-8")); } t.renameTo(file); } catch (Exception e) { android.util.Log.w("Seen", e); } }
  void clear() { List<Spot> l = list; list = new ArrayList<>(); for (Spot s : l) forget(s); work.execute(() -> { for (Spot s : l) s.pic.delete(); write(new ArrayList<>()); }); }
  /** The mark in the list of episodes goes too. */
  private void forget(Spot s) { if (s.job.has("vid") && !s.job.has("tube")) Hub.get(app).prefs.edit().remove("ep_" + s.job.optString("list")).apply(); }
  void drop(Spot s) { List<Spot> l = new ArrayList<>(list); l.remove(s); list = l; forget(s); work.execute(() -> { s.pic.delete(); try { JSONArray a = new JSONArray(); for (Spot x : l) a.put(new JSONObject().put("show", x.show).put("part", x.part).put("at", x.at).put("len", x.len).put("when", x.when).put("job", x.job)); try (OutputStream o = new FileOutputStream(file)) { o.write(a.toString().getBytes("UTF-8")); } } catch (Exception e) { /* next time */ } }); }
  /** For the phones. */
  JSONArray json() throws JSONException { JSONArray a = new JSONArray(); for (Spot s : list) { String f = s.face(); a.put(new JSONObject().put("i", id(s)).put("show", s.show).put("part", s.part).put("left", s.left()).put("in", s.in()).put("done", Math.round(s.done() * 100)).put("p", f.startsWith("http") ? f : "/seen.jpg?i=" + id(s) + "&v=" + s.seen)); } return a; }
  private static String id(Spot s) { return Integer.toHexString(key(s.show).hashCode()); } Spot of(String id) { for (Spot s : list) if (id(s).equals(id)) return s; return null; }
  /** Goes on where it stopped. */
  static String go(Context c, Spot s) { if (s.job.has("tube")) return Tube.go(c, s.job.optString("vid"), s.at) ? "ok" : "Couldn't open YouTube"; if (s.job.has("app")) return Titles.open(c, s.job.optString("app"), s.job.optString("uri")) ? "ok" : s.in() + " isn't on this TV any more"; if (s.job.has("vid")) return Titles.youtube(c, s.job.optString("list"), s.job.optString("vid"), s.show) ? "ok" : "Couldn't open YouTube"; try { Cinema.Job j = Cinema.Job.from(s.job); j.at = Math.max(0, s.at - 4000); j.key = s.job.optString("tvkey"); return Cinema.play(c, j); } catch (JSONException e) { return "That video can't be opened again"; } }
}
