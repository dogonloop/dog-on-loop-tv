package com.dogonloop.phone;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
/** Pictures: from memory at once, else from this phone's storage, else from the web or the TV. Never on the screen's own thread. */
final class Pics {
  private final LruCache<String, Bitmap> kept = new LruCache<String, Bitmap>((int) Math.min(48_000, Runtime.getRuntime().maxMemory() / 1024 / 6)) { @Override protected int sizeOf(String k, Bitmap b) { return Math.max(1, b.getByteCount() / 1024); } };
  private final Map<String, List<Runnable>> asked = new HashMap<>(); private final Map<String, Long> failed = new HashMap<>(); private final ExecutorService work = new ThreadPoolExecutor(4, 4, 5, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() { @Override public boolean offer(Runnable r) { return offerFirst(r); } /* what was asked last is what is on the screen */ }, r -> { Thread t = new Thread(r, "Pics"); t.setPriority(3); return t; }); private final Handler ui = new Handler(Looper.getMainLooper()); private final File dir; private final Tv tv;
  Pics(Context c, Tv t) { dir = new File(c.getCacheDir(), "pics"); dir.mkdirs(); tv = t; work.execute(this::tidy); }
  /** The picture if it is ready. Otherwise it is fetched and "then" runs when it is there. Addresses that start with / are the TV's. */
  Bitmap get(String u, int w, Runnable then) {
    if (u == null || u.isEmpty()) return null; Bitmap b = kept.get(u); if (b != null) return b; Long f = failed.get(u); if (f != null && SystemClock.elapsedRealtime() - f < 20_000) return null; List<Runnable> l = asked.get(u); if (l != null) { if (!l.contains(then)) l.add(then); return null; }
    l = new ArrayList<>(); l.add(then); asked.put(u, l); List<Runnable> all = l; work.execute(() -> { Bitmap x = null; try { x = load(u, w); } catch (Exception | OutOfMemoryError e) { /* it stays empty */ } Bitmap y = x; ui.post(() -> { asked.remove(u); if (y != null) kept.put(u, y); else failed.put(u, SystemClock.elapsedRealtime()); for (Runnable r : all) r.run(); }); }); return null;
  }
  private Bitmap load(String u, int w) throws Exception {
    boolean mine = u.startsWith("/"); File f = new File(dir, Integer.toHexString(u.hashCode()) + Integer.toHexString(u.length() * 31 + u.charAt(u.length() / 2))); byte[] b = null; boolean keep = !u.startsWith("/cover"); if (keep && f.exists()) { try (InputStream in = new FileInputStream(f)) { b = all(in); } f.setLastModified(System.currentTimeMillis()); }
    if (b == null || b.length < 50) { if (mine) b = tv.bytes(u); else { HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection(); h.setConnectTimeout(8000); h.setReadTimeout(12000); try (InputStream in = h.getInputStream()) { b = all(in); } finally { h.disconnect(); } } if (keep && b.length > 50) { File n = new File(f.getPath() + ".new" + Thread.currentThread().getId()); try (OutputStream o = new FileOutputStream(n)) { o.write(b); } n.renameTo(f); } }
    BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, o); int k = 1; while (o.outWidth / (k * 2) >= w) k *= 2; o = new BitmapFactory.Options(); o.inSampleSize = k; Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length, o); if (x == null) f.delete(); return x;
  }
  static byte[] all(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(32768); byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 9_000_000) throw new IOException("too big"); } return o.toByteArray(); }
  /** Keeps the newest 60 MB. */
  private void tidy() { File[] l = dir.listFiles(); if (l == null) return; long sum = 0; Arrays.sort(l, (a, b) -> Long.compare(b.lastModified(), a.lastModified())); for (File f : l) { sum += f.length(); if (sum > 60_000_000) f.delete(); } }
}
