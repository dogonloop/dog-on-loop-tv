package com.dogonloop.playerone;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;
/** Subtitles from outside the video: found in the OpenSubtitles collection, or a file from the phone. They are drawn by this player, so their timing can be moved while the video runs. */
final class Subs {
  static final class Line { long from, to; String text; }
  /** What it is called in the menu, and which people made it: the next episode is taken from the same ones. */
  String name = "", team = ""; boolean set; final List<Line> lines = new ArrayList<>(); /** How much later they come, in milliseconds. */ long shift; float fit;

  String at(long t) { StringBuilder b = null; for (int i = first(t); i < lines.size(); i++) { Line l = lines.get(i); if (l.from > t) break; if (l.to > t) { if (b == null) b = new StringBuilder(); else b.append('\n'); b.append(l.text); } } return b == null ? "" : b.toString(); }
  /** When something changes next. */
  long next(long t) { long n = Long.MAX_VALUE; for (int i = first(t); i < lines.size(); i++) { Line l = lines.get(i); if (l.from > t) return Math.min(n, l.from); if (l.to > t) n = Math.min(n, l.to); } return n; }
  /** Nothing is on the screen longer than half a minute, so that is far enough back. */
  private int first(long t) { int a = 0, b = lines.size(); while (a < b) { int m = (a + b) / 2; if (lines.get(m).from < t - 30_000) a = m + 1; else b = m; } return a; }

  private static final Pattern TIME = Pattern.compile("(?:(\\d+):)?(\\d{1,2}):(\\d{1,2})[,.](\\d{1,3})\\s*-->\\s*(?:(\\d+):)?(\\d{1,2}):(\\d{1,2})[,.](\\d{1,3})"), ADVERT = Pattern.compile("(?i)opensubtitles|www\\.|https?:|subtitles? (by|from|downloaded)|sync(ed|hronized)? (by|and correct)|advertise your|osdb\\.link|\\.(com|net|org)\\b"), EVENT = Pattern.compile("^Dialogue:[^,]*,(\\d+):(\\d+):(\\d+)\\.(\\d+),(\\d+):(\\d+):(\\d+)\\.(\\d+),(?:[^,]*,){6}(.*)$");
  private static long ms(Matcher m, int i) { String f = m.group(i + 3); return ((m.group(i) == null ? 0 : Long.parseLong(m.group(i))) * 3600 + Long.parseLong(m.group(i + 1)) * 60 + Long.parseLong(m.group(i + 2))) * 1000 + Long.parseLong((f + "00").substring(0, 3)); }
  /** Reads .srt, .vtt and .ass. */
  static Subs read(String s) {
    Subs o = new Subs(); String[] r = s.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n').split("\n"); for (int i = 0; i < r.length; i++) { Matcher e = EVENT.matcher(r[i]); if (e.matches()) { o.add(ms(e, 1), ms(e, 5), e.group(9).replace("\\N", "\n").replace("\\n", "\n")); continue; } Matcher m = TIME.matcher(r[i]); if (!m.find()) continue; StringBuilder b = new StringBuilder(); int k = i + 1; for (; k < r.length && !r[k].trim().isEmpty() && !TIME.matcher(r[k]).find(); k++) b.append(b.length() > 0 ? "\n" : "").append(r[k].trim()); o.add(ms(m, 1), ms(m, 5), b.toString()); i = k - 1; }
    Collections.sort(o.lines, (x, y) -> Long.compare(x.from, y.from)); return o;
  }
  private void add(long a, long b, String t) {
    t = t.replaceAll("\\{[^}]*\\}|<[^>]*>", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replaceAll("[ \\t]+", " ").replaceAll("\n+", "\n").trim(); if (t.isEmpty() || b <= a || b - a > 30_000 || ADVERT.matcher(t).find()) return; StringBuilder o = new StringBuilder(); for (String l : t.split("\n")) { l = l.trim(); if (l.length() > 58) { int m = l.length() / 2, x = l.lastIndexOf(' ', m), y = l.indexOf(' ', m), k = x < 0 ? y : y < 0 || m - x < y - m ? x : y; if (k > 0) l = l.substring(0, k) + "\n" + l.substring(k + 1); } o.append(o.length() > 0 ? "\n" : "").append(l); } Line q = new Line(); q.from = a; q.to = b; q.text = o.toString(); lines.add(q);
  }

  /** Lines these up with others that are known to be in time. */
  boolean follow(Subs o) { Long g = gap(o); if (g == null) return false; shift = g + o.shift; set = true; return true; }
  /** How much later the same lines come in the others: the most common distance between them. Null when they don't belong together. */
  private Long gap(Subs o) {
    int half = 1200, n[] = new int[half * 2 + 1], small = Math.min(lines.size(), o.lines.size()); if (small < 12) return null; for (Line a : o.lines) for (int i = seek(a.from - half * 100L); i < lines.size(); i++) { long d = a.from - lines.get(i).from; if (d < -half * 100L) break; int k = (int) Math.round(d / 100.0) + half; if (k >= 0 && k < n.length) n[k]++; }
    int best = 0, at = 0, second = 0; for (int i = 1; i < n.length - 1; i++) { int v = n[i - 1] + n[i] + n[i + 1]; if (v > best) { best = v; at = i; } } for (int i = 1; i < n.length - 1; i++) if (Math.abs(i - at) > 8) second = Math.max(second, n[i - 1] + n[i] + n[i + 1]); fit = best / (float) small; if (fit < .3f || best < second * 1.5f) return null;
    long all = 0, c = 0, mid = (at - half) * 100L; for (Line a : o.lines) for (int i = seek(a.from - mid - 160); i < lines.size(); i++) { long d = a.from - lines.get(i).from; if (d < mid - 150) break; if (d <= mid + 150) { all += d; c++; } } return c == 0 ? mid : all / c;
  }
  private int seek(long t) { int a = 0, b = lines.size(); while (a < b) { int m = (a + b) / 2; if (lines.get(m).from < t) a = m + 1; else b = m; } return a; }

  private static final String FROM = "https://opensubtitles-v3.strem.io/subtitles/";
  /** Everything worth offering for this film or episode, the best first. own is the site's own subtitle file, when there is one. Never call it on the main thread. */
  static List<Subs> find(Show show, String part, long len, List<String[]> own, JSONObject kept) throws Exception {
    List<Subs> out = new ArrayList<>(); if (!show.id.startsWith("tt")) return out; int[] q = show.film ? null : show.place(part); Set<String> asks = new LinkedHashSet<>(); if (show.film) asks.add("movie/" + show.id); else { if (q == null) return out; asks.add("series/" + show.id + ":" + q[0] + ":" + q[1]); if (q[2] > 0) asks.add("series/" + show.id + ":1:" + q[2]); }
    List<JSONObject> l = new ArrayList<>(); Set<String> had = new HashSet<>(); Exception bad = null; for (String a : asks) try { JSONArray x = Net.json(FROM + a + ".json").optJSONArray("subtitles"); int en = 0, hi = 0; for (int i = 0; x != null && i < x.length(); i++) { JSONObject o = x.getJSONObject(i); String g = o.optString("lang"); boolean e = g.equals("eng"); if (!e && !g.equals("hin") || !had.add(o.optString("id")) || q != null && !fits(o.optString("subtitleFileName"), q)) continue; if (e ? en++ < 7 : hi++ < 2) l.add(o); } } catch (Exception e) { bad = e; } if (l.isEmpty()) { if (bad != null) throw bad; return out; }
    Subs right = null; for (int i = 0; i < own.size() && right == null; i++) try { Subs x = read(get(own.get(i)[0])); if (x.lines.size() > 40) right = x; } catch (Exception e) { /* then without */ }
    ExecutorService pool = Executors.newFixedThreadPool(3); List<Future<Subs>> f = new ArrayList<>(); Subs known = right; for (JSONObject o : l) f.add(pool.submit(() -> { Subs s = read(get(o.getString("url"))); s.name = o.optString("lang").equals("hin") ? "Hindi" : "English"; s.team = team(o); if (known != null) s.follow(known); return s; })); pool.shutdown();
    Set<String> same = new HashSet<>(); for (Future<Subs> x : f) try { Subs s = x.get(20, TimeUnit.SECONDS); int n = s.lines.size(); if (n < 20 || !same.add(s.name + n / 3 + "/" + s.lines.get(n / 2).text)) continue; if (len > 0 && s.lines.get(n - 1).from + s.shift > len + 240_000) continue; out.add(s); } catch (Exception e) { /* the next one */ } pool.shutdownNow();
    Collections.sort(out, (a, b) -> a.set != b.set ? a.set ? -1 : 1 : a.set && Math.abs(a.fit - b.fit) > .08f ? Float.compare(b.fit, a.fit) : rank(a, kept) != rank(b, kept) ? rank(b, kept) - rank(a, kept) : a.name.compareTo(b.name)); Map<String, Integer> no = new HashMap<>(); for (Subs s : out) { int n = no.containsKey(s.name) ? no.get(s.name) + 1 : 1; no.put(s.name, n); s.name += " " + n; } return out;
  }
  /** Who made it, as far as the name tells: the group, and how the name begins up to the number of the episode. */
  private static String team(JSONObject o) { Matcher m = Pattern.compile("(?i)^(.*?(?:s\\d{1,2}[ ._-]*e|\\d{1,2}x|\\be(?:p|pisode)?[ ._-]*|[ ._-])?)\\d+").matcher(o.optString("subtitleFileName")); return o.optString("releaseGroup").toLowerCase(Locale.ROOT) + "|" + (m.find() ? m.group(1).toLowerCase(Locale.ROOT).replaceAll("\\d+", "#") : ""); }
  static boolean like(String a, String b) { String[] x = a.split("\\|", 2), y = b.split("\\|", 2); if (x.length < 2 || y.length < 2) return false; return x[0].isEmpty() && y[0].isEmpty() ? x[1].equals(y[1]) : x[0].equals(y[0]); }
  /** The timing this show needed with the same people's subtitles, or null. */
  static Long before(String team, JSONObject kept) { JSONObject o = kept.optJSONObject("shifts"); if (o != null) for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); if (like(k, team)) return o.optLong(k); } return null; }
  private static int rank(Subs s, JSONObject kept) { return like(s.team, kept.optString("team")) ? 2 : before(s.team, kept) != null ? 1 : 0; }
  /** Some files sit with the wrong episode. When the name has numbers and none of them is this episode, it is not this episode. */
  private static boolean fits(String file, int[] q) { Matcher m = Pattern.compile("(?i)s\\d{1,2}[ ._-]*e(\\d{1,4})|\\b\\d{1,2}x(\\d{1,4})\\b").matcher(file); if (m.find()) { int e = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)); return e == q[1] || e == q[2]; } m = Pattern.compile("\\d+").matcher(file.replaceAll("(?i)\\b(19|20)\\d\\d\\b|\\d{3,4}p|\\d+x\\d{3,4}|[xh][ .]?26[45]|\\d+ ?bit|\\baac\\d|\\bac3|mp4|r2", " ")); boolean any = false; while (m.find()) { if (m.group().length() > 4) continue; any = true; int e = Integer.parseInt(m.group()); if (e == q[1] || e == q[2]) return true; } return !any; }
  private static String get(String url) throws Exception { HttpURLConnection c = Net.open(url); try (java.io.InputStream in = c.getInputStream()) { return text(Net.all(in)); } finally { c.disconnect(); } }
  /** Old files are often not in UTF-8. */
  static String text(byte[] b) { if (b.length > 2 && (b[0] == (byte) 0xFF && b[1] == (byte) 0xFE || b[0] == (byte) 0xFE && b[1] == (byte) 0xFF)) return new String(b, java.nio.charset.StandardCharsets.UTF_16); try { return java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString(); } catch (java.nio.charset.CharacterCodingException e) { try { return new String(b, "windows-1252"); } catch (java.io.UnsupportedEncodingException x) { return new String(b); } } }
}
