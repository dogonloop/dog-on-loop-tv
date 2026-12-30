package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.json.*;
/**
 * Every wallpaper that can be chosen, whether it's on the TV or not. The live ones come from their own place on GitHub.
 * Pictures of films and series belong to the studios: the app only knows their names and gets a picture straight from MetaHub when somebody chooses it. Fan art comes from Wallhaven in the same way.
 */
final class Library {
  static final class Entry { final String id, title; final int set; String small, big, sign = "", from = ""; /** Where its short film is, when it moves. */ String[] clip; /** One of the live ones. */ Walls.Item item; Entry(String i, String t, int s) { id = i; title = t; set = s; } }
  /** In the order they're shown. */ static final int[] ORDER = {11, 7, 8, 9, 1, 2, 3, 4, 5}; private static final String[] NAMES = {"", "Anime", "Games", "Calm", "Harry Potter", "Marvel", "My photos", "Bollywood", "Hollywood", "Series", "From the web", "Moving"};
  static String name(int set) { return NAMES[set]; }
  private static final String ART = "https://images.metahub.space/background/"; private static final Map<String, Entry> known = new ConcurrentHashMap<>(); private static List<Entry> films;

  /** The famous ones, whose depth is known, so they move like the live wallpapers. */
  private static synchronized List<Entry> films(Context c) {
    if (films != null) return films; List<Entry> l = new ArrayList<>(); try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("library.txt"), "UTF-8"))) { for (String s; (s = r.readLine()) != null; ) { String[] x = s.split("\\|"); if (x.length < 4 || !x[0].matches("tt\\d{5,10}")) continue; Entry e = film(x[0], x[1], x[3].equals("bollywood") ? 7 : x[3].equals("hollywood") ? 8 : 9); if (x.length > 4) e.sign = x[4]; l.add(e); } } catch (IOException e) { /* then only the live ones */ } return films = l;
  }
  private static Entry film(String tt, String title, int set) { String id = "w-" + tt; Entry e = known.get(id); if (e != null) return e; e = new Entry(id, title, set); e.small = ART + "small/" + tt + "/img"; e.big = ART + "big/" + tt + "/img"; e.from = "MetaHub"; known.put(id, e); return e; }
  private static final String[] PLACE = {"https://cdn.jsdelivr.net/gh/dogonloop/dog-on-loop-walls@main/moving/", "https://raw.githubusercontent.com/dogonloop/dog-on-loop-walls/main/moving/"}; private static List<Entry> clips; /** The films themselves are large, so they aren't among the pictures. */ private static final String FILMS = "https://github.com/dogonloop/dog-on-loop-walls/releases/download/moving/";
  /** The ones that move: nature and space, filmed by the US National Park Service, by NASA and by people who gave their films away. */
  private static synchronized List<Entry> clips(Context c) { if (clips != null) return clips; List<Entry> l = new ArrayList<>(); try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("moving.txt"), "UTF-8"))) { for (String s; (s = r.readLine()) != null; ) { String[] x = s.split("\\|"); if (x.length < 3 || !x[0].matches("[a-z0-9-]{2,40}")) continue; Entry e = new Entry("w-m-" + x[0], x[1], 11); e.small = PLACE[0] + x[0] + ".s.jpg"; e.big = PLACE[0] + x[0] + ".jpg"; e.clip = new String[]{FILMS + x[0] + ".mp4"}; e.from = x[2]; known.put(e.id, e); l.add(e); } } catch (IOException e) { /* then none */ } return clips = l; }
  /** The picture, from the second place when the first one doesn't answer. */
  static byte[] bytes(String u) throws Exception { try { return Net.bytes(u); } catch (Exception e) { if (!u.startsWith(PLACE[0])) throw e; return Net.bytes(PLACE[1] + u.substring(PLACE[0].length())); } }
  /** Any other film or series from Discover or the search. Null when it has no picture of its own. */
  static Entry of(Context c, Titles.Title t) { if (t == null || !t.id.matches("tt\\d{5,10}")) return null; films(c); return film(t.id, t.name, t.type.equals("movie") ? 8 : 9); }
  private static Entry live(Walls.Item i) { Entry e = known.get(i.name); if (e == null) { e = new Entry(i.name, i.title, i.set); known.put(i.name, e); } e.item = i; return e; }
  static Entry known(Context c, String id) { films(c); clips(c); Walls w = Walls.me; if (w != null) for (Walls.Item i : w.every()) live(i); return known.get(id); }
  static List<Entry> shelf(Context c, Walls w, int set) { if (set == 11) return clips(c); List<Entry> l = new ArrayList<>(); for (Entry e : films(c)) if (e.set == set) l.add(e); for (Walls.Item i : w.every()) if (i.set == set && set < 6) l.add(live(i)); return l; }
  /** What is on the TV already, without the owner's photos. The newest first. */
  static List<Entry> here(Walls w) { List<Entry> l = new ArrayList<>(); for (Walls.Item i : new ArrayList<>(w.all)) if (i.set != 6) { Entry e = known.get(i.name); if (e == null || i.set < 6) e = live(i); else e.small = w.small(i); l.add(e); } Collections.reverse(l); return l; }
  /** One that was fetched in an earlier life of the app. */
  static void remember(String id, String title, int set) { if (!known.containsKey(id)) { if (id.matches("w-tt\\d{5,10}")) film(id.substring(2), title, set); else known.put(id, new Entry(id, title, set)); } }

  /** It was removed from the TV. */ static void forget(String id) { Entry e = known.get(id); if (e == null || e.item != null) return; if (id.startsWith("w-tt")) e.small = ART + "small/" + id.substring(2) + "/img"; else if (id.startsWith("w-m-")) e.small = PLACE[0] + id.substring(4) + ".s.jpg"; else known.remove(id); }

  /** Pictures from Wallhaven: safe for everybody, wide, and at least Full HD. Never on the main thread. */
  static List<Entry> search(String q) throws Exception {
    List<Entry> l = new ArrayList<>(); if (q.trim().length() < 2) return l; JSONArray a = Net.json("https://wallhaven.cc/api/v1/search?purity=100&categories=110&atleast=1920x1080&ratios=16x9&sorting=relevance&q=" + URLEncoder.encode(q.trim(), "UTF-8")).getJSONArray("data"); String t = Character.toUpperCase(q.trim().charAt(0)) + q.trim().substring(1);
    for (int i = 0; i < a.length() && l.size() < 24; i++) { JSONObject o = a.getJSONObject(i); String n = o.optString("id"), big = o.optString("path"), small = o.getJSONObject("thumbs").optString("large"); if (!"sfw".equals(o.optString("purity")) || !n.matches("[a-z0-9]{4,12}") || !big.startsWith("https://w.wallhaven.cc/") || !small.startsWith("https://th.wallhaven.cc/") || o.optInt("dimension_x") > 5120 || o.optLong("file_size") > 9_000_000) continue; Entry e = known.get("w-h" + n); if (e == null) known.put("w-h" + n, e = new Entry("w-h" + n, t, 10)); e.small = small; e.big = big; e.from = "wallhaven.cc/w/" + n; l.add(e); }
    return l;
  }

  /** The middle of a picture, exactly as large as the screen of most TVs. Large ones are read in a smaller size, so a little TV doesn't run out of memory. */
  static Bitmap fit(byte[] b) throws IOException {
    BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, o); if (o.outWidth < 1000 || o.outHeight < 560) throw new IOException("too small"); int s = 1; while (o.outWidth / (s * 2) >= 1920 && o.outHeight / (s * 2) >= 1080) s *= 2; o = new BitmapFactory.Options(); o.inSampleSize = s; Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length, o); if (x == null) throw new IOException("not a picture");
    float k = Math.max(1920f / x.getWidth(), 1080f / x.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((1920 - x.getWidth() * k) / 2, (1080 - x.getHeight() * k) * .3f); Bitmap y = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); new Canvas(y).drawBitmap(x, m, new Paint(Paint.FILTER_BITMAP_FLAG)); x.recycle(); return y;
  }
  /** Is this still the picture whose depth we know? Compares 8 x 8 fields, brighter or darker than the middle. */
  static boolean same(Bitmap b, String sign) {
    if (sign.length() != 16) return false; Bitmap s = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(b, 480, 270, true), 160, 160, true); int[] p = new int[25600]; s.getPixels(p, 0, 160, 0, 0, 160, 160); double[] g = new double[64]; double mid = 0; for (int i = 0; i < p.length; i++) g[i / 160 / 20 * 8 + i % 160 / 20] += .299 * (p[i] >> 16 & 255) + .587 * (p[i] >> 8 & 255) + .114 * (p[i] & 255); for (double v : g) mid += v / 64;
    long h = 0; for (int i = 0; i < 64; i++) if (g[i] > mid) h |= 1L << i; return Long.bitCount(h ^ new java.math.BigInteger(sign, 16).longValue()) <= 9;
  }
}
