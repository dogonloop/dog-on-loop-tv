package com.dogonloop.playerone;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;
/** Full episodes that an anime's own publisher shows free on YouTube. Only what really plays in this country, and nothing that needs a membership. */
final class Free {
  static final class Ep { String id = "", num = "", part = "", len = "", title = ""; int season; long ms() { long s = 0; for (String x : len.split(":")) s = s * 60 + Long.parseLong(x); return s * 1000; } }
  final String list; String by = ""; List<Ep> eps = new ArrayList<>(); private Free(String l) { list = l; }

  private static final Pattern NUM = Pattern.compile("(?i)(?:\\bepisode|\\bep\\.?|#)\\s*(\\d{1,4}(?:\\.\\d)?)([AB])?(?!\\d)"), PLACE = Pattern.compile("\\(S(\\d+)E(\\d+)\\)"), SEASON = Pattern.compile("\\bS(?:eason )?(\\d+)\\b"), LIST = Pattern.compile("[?&]list=([\\w-]+)"), TIME = Pattern.compile("\"((?:\\d+:)?\\d+:\\d\\d)\"");
  private static final Pattern NOT = Pattern.compile("(?i)\\b(PV|trailer|preview|teaser|clip|promo|recap)\\b");

  /** The fullest of the playlists in these links, or null. Never call it on the main thread. */
  static Free best(Context c, String links) throws Exception {
    Free b = null; Set<String> had = new HashSet<>(); for (String l : links.split("\n")) { String[] x = l.split("\t"); if (x.length < 2 || !x[0].equalsIgnoreCase("YouTube")) continue; Matcher m = LIST.matcher(x[1]); if (!m.find() || !had.add(m.group(1)) || had.size() > 3) continue; Free f = get(c, m.group(1)); if (!f.eps.isEmpty() && (b == null || f.eps.size() > b.eps.size())) b = f; } return b;
  }
  /** Only one season of it, or null when it doesn't say which episodes those are. */
  Free season(int n) { Free f = new Free(list); f.by = by; for (Ep e : eps) if (e.season == n) f.eps.add(e); return f.eps.isEmpty() ? null : f; }

  /** The list as it was last seen, however old, or null. */
  static Free saved(Context c, String list) { try { return read(new File(c.getCacheDir(), "free_" + list + ".json"), list); } catch (Exception e) { return null; } }
  private static Free get(Context c, String list) throws Exception {
    File k = new File(c.getCacheDir(), "free_" + list + ".json"); if (System.currentTimeMillis() - k.lastModified() < 6 * 3_600_000L) try { return read(k, list); } catch (Exception e) { /* it is asked again */ }
    Free f = new Free(list); String g = page("https://www.youtube.com/playlist?list=" + list + "&hl=en"); String[] all = cut(g, "\"lockupViewModel\":{"); String last = ""; for (String s : all) { String id = str(s, "\"contentId\":\""); if (!id.isEmpty()) last = id; f.add(id, str(s, "\"lockupMetadataViewModel\":{\"title\":{\"content\":\""), s); }
    if (all.length >= 100) { g = page("https://www.youtube.com/watch?v=" + last + "&list=" + list + "&hl=en"); String[] more = cut(g, "\"playlistPanelVideoRenderer\":{"); if (more.length > all.length) { Set<String> no = new HashSet<>(); for (String s : all) if (paid(s)) no.add(str(s, "\"contentId\":\"")); f.eps.clear(); for (String s : more) { String id = str(s, "\"videoId\":\""); if (!no.contains(id)) f.add(id, str(s, "\"simpleText\":\""), s); } } }
    if (!f.eps.isEmpty()) try { f.by = new JSONObject(page("https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode("https://www.youtube.com/playlist?list=" + list, "UTF-8"))).optString("author_name"); } catch (Exception e) { /* then without the name */ }
    f.write(k); return f;
  }
  private static boolean paid(String s) { return s.contains("BADGE_MEMBERS_ONLY") || s.contains("BADGE_STYLE_TYPE_MEMBERS_ONLY"); }
  private void add(String id, String title, String s) {
    Matcher t = TIME.matcher(s); String len = t.find() ? t.group(1) : ""; if (id.length() != 11 || title.isEmpty() || len.isEmpty() || paid(s) || NOT.matcher(title).find()) return; String[] h = len.split(":"); int min = h.length > 2 ? Integer.parseInt(h[0]) * 60 + Integer.parseInt(h[1]) : Integer.parseInt(h[0]); Matcher n = NUM.matcher(title), p = PLACE.matcher(title), q = SEASON.matcher(title); Ep e = new Ep(); e.id = id; e.len = len; e.title = title;
    if (n.find()) { if (min < 2) return; e.num = n.group(1).replaceFirst("^0+(?=\\d)", "") + (n.group(2) == null ? "" : n.group(2)); String in = e.num; if (p.find()) { e.season = Integer.parseInt(p.group(1)); in = "" + Integer.parseInt(p.group(2)); } else if (q.find()) e.season = Integer.parseInt(q.group(1)); e.part = (e.season > 0 ? "Season " + e.season + ", " : "") + "Episode " + in; }
    else { if (min < 10) return; e.num = min > 45 ? "Film" : "Extra"; e.part = title.replaceAll("\\s*[\\[\u3010(|].*$", "").trim(); if (e.part.isEmpty()) e.part = title; } eps.add(e);
  }

  private static String page(String url) throws Exception { HttpURLConnection c = Net.open(url); c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36"); c.setRequestProperty("Accept-Language", "en"); try (InputStream in = c.getInputStream()) { return new String(Net.all(in), "UTF-8"); } finally { c.disconnect(); } }
  private static String[] cut(String g, String by) { List<String> l = new ArrayList<>(); int i = g.indexOf(by); while (i >= 0) { int e = g.indexOf(by, i + by.length()); l.add(g.substring(i + by.length(), e < 0 ? Math.min(g.length(), i + 20_000) : e)); i = e; } return l.toArray(new String[0]); }
  private static String str(String s, String key) { int i = s.indexOf(key); if (i < 0) return ""; i += key.length(); int e = i; while (e < s.length() && s.charAt(e) != '"') e += s.charAt(e) == '\\' ? 2 : 1; if (e >= s.length()) return ""; try { return new JSONArray("[\"" + s.substring(i, e) + "\"]").getString(0); } catch (JSONException x) { return ""; } }

  private static Free read(File k, String list) throws Exception { try (InputStream in = new FileInputStream(k)) { JSONObject o = new JSONObject(new String(Net.all(in), "UTF-8")); Free f = new Free(list); f.by = o.optString("by"); JSONArray a = o.getJSONArray("eps"); for (int i = 0; i < a.length(); i++) { JSONArray x = a.getJSONArray(i); Ep e = new Ep(); e.id = x.getString(0); e.num = x.getString(1); e.part = x.getString(2); e.len = x.getString(3); e.season = x.getInt(4); e.title = x.getString(5); f.eps.add(e); } return f; } }
  private void write(File k) { try { JSONArray a = new JSONArray(); for (Ep e : eps) a.put(new JSONArray().put(e.id).put(e.num).put(e.part).put(e.len).put(e.season).put(e.title)); File n = new File(k.getPath() + ".new"); try (OutputStream o = new FileOutputStream(n)) { o.write(new JSONObject().put("by", by).put("eps", a).toString().getBytes("UTF-8")); } n.renameTo(k); } catch (Exception e) { /* only a copy */ } }
}
