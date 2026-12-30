package com.dogonloop.playerone;
import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import java.io.*;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;
/** The wallpapers have their own place on GitHub, so an update of the app stays small. They come in packs: a list says what is in which pack, a few packs load at the same time, and each wallpaper is there as soon as its part has arrived. */
final class Pack {
  private static volatile boolean runs, fresh; private static volatile long looked, next; private static volatile int wrong; private static volatile String at = "main"; private static final Set<String> tried = ConcurrentHashMap.newKeySet();
  /** The line is back: nothing has to wait for its next turn. */ static void again() { if (wrong > 0) next = 0; wrong = 0; if (!known) looked = 0; tried.clear(); } private static volatile boolean known; /** Somebody has just chosen one and is waiting. */ static void now() { next = 0; }
  /** Once a day: is there a new list? True when one has just come. */
  static boolean list(Context c, File dir) {
    long t = SystemClock.elapsedRealtime(); if (looked == 0 || t - looked > (known ? 24 * 3_600_000L : 600_000)) { looked = t; new Thread(() -> { try { String s = text(c, "walls.txt"); if (s.indexOf('|') < 0 || s.length() > 400_000) return; dir.mkdirs(); File f = new File(dir, "more.txt"), n = new File(dir, "more.new"); try (OutputStream o = new FileOutputStream(n)) { o.write(s.getBytes("UTF-8")); } known = true; if (n.renameTo(f)) fresh = true; } catch (Exception e) { Log.i("Pack", "no list: " + e.getClass().getSimpleName()); } }).start(); }
    if (!fresh) return false; fresh = false; return true;
  }
  /** Where a file of that place can be had. The first one is quick almost everywhere; some internet providers block the second. */
  private static String[] from(Context c, String at) { String b = Update.places(c)[1]; Matcher m = Pattern.compile("https://raw\\.githubusercontent\\.com/([^/]+/[^/]+)/[^/]+/").matcher(b); return m.matches() ? new String[]{"https://cdn.jsdelivr.net/gh/" + m.group(1) + "@" + at + "/", "https://raw.githubusercontent.com/" + m.group(1) + "/" + at + "/"} : new String[]{b}; }
  /** The list of packs from whoever answers first. A server that hangs, or a home network with half an IPv6, must not hold everything up. */
  private static String first(Context c, String file, String has) throws Exception {
    String[] f = from(c, "main"); ExecutorService e = Executors.newFixedThreadPool(f.length); try { CompletionService<String> q = new ExecutorCompletionService<>(e); for (String h : f) q.submit(() -> { HttpURLConnection x = open(h + file); try (InputStream in = x.getInputStream()) { String s = new String(Net.all(in), "UTF-8"); if (!s.contains(has)) throw new IOException("something else"); return s; } finally { x.disconnect(); } }); Exception why = null; for (int i = 0; i < f.length; i++) try { return q.take().get(); } catch (ExecutionException x) { why = x; } throw why; } finally { e.shutdown(); }
  }
  /** Gives up on a dead address sooner than usual: the next one is often fine. */ private static HttpURLConnection open(String url) throws Exception { HttpURLConnection x = Net.open(url); x.setConnectTimeout(3000); return x; }
  /** The lists have to be the newest ones, so here GitHub itself comes first. */
  private static String text(Context c, String file) throws Exception { String[] f = from(c, "main"); Exception e = null; for (int i = f.length - 1; i >= 0; i--) try { return Net.text(f[i] + file); } catch (Exception x) { e = x; } throw e; }

  private static final class Bit { String kind, sum; int size; Walls.Item item; long start; }
  /** Everything in want, as fast as the line allows. */
  static void fetch(Context c, File dir, List<Walls.Item> want, Diary.Got<Walls.Item> got) {
    if (runs || want.isEmpty() || SystemClock.elapsedRealtime() < next) return; runs = true; Thread t = new Thread(() -> {
      Set<Walls.Item> left = ConcurrentHashMap.newKeySet(); left.addAll(want); try {
        dir.mkdirs(); for (File f : files(dir)) if (f.getName().endsWith(".part")) f.delete(); Map<String, Walls.Item> by = new HashMap<>(); for (Walls.Item i : want) by.put(i.name, i); JSONObject j = new JSONObject(first(c, "packs/list.json", "\"packs\"")); String a = j.getString("at"); if (a.matches("[0-9a-f]{40}")) at = a; JSONArray packs = j.getJSONArray("packs"); ExecutorService many = Executors.newFixedThreadPool(3, r -> { Thread x = new Thread(r, "Pack"); x.setPriority(4); return x; });
        for (int i = 0; i < packs.length(); i++) {
          JSONObject p = packs.getJSONObject(i); String file = p.getString("file"); JSONArray l = p.getJSONArray("items"); List<Bit> bits = new ArrayList<>(); long pos = 0; for (int k = 0; k < l.length(); k++) { JSONArray x = l.getJSONArray(k); Bit b = new Bit(); b.kind = x.getString(1); b.size = x.getInt(2); b.sum = x.getString(3); b.start = pos; pos += b.size; b.item = by.get(x.getString(0)); if (b.item != null && b.size > 0 && b.size < 4_000_000) bits.add(b); }
          if (!bits.isEmpty() && file.matches("[0-9a-f]{8,64}\\.bin")) many.execute(() -> { for (int n = 0; n < 4; n++) for (String host : from(c, at)) try { take(host + "packs/" + file, dir, bits, x -> { if (left.remove(x)) got.on(x); }); return; } catch (Exception e) { Log.i("Pack", file + ": " + e); if (e instanceof Full) return; } });
        }
        many.shutdown(); many.awaitTermination(30, TimeUnit.MINUTES); for (Walls.Item i : new ArrayList<>(left)) if (!by.isEmpty() && !packed(packs, i.name)) { single(c, dir, i); left.remove(i); got.on(i); }   // somebody added it without making a pack
      } catch (Exception e) { Log.i("Pack", "stopped: " + e); }
      if (left.isEmpty()) wrong = 0; else { wrong = Math.min(6, wrong + 1); next = SystemClock.elapsedRealtime() + (10_000L << wrong); } SystemClock.sleep(2500); /* the home screen takes them over in between */ runs = false;
    }, "Packs"); t.setPriority(4); t.start();
  }
  private static boolean packed(JSONArray packs, String name) throws JSONException { for (int i = 0; i < packs.length(); i++) { JSONArray l = packs.getJSONObject(i).getJSONArray("items"); for (int k = 0; k < l.length(); k++) if (l.getJSONArray(k).getString(0).equals(name)) return true; } return false; }
  private static File[] files(File dir) { File[] f = dir.listFiles(); return f == null ? new File[0] : f; }
  private static final class Full extends IOException { Full() { super("little room"); } }
  private static File file(File dir, Bit b) { return new File(dir, b.item.name + (b.kind.equals("s") ? ".s.jpg" : b.kind.equals("d") ? ".d.jpg" : ".webp")); }

  /** One pack, from the first piece that is missing to the last one. A piece only counts when it is exactly what the list says, so a broken line costs nothing that has already arrived. */
  private static void take(String url, File dir, List<Bit> bits, Diary.Got<Walls.Item> got) throws Exception {
    List<Bit> need = new ArrayList<>(); for (Bit b : bits) if (!file(dir, b).exists()) need.add(b); if (!need.isEmpty()) {
      if (dir.getUsableSpace() < 150_000_000L) throw new Full(); Bit z = need.get(need.size() - 1); long pos = need.get(0).start, end = z.start + z.size; HttpURLConnection x = open(url); x.setRequestProperty("Accept-Encoding", "identity"); x.setRequestProperty("Range", "bytes=" + pos + "-" + (end - 1));
      try { int code = x.getResponseCode(); if (code != 206 && code != 200) throw new IOException("answer " + code); if (code == 200) pos = 0; try (InputStream in = new BufferedInputStream(x.getInputStream(), 1 << 16)) { for (Bit b : need) { for (long n; pos < b.start; pos += n) if ((n = in.skip(b.start - pos)) <= 0) { if (in.read() < 0) throw new EOFException(); n = 1; } byte[] d = new byte[b.size]; int n = 0; for (int k; n < d.length && (k = in.read(d, n, d.length - n)) > 0; ) n += k; if (n < d.length) throw new EOFException(); pos += n; if (!sum(d).startsWith(b.sum)) throw new IOException("other bytes in " + b.item.name); keep(d, file(dir, b)); if (all(dir, bits, b.item)) got.on(b.item); } } } finally { x.disconnect(); }
    }
    for (Bit b : bits) if (all(dir, bits, b.item)) got.on(b.item);
  }
  private static boolean all(File dir, List<Bit> bits, Walls.Item i) { for (Bit b : bits) if (b.item == i && !file(dir, b).exists()) return false; return true; }
  private static String sum(byte[] d) throws Exception { StringBuilder s = new StringBuilder(); for (byte b : MessageDigest.getInstance("SHA-256").digest(d)) s.append(String.format("%02x", b)); return s.toString(); }
  private static void keep(byte[] d, File to) throws IOException { File part = new File(to.getPath() + ".part"); try (OutputStream o = new FileOutputStream(part)) { o.write(d); } catch (IOException e) { part.delete(); throw e; } if (!part.renameTo(to)) { part.delete(); throw new IOException("rename"); } }

  /** A wallpaper that is in no pack. */
  private static void single(Context c, File dir, Walls.Item i) throws Exception { if (i.far) { keep(load(c, "thumbs/" + i.name + ".jpg", 0xFFD8FF), new File(dir, i.name + ".s.jpg")); try { keep(load(c, "depth/" + i.name + ".jpg", 0xFFD8FF), new File(dir, i.name + ".d.jpg")); } catch (FileNotFoundException e) { /* then it is flat */ } } keep(load(c, "jpg/" + i.name + ".jpg", 0xFFD8FF), new File(dir, i.name + ".w.jpg")); }
  /** first3: how such a file has to begin. */
  private static byte[] load(Context c, String path, int first3) throws Exception { Exception why = null; for (String h : from(c, at)) try { HttpURLConnection x = open(h + path); try { int code = x.getResponseCode(); if (code == 404) throw new FileNotFoundException(path); if (code != 200) throw new IOException("answer " + code); int all = x.getContentLength(); byte[] d; try (InputStream in = x.getInputStream()) { d = Net.all(in); } if (all > 0 && d.length != all || d.length < 16 || ((d[0] & 255) | (d[1] & 255) << 8 | (d[2] & 255) << 16) != first3) throw new IOException("incomplete"); return d; } finally { x.disconnect(); } } catch (Exception e) { why = e; } throw why; }

  /** The version of a wallpaper that the graphics chip reads directly: nine times as large, but quicker and calmer to show. It comes for the wallpaper that is on the screen, once each. */
  static void sharp(Context c, File dir, Walls.Item i, Runnable done) {
    if (runs || !tried.add(i.name) || dir.getUsableSpace() < 400_000_000L) return; runs = true; Thread t = new Thread(() -> { try { keep(load(c, i.name + ".astc", 0xA1AB13), new File(dir, i.name + ".astc")); done.run(); } catch (Exception e) { Log.i("Pack", "stays light: " + i.name + " " + e.getClass().getSimpleName()); } finally { runs = false; } }, "Sharp"); t.setPriority(2); t.start();
  }
}
