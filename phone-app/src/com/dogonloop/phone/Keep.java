package com.dogonloop.phone;
import android.content.SharedPreferences;
import android.net.Uri;
import java.util.*;
import java.util.regex.*;
import org.json.*;
/** Where the person stopped: one entry per show, with the last episode, the page and the exact time. */
final class Keep {
  static final class Place { String show = "", part = "", url = "", site = "", pic = ""; long at, len, when; float done() { return len > 0 ? Math.min(1, at / (float) len) : 0; } }
  /** Incognito: nothing is written down. */ static volatile boolean secret;
  private final SharedPreferences p; Keep(SharedPreferences x) { p = x; }
  private static final Pattern PART = Pattern.compile("(?i)[\\s|:,(\\[–—-]*\\b(?:s(?:eason)?[\\s._-]*(\\d{1,2}))?[\\s,._:-]*(?:episode|epi|ep|e)[\\s._#-]*(\\d{1,4})\\b.*$"), LINK = Pattern.compile("(?i)(?:s(?:eason)?[-_]?(\\d{1,2})[-_/]?)?(?:episode|ep|e)[-_/=]?(\\d{1,4})(?:\\D|$)"), JUNK = Pattern.compile("(?i)\\b(watch|online|free|full|hd|streaming|english|hindi|sub(?:bed|title[sd]?)?|dub(?:bed)?|anime|movie|series)\\b");
  static String clean(String s) { return s.replaceAll("\\s+[|–—•-]\\s+[^|–—•-]{2,32}$", "").trim(); }
  /** Splits "Watch Jujutsu Kaisen Episode 5 English Sub | Site" into the show and the part. */
  static String[] split(String title, String url) {
    String t = title == null ? "" : clean(title), part = ""; Matcher m = PART.matcher(t); String show = t; if (m.find() && m.start() > 1) { part = (m.group(1) == null ? "" : "Season " + Integer.parseInt(m.group(1)) + ", ") + "Episode " + Integer.parseInt(m.group(2)); show = t.substring(0, m.start()); } else { m = LINK.matcher(String.valueOf(Uri.parse(url).getPath()) + "?" + Uri.parse(url).getEncodedQuery()); if (m.find()) part = (m.group(1) == null ? "" : "Season " + Integer.parseInt(m.group(1)) + ", ") + "Episode " + Integer.parseInt(m.group(2)); }
    String c = show.replaceAll("(?i)^watch\\s+", "").replaceAll("(?i)\\s+(online|free|in hd|full (movie|episodes?)|english (sub|dub)(bed)?|(sub|dub)bed)\\b.*$", "").replaceAll("[\\s|:,(–—-]+$", "").trim(); return new String[]{c.isEmpty() ? show.trim().isEmpty() ? String.valueOf(Uri.parse(url).getHost()) : show.trim() : c, part};
  }
  List<Place> all() { List<Place> l = new ArrayList<>(); try { JSONArray a = new JSONArray(p.getString("places", "[]")); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Place x = new Place(); x.show = o.optString("show"); x.part = o.optString("part"); x.url = o.optString("url"); x.site = o.optString("site"); x.pic = o.optString("pic"); x.at = o.optLong("at"); x.len = o.optLong("len"); x.when = o.optLong("when"); l.add(x); } } catch (JSONException e) { /* starts empty */ } return l; }
  private void write(List<Place> l) { JSONArray a = new JSONArray(); try { for (Place x : l) { if (a.length() >= 40) break; a.put(new JSONObject().put("show", x.show).put("part", x.part).put("url", x.url).put("site", x.site).put("pic", x.pic).put("at", x.at).put("len", x.len).put("when", x.when)); } } catch (JSONException e) { return; } p.edit().putString("places", a.toString()).apply(); }
  private static String key(String show) { return show.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
  /** Remembers this place. The same show moves on instead of getting a second entry. A film that is nearly over is done. */
  Place put(String url, String title, long at, long len, String pic) {
    if (url == null || !url.startsWith("http")) return null; String[] s = split(title, url); Place x = new Place(); x.show = s[0]; x.part = s[1]; x.url = url; x.site = String.valueOf(Uri.parse(url).getHost()).replaceFirst("^(www|m)\\.", ""); x.at = Math.max(0, at); x.len = len; x.when = System.currentTimeMillis(); x.pic = pic == null ? "" : pic;
    List<Place> l = all(); for (Iterator<Place> i = l.iterator(); i.hasNext(); ) { Place o = i.next(); if (!key(o.show).equals(key(x.show)) && !o.url.equals(url)) continue; if (x.pic.isEmpty()) x.pic = o.pic; if (o.url.equals(url)) { if (x.at == 0) x.at = o.at; if (x.len == 0) x.len = o.len; } i.remove(); } if (secret) return x; l.add(0, x); write(l); return x;
  }
  void drop(Place x) { List<Place> l = all(); for (Iterator<Place> i = l.iterator(); i.hasNext(); ) if (i.next().url.equals(x.url)) i.remove(); write(l); }
  /** Where this page was left, or 0. */
  long at(String url) { for (Place x : all()) if (x.url.equals(url)) return x.len > 0 && x.at > x.len * .95f ? 0 : x.at; return 0; }
  boolean has(String url) { for (Place x : all()) if (x.url.equals(url)) return true; return false; }
}
