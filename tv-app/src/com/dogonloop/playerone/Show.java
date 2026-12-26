package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import java.net.URLEncoder;
import java.util.*;
/** The artwork, logo and story of what is playing, for the title screen. Found once per show, so the next episode has it at once. */
final class Show {
  final String name; volatile Bitmap back, logo; volatile String text = "", facts = "", id = ""; volatile boolean film, done; private volatile String[][] eps = {}; private Show(String n) { name = n; }
  /** Name and story of "Season 2, Episode 5", or of "Episode 70" counted through all seasons. Null when unknown. */
  String[] episode(String part) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:Season (\\d+), )?Episode (\\d+)").matcher(part); String[][] l = eps; if (!m.matches() || l.length == 0) return null; int s = m.group(1) == null ? Titles.season(name) : Integer.parseInt(m.group(1)), e = Integer.parseInt(m.group(2)); String[] x = null; if (s > 0) { for (String[] q : l) if (q[0].equals("" + s) && q[1].equals("" + e)) x = q; } else if (e >= 1 && e <= l.length) x = l[e - 1]; return x == null || x[2].isEmpty() || x[2].matches("(?i)episode \\d+") ? null : new String[]{x[2], x[3]};
  }
  /** Season, episode, and the number counted through all seasons, or 0 when that isn't known. Null for something that is no episode. */
  int[] place(String part) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:Season (\\d+), )?Episode (\\d+)").matcher(part); if (!m.matches()) return null; String[][] l = eps; int s = m.group(1) == null ? Titles.season(name) : Integer.parseInt(m.group(1)), e = Integer.parseInt(m.group(2)); if (s > 0) { for (int i = 0; i < l.length; i++) if (l[i][0].equals("" + s) && l[i][1].equals("" + e)) return new int[]{s, e, i + 1}; return new int[]{s, e, s == 1 ? e : 0}; } return e >= 1 && e <= l.length ? new int[]{Integer.parseInt(l[e - 1][0]), Integer.parseInt(l[e - 1][1]), e} : new int[]{1, e, e};
  }
  private void learn(String id, boolean series) throws Exception {
    org.json.JSONObject o = Net.json("https://v3-cinemeta.strem.io/meta/" + (series ? "series/" : "movie/") + id + ".json").getJSONObject("meta"); if (text.isEmpty()) text = o.optString("description"); org.json.JSONArray a = o.optJSONArray("videos"); if (a == null || !series) return; List<String[]> l = new ArrayList<>(); for (int i = 0; i < a.length(); i++) { org.json.JSONObject v = a.getJSONObject(i); int s = v.optInt("season"), e = v.optInt("episode", v.optInt("number")); if (s < 1 || e < 1) continue; l.add(new String[]{"" + s, "" + e, v.optString("name", v.optString("title")).trim(), v.optString("overview", v.optString("description")).trim()}); }
    Collections.sort(l, (x, y) -> { int k = Integer.parseInt(x[0]) - Integer.parseInt(y[0]); return k != 0 ? k : Integer.parseInt(x[1]) - Integer.parseInt(y[1]); }); eps = l.toArray(new String[0][]);
  }
  private static final LinkedHashMap<String, Show> known = new LinkedHashMap<>();
  /** Calls back on the main thread every time something new is there. */
  static synchronized Show of(Context c, String name, boolean series, Runnable news) {
    String k = name.toLowerCase(Locale.ROOT); Show s = known.get(k); if (s != null) return s; Show x = new Show(name); known.put(k, x); if (known.size() > 3) known.remove(known.keySet().iterator().next()); Handler ui = new Handler(Looper.getMainLooper());
    new Thread(() -> { try {
      Titles t = Titles.me; if (t == null) return; String q = name.replaceAll("(?i)\\s*\\((dub|sub|dubbed|subbed|uncut|tv)\\)|\\b(dub|sub)$", "").trim(); Titles.Title f = t.best(q, series); if (f == null) return; x.text = f.text; x.facts = f.facts(); x.film = f.type.equals("movie"); x.id = f.id; ui.post(news);
      if (!f.back.isEmpty()) { x.back = get(f.back, 1280); ui.post(news); } if (!f.logo.isEmpty()) try { x.logo = get(f.logo, 720); ui.post(news); } catch (Exception e) { /* its name is written instead */ } if (f.id.startsWith("tt")) { x.learn(f.id, !f.type.equals("movie")); ui.post(news); }
    } catch (Throwable e) { android.util.Log.i("Show", "no artwork: " + e); } finally { x.done = true; ui.post(news); } }, "Show").start(); return x;
  }
  private static Bitmap get(String url, int wide) throws Exception { byte[] b = Net.bytes(url); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, o); o.inSampleSize = Math.max(1, o.outWidth / wide); o.inJustDecodeBounds = false; return BitmapFactory.decodeByteArray(b, 0, b.length, o); }
}
