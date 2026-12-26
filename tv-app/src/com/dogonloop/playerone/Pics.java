package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
/** Loads posters and artwork from the web once, keeps them on the TV, and hands them over at exactly the size needed. The newest request always goes first. */
final class Pics {
  interface Got { void on(Bitmap b); }
  private final Context c; private final File dir; private final Hub hub; private final Map<Long, Bitmap> ready = new ConcurrentHashMap<>(); private final Set<Long> busy = Collections.newSetFromMap(new ConcurrentHashMap<>()); private final Map<Long, Long> failed = new ConcurrentHashMap<>();
  private final ThreadPoolExecutor pool = new ThreadPoolExecutor(3, 3, 20, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() { @Override public boolean offer(Runnable r) { return super.offerFirst(r); } }, r -> { Thread t = new Thread(r, "Pics"); t.setPriority(2); return t; });
  Pics(Context c, Hub h) { this.c = c; hub = h; dir = new File(c.getCacheDir(), "pics"); dir.mkdirs(); pool.execute(this::trim); }
  /** Null until it is there. fit keeps the whole picture, otherwise it fills the box. */
  Layers.Tex get(Layers l, String url, int w, int h, boolean fit) {
    if (url == null || url.isEmpty()) return null; long k = Layers.mix(Layers.id(url), w * 5000L + h); Layers.Tex t = l.have(k); if (t != null) return t; Bitmap b = ready.remove(k); if (b != null) return l.put(k, b);
    Long f = failed.get(k); if (f != null && android.os.SystemClock.elapsedRealtime() - f < 60_000) return null; if (busy.add(k)) pool.execute(() -> { Bitmap x = null; try { x = size(load(url), w, h, fit); } catch (Throwable e) { failed.put(k, android.os.SystemClock.elapsedRealtime()); } if (x != null) ready.put(k, x); busy.remove(k); hub.ui.post(hub.changed); }); return null;
  }
  void full(String url, Got g) { pool.execute(() -> { Bitmap b = null; try { b = load(url); } catch (Throwable e) { /* keep what is there */ } Bitmap x = b; hub.ui.post(() -> g.on(x)); }); }
  private Bitmap load(String url) throws Exception {
    if (url.startsWith("asset:")) try (InputStream in = c.getAssets().open(url.substring(6))) { return BitmapFactory.decodeStream(in); }
    if (url.startsWith("file:")) { Bitmap x = BitmapFactory.decodeFile(url.substring(5, url.indexOf('?'))); if (x == null) throw new IOException("no picture"); return x; }
    File f = new File(dir, Long.toHexString(Layers.id(url))); byte[] b; if (f.exists()) { f.setLastModified(System.currentTimeMillis()); try (InputStream in = new FileInputStream(f)) { b = Net.all(in); } } else { b = Net.bytes(url); File t = new File(dir, f.getName() + "." + Thread.currentThread().getId()); try (OutputStream o = new FileOutputStream(t)) { o.write(b); } t.renameTo(f); }
    Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length); if (x == null) { f.delete(); throw new IOException("not a picture"); } return x;
  }
  private static Bitmap size(Bitmap b, int w, int h, boolean fit) {
    float k = fit ? Math.min(w / (float) b.getWidth(), h / (float) b.getHeight()) : Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()); int ow = fit ? Math.max(1, Math.round(b.getWidth() * k)) : w, oh = fit ? Math.max(1, Math.round(b.getHeight() * k)) : h; while (b.getWidth() > ow * 3) b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
    k = fit ? ow / (float) b.getWidth() : Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()); Bitmap o = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((ow - b.getWidth() * k) / 2, (oh - b.getHeight() * k) / 2); new Canvas(o).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG)); return o;
  }
  /** Keeps at most about 120 MB of artwork. */
  private void trim() { File[] f = dir.listFiles(); if (f == null) return; Arrays.sort(f, (a, b) -> Long.compare(b.lastModified(), a.lastModified())); long n = 0; for (File x : f) { n += x.length(); if (n > 120_000_000L) x.delete(); } }
}
