package com.dogonloop.playerone;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.json.*;
/** Tells once when a show from "My list" has a new episode. Anime times come from AniList, series from Cinemeta. */
final class News {
  private static long asked; private static boolean busy; private static final Queue<String> say = new ConcurrentLinkedQueue<>();
  /** Something to say on the home screen, or null. */ static String next() { return say.poll(); }
  /** Main thread, about once a minute. Asks the web every three hours; the moment an episode comes out needs no question at all. */
  static void look(Titles t, Hub h) {
    List<Titles.Title> l = t.mine.list; long now = android.os.SystemClock.elapsedRealtime(); if (l.isEmpty()) return; due(l, h); if (busy || asked > 0 && now - asked < 3 * 3_600_000L) return; asked = now; busy = true; List<Titles.Title> all = new ArrayList<>(l);
    new Thread(() -> { try { anime(all, h); for (int i = 0, n = 0; i < all.size() && n < 12; i++) if (all.get(i).type.equals("series") && all.get(i).id.startsWith("tt")) { n++; try { series(all.get(i), h); } catch (Exception e) { /* the next one then */ } } } catch (Exception e) { asked = android.os.SystemClock.elapsedRealtime() - 3 * 3_600_000L + 600_000; } finally { busy = false; } }, "News").start();
  }
  private static void due(List<Titles.Title> l, Hub h) { long now = System.currentTimeMillis(); for (Titles.Title t : l) { String[] x = h.prefs.getString("air_" + t.id, "").split("\\|"); if (x.length == 2 && Long.parseLong(x[1]) < now) { h.prefs.edit().remove("air_" + t.id).apply(); out(t, x[0], h, Long.parseLong(x[1])); } } }
  private static void out(Titles.Title t, String part, Hub h, long at) { String k = t.id + " " + part; if (h.prefs.getString("told_" + t.id, "").equals(k)) return; h.prefs.edit().putString("told_" + t.id, k).apply(); if (System.currentTimeMillis() - at > 3 * 86_400_000L) return; t.soon = part + " is out"; say.add(t.name + ": " + part + " is out"); }
  private static void anime(List<Titles.Title> l, Hub h) throws Exception {
    StringBuilder ids = new StringBuilder(); Map<String, Titles.Title> by = new HashMap<>(); for (Titles.Title t : l) if (t.type.equals("anime") && t.id.matches("a\\d+")) { ids.append(ids.length() > 0 ? "," : "").append(t.id.substring(1)); by.put(t.id, t); } if (ids.length() == 0) return;
    JSONArray a = new JSONObject(Net.post("https://graphql.anilist.co", new JSONObject().put("query", "{Page(perPage:40){media(id_in:[" + ids + "],type:ANIME){id nextAiringEpisode{episode airingAt}}}}").toString())).getJSONObject("data").getJSONObject("Page").getJSONArray("media");
    for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i), n = o.optJSONObject("nextAiringEpisode"); if (n != null) h.prefs.edit().putString("air_a" + o.getInt("id"), "Episode " + n.getInt("episode") + "|" + n.getLong("airingAt") * 1000).apply(); }
  }
  private static void series(Titles.Title t, Hub h) throws Exception {
    JSONArray v = Net.json("https://v3-cinemeta.strem.io/meta/series/" + t.id + ".json").getJSONObject("meta").optJSONArray("videos"); if (v == null) return; SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ROOT); f.setTimeZone(TimeZone.getTimeZone("UTC")); long now = System.currentTimeMillis(), soon = Long.MAX_VALUE, last = 0; String next = "", was = "";
    for (int i = 0; i < v.length(); i++) { JSONObject o = v.getJSONObject(i); if (o.optInt("season") < 1) continue; long at; try { at = f.parse(o.optString("released")).getTime(); } catch (Exception e) { continue; } String part = "Season " + o.optInt("season") + ", Episode " + o.optInt("episode", o.optInt("number")); if (at > now && at < soon) { soon = at; next = part; } if (at <= now && at > last) { last = at; was = part; } }
    if (soon < Long.MAX_VALUE) h.prefs.edit().putString("air_" + t.id, next + "|" + soon).apply(); if (last > now - 2 * 86_400_000L) out(t, was, h, last);
  }
}
