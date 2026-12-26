package com.dogonloop.playerone;
import android.graphics.Color;
import android.text.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;
/** Time-stamped lyrics from lrclib.net, laid out once so scrolling stays cheap. */
final class Lyrics {
  private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]");
  final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG); long[] at; StaticLayout[] line; float[] top, glow, y, v; boolean set; int was = -2; float scroll = -1;
  /** Null when there are no timed lyrics for the song. Runs off the main thread. */
  static Lyrics load(String title, String artist, String album, long ms, float d) {
    String t = title.replaceAll("(?i)\\s+-\\s+.*(remaster|version|edit|mono|stereo).*$", ""), a = artist == null ? "" : artist, s = "";
    try { s = Net.json("https://lrclib.net/api/get?track_name=" + enc(t) + "&artist_name=" + enc(a) + "&album_name=" + enc(album == null ? "" : album) + "&duration=" + Math.round(ms / 1000f)).optString("syncedLyrics", ""); } catch (Exception e) { /* try the wider search */ }
    if (!STAMP.matcher(s).find()) try {
      s = ""; JSONArray r = new JSONArray(Net.text("https://lrclib.net/api/search?track_name=" + enc(t) + "&artist_name=" + enc(a.split(",|;| & | feat")[0].trim())));
      for (int i = 0; i < r.length() && s.isEmpty(); i++) { JSONObject o = r.getJSONObject(i); String x = o.optString("syncedLyrics", ""); if (STAMP.matcher(x).find() && (ms <= 0 || Math.abs(o.optDouble("duration") * 1000 - ms) < 4000)) s = x; }
    } catch (Exception e) { return null; }
    return s.isEmpty() ? null : new Lyrics(s, d);
  }
  private static String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }
  private Lyrics(String s, float d) {
    TreeMap<Long, String> m = new TreeMap<>();
    for (String l : s.split("\n")) { Matcher q = STAMP.matcher(l); String w = STAMP.matcher(l).replaceAll("").trim(); while (q.find()) m.put((long) ((Integer.parseInt(q.group(1)) * 60 + Double.parseDouble(q.group(2))) * 1000), w.isEmpty() ? "\u266A" : w); }
    paint.setTypeface(Type.bold); paint.setTextSize(29 * d); paint.setColor(Color.WHITE); int n = m.size(), i = 0; at = new long[n]; line = new StaticLayout[n]; top = new float[n]; glow = new float[n]; this.y = new float[n]; v = new float[n]; float y = 0;
    for (Map.Entry<Long, String> e : m.entrySet()) { at[i] = e.getKey(); line[i] = new StaticLayout(e.getValue(), paint, (int) (540 * d), Layout.Alignment.ALIGN_NORMAL, 1, 0, false); top[i] = y; y += line[i].getHeight() + 18 * d; i++; }
  }
  /** A part without words. */ boolean rest(int i) { String s = line[i].getText().toString(); return s.equals("\u266A"); }
  int now(long pos) { int i = Arrays.binarySearch(at, pos + 150); return i >= 0 ? i : -i - 2; }
}
