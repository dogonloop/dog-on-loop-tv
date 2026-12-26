package com.dogonloop.phone;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;
/** Notices the videos a page loads, then looks at each one: how sharp, how long, and whether the TV may play it. */
final class Finder {
  /** The cookies of the page it looks at. */ android.webkit.CookieManager jar;
  static final class Video {
    String url, kind, title = "", page = ""; final long seen = SystemClock.elapsedRealtime(); final TreeSet<Integer> tall = new TreeSet<>(Collections.reverseOrder()); long len, size; boolean live, locked, sound; int pick; /** From before the page moved on. It stays until something newer is found. */ boolean old; final Map<String, String> heads = new LinkedHashMap<>();
    /** Long enough to be the episode itself, not a preview. */ boolean main() { return !locked && (live || len == 0 || len > 240_000); }
    long worth() { return (locked ? 0 : 40_000_000_000L) + (live ? 7_200_000 : len > 0 ? Math.min(len, 14_400_000L) : 600_000) * 1000L + (tall.isEmpty() ? 0 : tall.first()) + (kind.equals("file") ? 0 : 5); }
    String about() {
      List<String> l = new ArrayList<>(); if (!tall.isEmpty()) l.add((tall.size() > 1 ? "Up to " : "") + tall.first() + "p"); if (live) l.add("Live"); else if (len > 0) l.add(length(len));
      if (size > 0) l.add(size > 1_000_000_000 ? String.format(Locale.ROOT, "%.1f GB", size / 1e9) : Math.max(1, size / 1_000_000) + " MB"); return l.isEmpty() ? "Video" : String.join("  ·  ", l);
    }
    JSONObject job(long at, List<String[]> subs) throws JSONException {
      JSONArray a = new JSONArray(); for (String[] s : subs) a.put(new JSONObject().put("url", s[0]).put("name", s[1]));
      return new JSONObject().put("url", url).put("title", title).put("type", kind.equals("file") ? "" : kind).put("page", page).put("height", pick).put("at", at).put("heads", new JSONObject(heads)).put("subs", a);
    }
  }
  private static final Pattern LIST = Pattern.compile("(?i)\\.(m3u8|mpd)(?:$|[?&/;])|\\.ism/manifest|format=m3u8"), FILE = Pattern.compile("(?i)\\.(mp4|m4v|webm|mkv|mov)$"), SUB = Pattern.compile("(?i)\\.(vtt|srt)$"),
    PART = Pattern.compile("(?i)\\.(ts|m4s|m4a|aac|vtt|srt|key|jpg|jpeg|png|webp|gif|svg|js|css|woff2?|ico|html?)$|/(seg|segment|frag|chunk|init)[-_]?[^/]*\\.mp4$|[-_]fragmented\\.mp4$"),
    HOME = Pattern.compile("(?i)^(localhost|.*\\.local|127\\..*|10\\..*|192\\.168\\..*|169\\.254\\..*|172\\.(1[6-9]|2\\d|3[01])\\..*|\\[.*)$");
  private final Handler ui = new Handler(Looper.getMainLooper()); private final Runnable changed; private final String ua; private final ExecutorService io = Executors.newFixedThreadPool(3);
  private final Map<String, Map<String, String>> asked = Collections.synchronizedMap(new LinkedHashMap<String, Map<String, String>>() { @Override protected boolean removeEldestEntry(Map.Entry<String, Map<String, String>> e) { return size() > 500; } });
  private final Set<String> tried = Collections.synchronizedSet(new HashSet<>()), inside = Collections.synchronizedSet(new HashSet<>()); private final List<Video> all = new ArrayList<>(); private final List<String[]> subs = new ArrayList<>();
  /** A video is running on this page, whether its address is known or not. */ volatile boolean runs;
  private volatile int page; volatile String address = ""; volatile long at, len;
  Finder(String agent, Runnable r) { ua = agent; changed = r; }
  /** A new page starts empty. */
  synchronized void clear() { page++; all.clear(); subs.clear(); tried.clear(); inside.clear(); asked.clear(); at = len = 0; runs = false; ui.post(changed); }
  /** Look again at everything, also at what didn't answer the first time. */ synchronized void retry() { Set<String> stay = new HashSet<>(); for (Video v : all) stay.add(v.url); tried.retainAll(stay); }
  /** The page swapped its content without loading a new page. What was there before goes, what just came stays. */
  synchronized void moved(String u) { String a = address; address = u; String x = a.replaceFirst("#.*$", ""), y = u.replaceFirst("#.*$", ""); if (x.equals(y)) return; long t = SystemClock.elapsedRealtime() - 3000; boolean other = !bare(x).equals(bare(y)); for (Video v : all) if (v.seen < t) { v.old = true; if (other) tried.remove(v.url); } if (other) { subs.clear(); at = len = 0; } ui.post(changed); }
  synchronized List<Video> videos() { List<Video> l = new ArrayList<>(); for (Video v : all) if (!inside.contains(v.url)) l.add(v); Collections.sort(l, (a, b) -> { if (a.old != b.old) return a.old ? 1 : -1; boolean x = a.main(), y = b.main(); if (x != y) return x ? -1 : 1; long gap = b.seen - a.seen; return x && Math.abs(gap) > 12_000 ? Long.signum(gap) : Long.compare(b.worth(), a.worth()); }); return l.size() > 12 ? new ArrayList<>(l.subList(0, 12)) : l; }
  synchronized List<String[]> subtitles() { return new ArrayList<>(subs); }

  /** Every request of the page passes here, on a background thread. */
  void request(WebResourceRequest r) {
    if (!"GET".equals(r.getMethod()) || r.isForMainFrame() && !FILE.matcher(path(r.getUrl())).find()) return; String u = r.getUrl().toString(), q = path(r.getUrl()); if (!u.startsWith("http")) return;
    Map<String, String> h = r.getRequestHeaders() == null ? new HashMap<>() : r.getRequestHeaders(); asked.put(u, h);
    if (SUB.matcher(q).find()) { synchronized (this) { for (String[] s : subs) if (s[0].equals(u)) return; if (subs.size() < 12 && !q.toLowerCase(Locale.ROOT).matches(".*(thumb|sprite|preview|storyboard).*")) subs.add(new String[]{u, sub(q, subs.size() + 1)}); } return; }
    boolean range = false; for (String k : h.keySet()) if (k.equalsIgnoreCase("range")) range = true;
    if (LIST.matcher(u).find() || !PART.matcher(q).find() && (FILE.matcher(q).find() || range)) consider(u, "");
  }
  private static String path(Uri u) { return u.getPath() == null ? "" : u.getPath(); }
  private static String sub(String q, int n) {
    String f = q.substring(q.lastIndexOf('/') + 1).replaceAll("\\.\\w+$", ""); Matcher m = Pattern.compile("(?i)(english|hindi|spanish|french|german|japanese|arabic|portuguese|italian|russian|korean|chinese)").matcher(f);
    if (m.find()) return m.group(1).substring(0, 1).toUpperCase(Locale.ROOT) + m.group(1).substring(1).toLowerCase(Locale.ROOT);
    m = Pattern.compile("(?i)(?:^|[._-])(en|hi|es|fr|de|ja|ar|pt|it|ru|ko|zh)(?:[._-]|$)").matcher(f); return m.find() ? new Locale(m.group(1)).getDisplayLanguage(Locale.ENGLISH) : "Subtitles " + n;
  }
  /** Told by the small script inside the page. */
  void told(String u, String kind, String frame) { if (!u.startsWith("http") || kind.equals("el") && PART.matcher(path(Uri.parse(u))).find()) return; consider(u, frame); }
  private void consider(String u, String frame) {
    String host = Uri.parse(u).getHost(), mine = Uri.parse(address).getHost(); if (host == null || HOME.matcher(host).matches() && !host.equals(mine) || !tried.add(u)) return; if (tried.size() > 400) { tried.clear(); tried.add(u); } int p = page; String a = address;
    io.execute(() -> {
      if (p != page) return;
      try {
        Video v = look(u, frame, a); if (v == null || p != page) return; v.page = a;
        synchronized (this) {
          if (p != page) return; String k = bare(u);
          for (Iterator<Video> i = all.iterator(); i.hasNext(); ) { Video o = i.next(); if (o.kind.equals(v.kind) && (v.kind.equals("file") ? v.size > 0 && o.size == v.size && o.len == v.len : bare(o.url).equals(k)) && o.tall.equals(v.tall)) { v.pick = o.pick; i.remove(); } }
          all.add(v); if (v.main()) for (Iterator<Video> i = all.iterator(); i.hasNext(); ) if (i.next().old) i.remove();
        }
        ui.post(changed);
      } catch (Exception e) { android.util.Log.i("Finder", "skipped one: " + e.getClass().getSimpleName()); }
    });
  }
  private static String bare(String u) { int i = u.indexOf('?'); return i < 0 ? u : u.substring(0, i); }

  /** The same headers the page's own player sent. Many sites answer only to those. */
  private Map<String, String> heads(String u, String frame, String page) {
    Map<String, String> h = new LinkedHashMap<>(), a = asked.get(u);
    if (a != null) for (Map.Entry<String, String> e : a.entrySet()) if (e.getKey().matches("(?i)referer|origin|user-agent|accept|accept-language|authorization|x-[a-z0-9-]+") && !e.getKey().equalsIgnoreCase("x-requested-with")) h.put(e.getKey(), e.getValue());
    boolean ref = false, agent = false; for (String k : h.keySet()) { ref |= k.equalsIgnoreCase("referer"); agent |= k.equalsIgnoreCase("user-agent"); }
    if (!ref) { Uri f = Uri.parse(frame.startsWith("http") ? frame : page); if (f.getHost() != null) h.put("Referer", f.getScheme() + "://" + f.getAuthority() + "/"); }
    if (!agent) h.put("User-Agent", ua); String c = (jar == null ? android.webkit.CookieManager.getInstance() : jar).getCookie(u); if (c != null && !c.isEmpty()) h.put("Cookie", c); return h;
  }
  private static HttpURLConnection open(String u, Map<String, String> h, String range) throws IOException {
    URL a = new URL(u); String first = a.getHost();
    for (int i = 0; i < 6; i++) {
      HttpURLConnection x = (HttpURLConnection) a.openConnection(); x.setInstanceFollowRedirects(false); x.setConnectTimeout(9000); x.setReadTimeout(12_000);
      for (Map.Entry<String, String> e : h.entrySet()) if (first.equals(a.getHost()) || !e.getKey().matches("(?i)cookie|authorization")) x.setRequestProperty(e.getKey(), e.getValue());
      if (range != null) x.setRequestProperty("Range", range); int c = x.getResponseCode(); String to = x.getHeaderField("Location"); if (c < 300 || c > 399 || to == null) return x;
      URL b = new URL(a, to); x.disconnect(); if (!b.getProtocol().startsWith("http")) throw new IOException("odd redirect"); a = b;
    }
    throw new IOException("too many redirects");
  }
  private Video look(String u, String frame, String page) throws Exception {
    Map<String, String> h = heads(u, frame, page); boolean list = LIST.matcher(u).find(); HttpURLConnection x = open(u, h, list ? null : "bytes=0-65535"); if (x.getResponseCode() == 416 || x.getResponseCode() == 400) { x.disconnect(); x = open(u, h, null); }
    try {
      if (x.getResponseCode() / 100 != 2) return null; String type = String.valueOf(x.getContentType()).toLowerCase(Locale.ROOT); Video v = new Video(); v.url = u; v.heads.putAll(h);
      byte[] top = new byte[1024]; int n = 0, k; InputStream in = x.getInputStream(); while (n < top.length && (k = in.read(top, n, top.length - n)) > 0) n += k; String s = new String(top, 0, n, "ISO-8859-1"), q = s.trim();
      if (q.contains("#EXTM3U") && q.indexOf("#EXTM3U") < 6) { v.kind = "hls"; s += text(in, 3_000_000); return hls(v, s, x.getURL(), h) ? v : null; }
      if (q.contains("<MPD") || q.startsWith("<") && type.contains("dash")) {
        v.kind = "dash"; s += text(in, 3_000_000); Matcher m = Pattern.compile("\\bheight=\"(\\d+)\"").matcher(s); while (m.find()) v.tall.add(tall(0, Integer.parseInt(m.group(1))));
        m = Pattern.compile("mediaPresentationDuration=\"PT(?:([\\d.]+)H)?(?:([\\d.]+)M)?(?:([\\d.]+)S)?\"").matcher(s); if (m.find()) v.len = (long) ((num(m.group(1)) * 3600 + num(m.group(2)) * 60 + num(m.group(3))) * 1000);
        v.live = s.contains("type=\"dynamic\""); v.locked = s.contains("<ContentProtection") && !s.toLowerCase(Locale.ROOT).contains("clearkey"); return v;
      }
      if (q.contains("<SmoothStreamingMedia")) { v.kind = "smooth"; s += text(in, 3_000_000); v.locked = s.contains("ProtectionHeader"); return v; }
      boolean mp4 = n > 12 && top[4] == 'f' && top[5] == 't' && top[6] == 'y' && top[7] == 'p', mkv = n > 4 && (top[0] & 255) == 0x1A && (top[1] & 255) == 0x45 && (top[2] & 255) == 0xDF; if (!mp4 && !mkv && !type.startsWith("video/") || type.contains("mp2t")) return null;
      v.kind = "file"; String r = x.getHeaderField("Content-Range"); long whole = r != null && r.matches(".*/\\d+") ? Long.parseLong(r.substring(r.lastIndexOf('/') + 1)) : x.getContentLengthLong(); if (whole > 0 && whole < 400_000) return null; v.size = Math.max(0, whole); measure(v); return v.sound || v.len > 0 && v.len < 4000 ? null : v;
    } finally { x.disconnect(); }
  }
  private static void measure(Video v) {
    MediaMetadataRetriever d = new MediaMetadataRetriever();
    try { d.setDataSource(v.url, v.heads); String l = d.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION), w = d.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), t = d.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT); v.len = l == null ? 0 : Long.parseLong(l); if (t != null && w != null) v.tall.add(tall(Integer.parseInt(w), Integer.parseInt(t))); else if (l != null) v.sound = true; }
    catch (Exception e) { /* it may still play */ } finally { try { d.release(); } catch (Exception e) { /* done */ } }
  }
  private static double num(String s) { return s == null ? 0 : Double.parseDouble(s); }
  /** Wide films are cut in height, so the width says more about the quality. */
  static int tall(int w, int h) { if (w <= 0 || h > w) return h; int s = Math.round(Math.max(h, w * 9 / 16f)); for (int n : new int[]{2160, 1440, 1080, 720, 576, 480, 360, 240, 144}) if (Math.abs(s - n) <= n / 12) return n; return h; }
  private boolean hls(Video v, String s, URL base, Map<String, String> h) throws Exception {
    v.locked = locked(s); if (!s.contains("#EXT-X-STREAM-INF")) { time(v, s); return s.contains("#EXTINF") && (v.live || v.len >= 4000); }
    String[] l = s.split("\\r?\\n"); String best = null; long top = -1;
    for (int i = 0; i < l.length; i++) {
      Matcher m = Pattern.compile("URI=\"([^\"]+)\"").matcher(l[i]); if (l[i].startsWith("#EXT-X-MEDIA") && m.find()) inside.add(new URL(base, m.group(1)).toString()); if (!l[i].startsWith("#EXT-X-STREAM-INF")) continue;
      int j = i + 1; while (j < l.length && (l[j].trim().isEmpty() || l[j].startsWith("#"))) j++; if (j >= l.length) break; String u = new URL(base, l[j].trim()).toString(); inside.add(u);
      m = Pattern.compile("RESOLUTION=(\\d+)x(\\d+)").matcher(l[i]); if (m.find()) v.tall.add(tall(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)))); m = Pattern.compile("[:,]BANDWIDTH=(\\d+)").matcher(l[i]); long b = m.find() ? Long.parseLong(m.group(1)) : 0; if (b > top) { top = b; best = u; }
    }
    inside.remove(v.url); if (best == null) return false; Map<String, String> k = new LinkedHashMap<>(h); if (!new URL(best).getHost().equals(new URL(v.url).getHost())) { k.remove("Cookie"); k.remove("Authorization"); }
    HttpURLConnection x = null; try { x = open(best, k, null); if (x.getResponseCode() == 200) { String t = text(x.getInputStream(), 3_000_000); v.locked |= locked(t); time(v, t); } } catch (IOException e) { /* the length stays unknown */ } finally { if (x != null) x.disconnect(); } return true;
  }
  private static boolean locked(String s) { return Pattern.compile("#EXT-X-(?:SESSION-)?KEY:[^\\n]*(?:urn:uuid:|com\\.apple\\.streamingkeydelivery|com\\.microsoft\\.playready|widevine)", Pattern.CASE_INSENSITIVE).matcher(s).find(); }
  private static void time(Video v, String s) { Matcher m = Pattern.compile("#EXTINF:([\\d.]+)").matcher(s); double t = 0; while (m.find()) t += Double.parseDouble(m.group(1)); v.len = (long) (t * 1000); v.live = !s.contains("#EXT-X-ENDLIST") && !s.contains("PLAYLIST-TYPE:VOD") && s.contains("#EXTINF"); }
  static String text(InputStream in, int max) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; while (o.size() < max && (n = in.read(b)) > 0) o.write(b, 0, n); return o.toString("UTF-8"); }
  static String length(long ms) { long m = Math.round(ms / 60000.); return ms < 60_000 ? Math.max(1, ms / 1000) + " s" : m < 60 ? m + " min" : m / 60 + " h" + (m % 60 > 0 ? " " + m % 60 + " min" : ""); }
}
