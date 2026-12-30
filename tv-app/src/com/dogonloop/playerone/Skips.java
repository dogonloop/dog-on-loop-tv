package com.dogonloop.playerone;
import java.net.URLEncoder;
import java.util.*;
import org.json.*;
/**
 * Where the intro, the recap and the credits of an episode are, to the second. Viewers have written that down in two lists: IntroDB (introdb.app) for series and AniSkip (aniskip.com) for anime.
 * They are asked for a show and an episode, and for nothing else.
 */
final class Skips {
  static final class Part { final String kind; final long from, to; Part(String k, double a, double b) { kind = k; from = Math.max(0, Math.round(a * 1000)); to = Math.round(b * 1000); } String label() { return "Skip " + kind; } }
  /** Apps that show a button of their own over the intro. It has the highlight, so OK presses it. */
  private static final Set<String> OWN = new HashSet<>(Arrays.asList("com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "in.startv.hotstar", "com.jio.media.stb.ondemand", "com.crunchyroll.crunchyroid", "com.sonyliv", "com.graymatrix.did", "com.disney.disneyplus", "com.apple.atve.androidtv.appletv", "com.wbd.stream", "com.hbo.hbonow", "com.hulu.livingroomplus", "com.plexapp.android"));

  /** What the button on a phone says right now. Empty when there is nothing to skip. */
  static String label(Hub h) { if (Cinema.showing()) return Cinema.skips(); String f = HomeActivity.showing ? null : Hub.front; return f != null && OWN.contains(f) && h.awake() ? "Skip intro" : ""; }

  /** An app that is only there for films. */ static boolean films(String pkg) { return OWN.contains(pkg); }
  /** Not on the main thread. Empty when nobody has written it down. */
  static List<Part> find(Show s, String part, long len) {
    int[] at = s.place(part); List<Part> l = new ArrayList<>(); if (at == null || len < 240_000) return l; if (s.id.startsWith("tt")) try { l = series(s.id, at[0], at[1]); } catch (Exception e) { android.util.Log.i("Skips", "no series: " + e); }
    if (l.isEmpty()) try { l = anime(s.name, part, at, len); } catch (Exception e) { android.util.Log.i("Skips", "no anime: " + e); } Net.drop(l, x -> x.to - x.from < 5000 || x.from > len - 5000); Collections.sort(l, (x, y) -> Long.compare(x.from, y.from)); return l;
  }
  private static List<Part> series(String id, int season, int episode) throws Exception {
    JSONObject o = Net.json("https://api.introdb.app/segments?imdb_id=" + id + "&season=" + season + "&episode=" + episode); List<Part> l = new ArrayList<>(); for (String[] k : new String[][]{{"recap", "recap"}, {"intro", "intro"}, {"outro", "credits"}}) { JSONObject x = o.optJSONObject(k[0]); if (x != null && x.optDouble("end_sec", 0) > 0) l.add(new Part(k[1], x.optDouble("start_sec", 0), x.optDouble("end_sec"))); } return l;
  }
  private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
  /** AniSkip counts like MyAnimeList: every season is a show of its own. */
  private static List<Part> anime(String name, String part, int[] at, long len) throws Exception {
    String bare = Titles.bare(name); JSONArray a = new JSONObject(Net.post("https://graphql.anilist.co", new JSONObject().put("query", "{Page(perPage:20){media(type:ANIME,isAdult:false,search:" + JSONObject.quote(bare) + ",sort:SEARCH_MATCH){idMal format episodes title{romaji english}}}}").toString())).getJSONObject("data").getJSONObject("Page").getJSONArray("media"); boolean counted = !part.startsWith("Season") && Titles.season(name) == 0; int mal = 0, ep = counted ? at[2] > 0 ? at[2] : at[1] : at[1];
    for (int i = 0; i < a.length() && mal == 0; i++) { JSONObject o = a.getJSONObject(i); if (!o.optString("format").startsWith("TV") && !o.optString("format").equals("ONA") || o.optInt("idMal") == 0) continue; int all = o.optInt("episodes"); JSONObject t = o.getJSONObject("title"); for (String k : new String[]{"english", "romaji"}) { String n = t.isNull(k) ? "" : t.optString(k); if (n.isEmpty() || !plain(Titles.bare(n)).equals(plain(bare))) continue; int s = Math.max(1, Titles.season(n)); if (counted ? s == 1 && (all == 0 || ep <= all) : s == Math.max(1, at[0]) && (all == 0 || ep <= all)) { mal = o.optInt("idMal"); break; } } }
    List<Part> l = new ArrayList<>(); if (mal == 0) return l; JSONArray r = Net.json("https://api.aniskip.com/v2/skip-times/" + mal + "/" + ep + "?types%5B%5D=op&types%5B%5D=ed&types%5B%5D=recap&types%5B%5D=mixed-op&types%5B%5D=mixed-ed&episodeLength=" + URLEncoder.encode("" + len / 1000, "UTF-8")).optJSONArray("results"); Set<String> had = new HashSet<>();
    for (int i = 0; r != null && i < r.length(); i++) { JSONObject o = r.getJSONObject(i), x = o.getJSONObject("interval"); String k = o.optString("skipType"); k = k.endsWith("op") ? "intro" : k.endsWith("ed") ? "credits" : "recap"; if (had.add(k)) l.add(new Part(k, x.getDouble("startTime"), x.getDouble("endTime"))); } return l;
  }
}
