package com.dogonloop.playerone;
import android.content.*;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/**
 * What is worth watching and which app on this TV has it.
 * Films and series: Cinemeta. Where to watch it in this country: WatchHub. Anime: AniList. All free and without a key.
 */
final class Titles {
  static final class Title {
    String id = "", type = "", name = "", year = "", rating = "", text = "", poster = "", back = "", logo = "", genres = "", trailer = "", length = "", soon = "", links = ""; volatile List<Where> where; volatile boolean asked, art; /** Free episodes, and how far the search for them is: 0 not yet, 1 looking, 2 done. */ volatile Free free; volatile int freed;
    JSONObject json() throws JSONException { return new JSONObject().put("id", id).put("type", type).put("name", name).put("year", year).put("rating", rating).put("text", text).put("poster", poster).put("back", back).put("logo", logo).put("genres", genres).put("trailer", trailer).put("length", length).put("soon", soon).put("links", links); }
    static Title from(JSONObject o) { Title t = new Title(); t.id = o.optString("id"); t.type = o.optString("type"); t.name = o.optString("name"); t.year = o.optString("year"); t.rating = o.optString("rating"); t.text = o.optString("text"); t.poster = o.optString("poster"); t.back = o.optString("back"); t.logo = o.optString("logo"); t.genres = o.optString("genres"); t.trailer = o.optString("trailer"); t.length = o.optString("length"); t.soon = o.optString("soon"); t.links = o.optString("links"); return t; }
    String facts() { StringBuilder b = new StringBuilder(); for (String s : new String[]{rating.isEmpty() ? "" : "\u2605 " + rating, year, length, genres, soon}) if (!s.isEmpty()) b.append(b.length() > 0 ? "    " : "").append(s); return b.toString(); }
  }
  static final class Where { String app, how, pkg, uri; boolean here; /** It costs more than the app itself: an add-on, or a rental. */ boolean extra; }
  static final class Shelf { boolean done; int page, skip; final String name, src; volatile List<Title> list = new ArrayList<>(); Shelf(String n, String s) { name = n; src = s; } }
  private static final String META = "https://v3-cinemeta.strem.io/catalog/", ANI = "https://graphql.anilist.co";
  private static final String FIELDS = "id title{english romaji} description(asHtml:false) bannerImage coverImage{extraLarge} averageScore genres episodes seasonYear nextAiringEpisode{episode timeUntilAiring} trailer{id site} externalLinks{site url type isDisabled}";

  final Shelf mine = new Shelf("My list", "mine"); final List<Shelf> shelves = Arrays.asList(new Shelf("Trending films", "movie/top"), new Shelf("Trending series", "series/top"), new Shelf("Anime right now", "anime"), new Shelf("Mind-bending", "movie/top/genre=Mystery"), new Shelf("Science fiction", "movie/top/genre=Sci-Fi"), new Shelf("Animated films", "movie/top/genre=Animation"), new Shelf("Real stories and ideas", "movie/top/genre=Documentary"));
  private final Context c; private final Hub hub; private final ExecutorService work = Executors.newFixedThreadPool(2, r -> { Thread t = new Thread(r, "Titles"); t.setPriority(3); return t; }); private long at; private final Map<String, Title> known = new ConcurrentHashMap<>();
  static volatile Titles me; Title known(String type, String id) { return known.get(type + id); }
  Titles(Context c, Hub h) { me = this; this.c = c; hub = h; mine.list = read(new File(c.getFilesDir(), "mine.json")); work.execute(() -> { for (Shelf s : shelves) if (s.list.isEmpty()) s.list = read(cache(s)); hub.ui.post(hub.changed); }); }
  private File cache(Shelf s) { return new File(c.getCacheDir(), "shelf_" + Integer.toHexString(s.src.hashCode()) + ".json"); }
  private List<Title> read(File f) { List<Title> l = new ArrayList<>(); if (f.exists()) try (InputStream in = new FileInputStream(f)) { JSONArray a = new JSONArray(new String(Net.all(in), "UTF-8")); for (int i = 0; i < a.length(); i++) l.add(same(Title.from(a.getJSONObject(i)))); } catch (Exception e) { /* it will be written again */ } return l; }
  private void write(File f, List<Title> l) { try { JSONArray a = new JSONArray(); for (Title t : l) a.put(t.json()); File x = new File(f.getPath() + ".new"); try (OutputStream o = new FileOutputStream(x)) { o.write(a.toString().getBytes("UTF-8")); } x.renameTo(f); } catch (Exception e) { /* only a copy */ } }
  /** One object per title, so what was learned about it in one place is known everywhere. */
  private Title same(Title t) { synchronized (known) { Title o = known.get(t.type + t.id); if (o == null) known.put(t.type + t.id, o = t); return o; } }
  /** Fresh lists every six hours. */
  /** The internet is back. */ void again() { boolean any = false; for (Shelf s : shelves) any |= s.list.isEmpty(); if (any) { at = 0; refresh(); } }
  void refresh() {
    long t = android.os.SystemClock.elapsedRealtime(); if (at > 0 && t - at < 6 * 3_600_000L) return; at = t;
    for (Shelf s : shelves) work.execute(() -> { try { List<Title> l = s.src.equals("anime") ? anime("sort:TRENDING_DESC") : films(META + s.src + ".json", true); if (!l.isEmpty()) { s.list = l; write(cache(s), l); hub.ui.post(hub.changed); } } catch (Exception e) { android.util.Log.w("Titles", s.name + ": " + e); at = Math.min(at, android.os.SystemClock.elapsedRealtime() - 6 * 3_600_000L + 120_000); } });
  }
  /** Part of a shelf. Fetches the next page only when somebody really gets there. Never call it on the main thread. */
  List<Title> part(Shelf s, int from, int n) {
    List<Title> l = s.list; if (from + n > l.size() && !s.done && s != mine) synchronized (s) { l = s.list; if (from + n > l.size() && !s.done) try { List<Title> x; if (s.src.equals("anime")) x = anime("sort:TRENDING_DESC", ++s.page + 1); else { s.skip += 100; x = films(META + s.src + (s.src.contains("=") ? "&" : "/") + "skip=" + s.skip + ".json", true); } Set<String> had = new HashSet<>(); for (Title t : l) had.add(t.id); List<Title> all = new ArrayList<>(l); for (Title t : x) if (had.add(t.id)) all.add(t); if (all.size() == l.size() || all.size() > 600) s.done = true; s.list = l = all; } catch (Exception e) { android.util.Log.w("Titles", s.name + " has no more: " + e); s.done = true; } }
    return from >= l.size() ? new ArrayList<>() : new ArrayList<>(l.subList(from, Math.min(l.size(), from + n)));
  }
  boolean kept(Title t) { for (Title x : mine.list) if (x.id.equals(t.id) && x.type.equals(t.type)) return true; return false; }
  void keep(Title t) { List<Title> l = new ArrayList<>(mine.list); boolean had = Net.drop(l, x -> x.id.equals(t.id) && x.type.equals(t.type)); if (!had) l.add(0, t); mine.list = l; work.execute(() -> write(new File(c.getFilesDir(), "mine.json"), l)); }

  /** The one title that a video from the web most likely is. Never call it on the main thread. */
  Title best(String q, boolean series) throws Exception { String e = URLEncoder.encode(q, "UTF-8").replace("+", "%20"); for (String k : series ? new String[]{"series", "movie"} : new String[]{"movie", "series"}) { List<Title> l = films(META + k + "/top/search=" + e + ".json", false); for (Title t : l) if (t.name.equalsIgnoreCase(q)) return t; for (Title t : l) if (close(t.name, q)) return t; } List<Title> a = anime("sort:SEARCH_MATCH,search:" + JSONObject.quote(q)); return a.isEmpty() || !close(a.get(0).name, q) ? null : a.get(0); }

  interface Found { void on(List<Title> l); }
  void search(String q, Found f) {
    work.execute(() -> {
      String e; try { e = URLEncoder.encode(q, "UTF-8").replace("+", "%20"); } catch (Exception x) { return; } ExecutorService p = Executors.newFixedThreadPool(3); List<Future<List<Title>>> r = new ArrayList<>(); for (String k : new String[]{"movie", "series"}) r.add(p.submit(() -> films(META + k + "/top/search=" + e + ".json", false))); r.add(p.submit(() -> anime("sort:SEARCH_MATCH,search:" + JSONObject.quote(q)))); p.shutdown();
      List<List<Title>> got = new ArrayList<>(); for (Future<List<Title>> x : r) try { got.add(x.get(12, TimeUnit.SECONDS)); } catch (Exception x2) { got.add(new ArrayList<>()); }
      // best matches first: exact names, then names that start with it, then the rest, taking turns between films, series and anime
      List<Title> out = new ArrayList<>(); Set<String> names = new HashSet<>(); String w = q.toLowerCase(Locale.ROOT); for (int pass = 0; pass < 3; pass++) for (int i = 0; i < 12; i++) for (int k = 0; k < got.size(); k++) { List<Title> l = got.get(k); if (i >= l.size()) continue; Title t = l.get(i); String n = t.name.toLowerCase(Locale.ROOT); if ((pass == 0 ? n.equals(w) : pass == 1 ? n.startsWith(w) : i < 5) && names.add(n + (t.type.equals("movie") ? "m" : "s"))) out.add(t); }
      hub.ui.post(() -> f.on(out));
    });
  }

  // ---- films and series
  private List<Title> films(String url, boolean good) throws Exception {
    HttpURLConnection h = Net.open(url); List<Title> l = new ArrayList<>(), rest = new ArrayList<>();
    try (JsonReader r = new JsonReader(new InputStreamReader(new BufferedInputStream(h.getInputStream(), 65536), "UTF-8"))) {
      r.beginObject(); while (r.hasNext()) { if (!r.nextName().equals("metas")) { r.skipValue(); continue; } r.beginArray(); while (r.hasNext()) { Title t = title(r); if (t.poster.isEmpty() || t.name.isEmpty()) continue; if (t.logo.isEmpty() && t.id.startsWith("tt")) t.logo = "https://images.metahub.space/logo/medium/" + t.id + "/img"; if (t.back.isEmpty() && t.id.startsWith("tt")) t.back = "https://images.metahub.space/background/medium/" + t.id + "/img"; (good && t.rating.isEmpty() ? rest : l).add(same(t)); } r.endArray(); } r.endObject();
    } finally { h.disconnect(); }
    if (l.size() < 12) l.addAll(rest); return l;
  }
  private static String str(JsonReader r) throws IOException { if (r.peek() == JsonToken.STRING || r.peek() == JsonToken.NUMBER) return r.nextString(); r.skipValue(); return ""; }
  private static Title title(JsonReader r) throws IOException {
    Title t = new Title(); r.beginObject();
    while (r.hasNext()) switch (r.nextName()) {
      case "id": t.id = str(r); break; case "type": t.type = str(r); break; case "name": t.name = str(r); break; case "description": t.text = str(r); break; case "poster": t.poster = str(r); break; case "background": t.back = str(r); break; case "logo": t.logo = str(r); break; case "imdbRating": t.rating = str(r); break; case "releaseInfo": t.year = str(r).replaceAll("[\u2013-]$", " on"); if (t.year.endsWith(" on")) t.year = "Since " + t.year.replace(" on", ""); break; case "runtime": t.length = str(r); break;
      case "genres": { StringBuilder b = new StringBuilder(); int n = 0; if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); break; } r.beginArray(); while (r.hasNext()) { String s = str(r); if (n++ < 3) b.append(b.length() > 0 ? ", " : "").append(s); } r.endArray(); t.genres = b.toString(); break; }
      case "trailers": if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); break; } r.beginArray(); while (r.hasNext()) { r.beginObject(); while (r.hasNext()) { if (r.nextName().equals("source")) { String s = str(r); if (t.trailer.isEmpty()) t.trailer = s; } else r.skipValue(); } r.endObject(); } r.endArray(); break;
      default: r.skipValue();
    }
    r.endObject(); return t;
  }

  // ---- anime
  private List<Title> anime(String how) throws Exception { return anime(how, 1); }
  private List<Title> anime(String how, int page) throws Exception {
    JSONArray a = new JSONObject(Net.post(ANI, new JSONObject().put("query", "{Page(page:" + page + ",perPage:30){media(type:ANIME,isAdult:false," + how + "){" + FIELDS + "}}}").toString())).getJSONObject("data").getJSONObject("Page").getJSONArray("media"); List<Title> l = new ArrayList<>();
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.getJSONObject(i); Title t = new Title(); t.id = "a" + o.getInt("id"); t.type = "anime"; JSONObject n = o.getJSONObject("title"); t.name = n.isNull("english") ? n.optString("romaji") : n.optString("english"); t.text = o.isNull("description") ? "" : o.optString("description").replaceAll("(?s)<[^>]+>", "").replaceAll("(?s)\\(Source:.*", "").replaceAll("\\s+", " ").trim(); t.poster = o.getJSONObject("coverImage").optString("extraLarge"); t.back = o.isNull("bannerImage") ? "" : o.optString("bannerImage");
      int s = o.optInt("averageScore"); t.rating = s > 0 ? s / 10 + "." + s % 10 : ""; t.year = o.optInt("seasonYear") > 0 ? "" + o.optInt("seasonYear") : ""; int e = o.optInt("episodes"); t.length = e > 1 ? e + " episodes" : ""; JSONArray g = o.optJSONArray("genres"); StringBuilder b = new StringBuilder(); for (int k = 0; g != null && k < Math.min(3, g.length()); k++) b.append(k > 0 ? ", " : "").append(g.getString(k)); t.genres = b.toString();
      JSONObject x = o.optJSONObject("nextAiringEpisode"); if (x != null) { long sec = x.optLong("timeUntilAiring"); t.soon = "Episode " + x.optInt("episode") + (sec < 3600 ? " within the hour" : sec < 86400 ? " in " + sec / 3600 + " h" : sec < 2 * 86400 ? " tomorrow" : " in " + sec / 86400 + " days"); } JSONObject y = o.optJSONObject("trailer"); if (y != null && "youtube".equals(y.optString("site"))) t.trailer = y.optString("id");
      JSONArray z = o.optJSONArray("externalLinks"); StringBuilder q = new StringBuilder(); for (int k = 0; z != null && k < z.length(); k++) if (z.getJSONObject(k).optString("type").equals("STREAMING") && !z.getJSONObject(k).optBoolean("isDisabled")) q.append(z.getJSONObject(k).optString("site")).append('\t').append(z.getJSONObject(k).optString("url")).append('\n'); t.links = q.toString(); l.add(same(t));
    }
    return l;
  }

  // ---- where to watch
  private static final String[][] APPS = {{"netflix", "com.netflix.ninja"}, {"prime", "com.amazon.amazonvideo.livingroom"}, {"amazon", "com.amazon.amazonvideo.livingroom"}, {"hotstar", "in.startv.hotstar"}, {"crunchyroll", "com.crunchyroll.crunchyroid"}, {"sony", "com.sonyliv"}, {"zee5", "com.graymatrix.did"}, {"youtube", "com.google.android.youtube.tv"}, {"apple", "com.apple.atve.androidtv.appletv"}, {"google play", "com.google.android.videos"}, {"mubi", "com.mubi"}, {"plex", "com.plexapp.android"}, {"viki", "com.viki.android"}};
  private static String pkg(String app) { String l = app.toLowerCase(Locale.ROOT); for (String[] a : APPS) if (l.contains(a[0])) return a[1]; return ""; }
  private boolean here(String pkg) { if (pkg.isEmpty()) return false; try { return c.getPackageManager().getApplicationInfo(pkg, 0).enabled; } catch (Exception e) { return false; } }
  /** Fills in where to watch it, and better artwork for anime. Calls back through Hub. */
  void ask(Title t) {
    if (t.asked) return; t.asked = true; work.execute(() -> look(t));
  }
  private void look(Title t) {
      Map<String, Where> w = new LinkedHashMap<>(), far = new LinkedHashMap<>(); String id = t.id; try { fill(t); } catch (Exception e) { /* then only its name */ } try {
        if (t.type.equals("anime")) { String n = t.name.replaceAll("(?i)\\s*[:\\-]?\\s*(the )?(final )?(\\d+(st|nd|rd|th) )?(season|part|cour)\\b.*$", "").trim(); for (Title x : films(META + "series/top/search=" + URLEncoder.encode(n, "UTF-8").replace("+", "%20") + ".json", false)) if (close(x.name, n)) { id = x.id; if (!x.back.isEmpty()) t.back = x.back; t.logo = x.logo; t.art = true; break; } hub.ui.post(hub.changed); }
        for (String l : t.links.split("\n")) if (l.contains("\t") && !l.startsWith("YouTube")) { String[] x = l.split("\t"); add(far, x[0], "Maybe not in your country", x[1]); } // AniList knows the whole world, WatchHub knows this country
        if (id.startsWith("tt")) { JSONArray a = Net.json("https://watchhub.strem.io/stream/" + (t.type.equals("movie") ? "movie/" + id : "series/" + id + ":1:1") + ".json").optJSONArray("streams"); for (int i = 0; a != null && i < a.length(); i++) { JSONObject o = a.getJSONObject(i); String u = o.optString("androidTvUrl", ""); if (u.isEmpty()) u = o.optString("externalUrl", ""); if (!u.isEmpty()) add(w, o.optString("name"), o.optString("title"), u); } }
      } catch (Exception e) { if (w.isEmpty()) t.asked = false; } if (w.isEmpty()) w = far;
      List<Where> l = new ArrayList<>(w.values()); order(l); t.where = l; hub.ui.post(hub.changed);
  }
  /** The name without its season: "Attack on Titan Season 3" is "Attack on Titan". */
  static String bare(String n) { String b = n.replaceAll("(?i)\\s*[:\\-]?\\s*(the )?(final )?(\\d+(st|nd|rd|th) )?(season|part|cour)\\b.*$", "").replaceAll("\\s*\\(\\d{4}\\)$", "").trim(); return b.isEmpty() ? n : b; }
  static int season(String n) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\\bseason (\\d+)|\\b(\\d+)(?:st|nd|rd|th) season").matcher(n); return m.find() ? Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)) : 0; }
  /** Looks for free episodes. Only when somebody opens the page of a show, because the lists are heavy. */
  void free(Title t) {
    if (t.freed != 0) return; boolean anime = t.type.equals("anime"); if (!anime && !(t.type.equals("series") && (t.genres.isEmpty() || t.genres.contains("Animation")))) { t.freed = 2; return; } t.freed = t.genres.isEmpty() && !anime ? 3 : 1;
    new Thread(() -> { try { if (!anime) { fill(t); if (!t.genres.contains("Animation")) { t.freed = 2; return; } if (t.freed == 3) { t.freed = 1; hub.ui.post(hub.changed); } } Free f = anime ? Free.best(c, t.links) : null; String b = bare(t.name); int s = season(t.name); if (f == null && (!anime || s > 0)) { List<Title> l = anime("sort:SEARCH_MATCH,search:" + JSONObject.quote(b)); Net.drop(l, x -> !plain(bare(x.name)).equals(plain(b)) || season(x.name) > 1); String y = t.year.replaceAll("\\D", ""); if (!anime && y.length() >= 4) Collections.sort(l, (p, q) -> Boolean.compare(q.year.equals(y.substring(0, 4)), p.year.equals(y.substring(0, 4)))); /* the same name can be an older series */ for (int i = 0; i < l.size() && i < 3 && f == null; i++) { f = Free.best(c, l.get(i).links); if (f != null && s > 0) f = f.season(s); } } t.free = f; t.freed = 2; } catch (Exception e) { android.util.Log.i("Titles", "no free episodes: " + e); t.freed = 0; } hub.ui.post(hub.changed); }, "Free").start();
  }
  /** Search results come with only a name. This gets the story, the rating and the rest. Never call it on the main thread. */
  private void fill(Title t) throws Exception {
    if (!t.id.startsWith("tt") || !t.text.isEmpty() && !t.genres.isEmpty()) return; synchronized (t) { if (!t.text.isEmpty() && !t.genres.isEmpty()) return; JSONObject o = Net.json("https://v3-cinemeta.strem.io/meta/" + (t.type.equals("movie") ? "movie/" : "series/") + t.id + ".json").getJSONObject("meta"); if (t.text.isEmpty()) t.text = o.optString("description"); if (t.rating.isEmpty()) t.rating = o.optString("imdbRating"); if (t.length.isEmpty()) t.length = o.optString("runtime"); JSONArray g = o.optJSONArray("genres"); StringBuilder b = new StringBuilder(); for (int i = 0; g != null && i < Math.min(3, g.length()); i++) b.append(i > 0 ? ", " : "").append(g.getString(i)); if (t.genres.isEmpty()) t.genres = b.toString(); JSONArray v = o.optJSONArray("trailers"); if (t.trailer.isEmpty() && v != null && v.length() > 0) t.trailer = v.getJSONObject(0).optString("source"); } hub.ui.post(hub.changed);
  }
  private String tried = ""; private long triedAt;
  /** Back home. An app that was left at once probably needs an account, one that kept the person is a good one. */
  void back() { if (tried.isEmpty()) return; long s = (android.os.SystemClock.elapsedRealtime() - triedAt) / 1000; hub.prefs.edit().putLong("chose_" + tried, s < 75 ? -1 : s > 180 ? System.currentTimeMillis() : hub.prefs.getLong("chose_" + tried, 0)).apply(); tried = ""; for (Title t : known.values()) { List<Where> l = t.where; if (l != null && l.size() > 1) { l = new ArrayList<>(l); order(l); t.where = l; } } }
  private void order(List<Where> l) { Collections.sort(l, (x, y) -> x.here != y.here ? x.here ? -1 : 1 : x.extra != y.extra ? x.extra ? 1 : -1 : Long.compare(hub.prefs.getLong("chose_" + y.pkg, 0), hub.prefs.getLong("chose_" + x.pkg, 0))); }
  private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
  String last(Free f) { return hub.prefs.getString("ep_" + f.list, ""); }
  /** One episode in the YouTube app. The playlist comes along, so the next one follows. */
  boolean play(Free f, Free.Ep e, String show) { return youtube(c, f.list, e.id, show); }
  static boolean youtube(Context c, String list, String id, String show) { Hub.get(c).prefs.edit().putString("ep_" + list, id).putString("free_now", list + "\t" + show).apply(); now = null; Music.makeRoom(c); return Apps.start(c, new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=" + id + "&list=" + list)).setPackage("com.google.android.youtube.tv")); }
  private static Free now;
  /** Show and part of a free episode, by the title YouTube gives. */ static String[] which(Context c, String title) { String[] n = Hub.get(c).prefs.getString("free_now", "").split("\t"); if (n.length < 2) return null; if (now == null || !now.list.equals(n[0])) now = Free.saved(c, n[0]); if (now != null) for (Free.Ep e : now.eps) if (e.title.equals(title)) return new String[]{n[1], e.part}; return null; }
  /** YouTube says what it plays. When that is an episode from the last list, its place is remembered. Main thread. */
  static void heard(Context c, String title, long at, long len) { if (Hub.get(c).on(Hub.PRIVATE)) return;
    String[] n = Hub.get(c).prefs.getString("free_now", "").split("\t"); if (n.length < 2 || title == null) return; if (now == null || !now.list.equals(n[0])) now = Free.saved(c, n[0]); if (now == null) return;
    for (int i = 0; i < now.eps.size(); i++) { Free.Ep e = now.eps.get(i); if (!e.title.equals(title)) continue; long all = e.ms(); if (len > 0 && Math.abs(len - all) > 5000 || at > all + 5000) return; /* an advert */ boolean over = at > all * .93f; if (over && i == now.eps.size() - 1) { Seen.get(c).free(n[1], null, 0, 0, "", ""); return; } if (over) { e = now.eps.get(i + 1); at = 0; } Hub.get(c).prefs.edit().putString("ep_" + n[0], e.id).apply(); Seen.get(c).free(n[1], e.part, at, e.ms(), n[0], e.id); return; }
  }
  interface One { void on(Title t); }
  private final Set<String> offered = Collections.synchronizedSet(new HashSet<>());
  /** Something good by chance that an app on this TV really has. kind: 0 film, 1 series, 2 anime. */
  void pick(int kind, One f) {
    new Thread(() -> {
      Set<Title> all = new LinkedHashSet<>(); for (Shelf s : shelves) if ((s.src.equals("anime") ? 2 : s.src.startsWith("series") ? 1 : 0) == kind) all.addAll(s.list); List<Title> l = new ArrayList<>(all); Net.drop(l, t -> offered.contains(t.id) || good(t) < 7 || kept(t)); if (l.size() < 4) { offered.clear(); l = new ArrayList<>(all); } Collections.shuffle(l); if (l.size() > 10) l = new ArrayList<>(l.subList(0, 10));
      ExecutorService p = Executors.newFixedThreadPool(4); CompletionService<Title> q = new ExecutorCompletionService<>(p); for (Title t : l) q.submit(() -> { if (t.where == null) { t.asked = true; look(t); } return t; }); p.shutdown(); Title best = null; long end = android.os.SystemClock.elapsedRealtime() + 9000;
      for (int i = 0; i < l.size() && best == null; i++) try { Future<Title> x = q.poll(Math.max(1, end - android.os.SystemClock.elapsedRealtime()), TimeUnit.MILLISECONDS); if (x == null) break; Title t = x.get(); if (t.where != null) for (Where w : t.where) if (w.here && !w.extra) best = t; } catch (Exception e) { break; } p.shutdownNow(); Title t = best != null ? best : l.isEmpty() ? null : l.get(0); if (t != null) offered.add(t.id); hub.ui.post(() -> f.on(t));
    }, "Pick").start();
  }
  private static float good(Title t) { try { return Float.parseFloat(t.rating); } catch (NumberFormatException e) { return 0; } }
  private static boolean close(String a, String b) { String x = a.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""), y = b.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""); return x.equals(y) || y.length() > 5 && x.startsWith(y) || x.length() > 5 && y.startsWith(x) && (x.length() * 10 >= y.length() * 7 || y.substring(x.length()).matches("(the)?(final|season|part|cour|episode|ep\\d|s\\d|\\d|tv|sub|dub|uncut|complete).*")); /* "Charge - Blender Open Movie" is not "Charge" */ }
  private void add(Map<String, Where> w, String app, String how, String uri) {
    Where x = new Where(); x.pkg = pkg(app); x.here = here(x.pkg); String n = app.replaceAll("(?i) (amazon )?channel$", ""); boolean on = !n.equals(app), sub = how.contains("Subscription"); x.app = x.pkg.contains("amazonvideo") ? "Prime Video" : n; x.extra = on || !sub && how.matches("(?i).*\\b(rent|buy)\\b.*"); x.how = on ? "Needs the " + n + " add-on" : sub ? "" : how.equalsIgnoreCase("ads") ? "With ads" : how.replace(", ", " or ").trim(); x.uri = uri; String k = x.pkg.isEmpty() ? app : x.pkg; Where o = w.get(k); if (o == null || o.extra && !x.extra || o.extra == x.extra && !o.uri.startsWith("intent:") && uri.startsWith("intent:")) w.put(k, x);
  }
  /** The page of a show inside one app, its artwork and its real name. Not on the main thread. */
  String[] place(String name, String pkg) { try { Title t = best(name, true); if (t == null) return null; if (t.where == null) { t.asked = true; look(t); } String u = ""; if (t.where != null) for (Where w : t.where) if (w.here && w.pkg.equals(pkg)) u = w.uri; return new String[]{t.back, u, t.name}; } catch (Exception e) { return null; } }
  /** Opens a page that place() has found, or only the app. */ static boolean open(Context c, String pkg, String uri) { if (me == null || uri.isEmpty()) { Music.makeRoom(c); return Apps.open(c, pkg); } Where w = new Where(); w.here = true; w.pkg = pkg; w.uri = uri; return me.open(w); }
  /** Opens the exact film or episode in its own app. */
  boolean open(Where w) {
    if (!w.here) return !w.pkg.isEmpty() && Apps.link(c, "market://details?id=" + w.pkg); tried = w.pkg; triedAt = android.os.SystemClock.elapsedRealtime(); Music.makeRoom(c);
    try { Intent i = w.uri.startsWith("intent:") ? Intent.parseUri(w.uri, Intent.URI_INTENT_SCHEME) : new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(w.uri)); i.setSelector(null); if (i.getComponent() == null || !w.pkg.equals(i.getComponent().getPackageName())) { i.setComponent(null); i.setPackage(w.pkg); } if (Apps.start(c, i)) return true; } catch (Exception e) { /* open the app itself */ } return Apps.open(c, w.pkg);
  }
}
