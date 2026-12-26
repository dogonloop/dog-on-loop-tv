package com.dogonloop.playerone;
import android.content.Context;
import java.io.*;
import java.net.HttpURLConnection;
import java.util.*;
/** The wallpapers have their own place on GitHub, so an update of the app stays small. What this TV doesn't have yet comes quietly, one after another, also when new ones are added later. */
final class Pack {
  private static volatile boolean runs;
  private static volatile long looked; private static volatile boolean fresh;
  /** Once a day: is there a new list? True when one has just come. */
  static boolean list(Context c, File dir) {
    long t = android.os.SystemClock.elapsedRealtime(); if (looked == 0 || t - looked > 24 * 3_600_000L) { looked = t; new Thread(() -> { try { String s = Net.text(Update.places(c)[1] + "walls.txt"); if (s.indexOf('|') < 0 || s.length() > 400_000) return; dir.mkdirs(); File f = new File(dir, "more.txt"), n = new File(dir, "more.new"); try (OutputStream o = new FileOutputStream(n)) { o.write(s.getBytes("UTF-8")); } if (n.renameTo(f)) fresh = true; } catch (Exception e) { android.util.Log.i("Pack", "no list: " + e.getClass().getSimpleName()); } }).start(); }
    if (!fresh) return false; fresh = false; return true;
  }
  static void fetch(Context c, File dir, List<Walls.Item> want, Diary.Got<Walls.Item> got) {
    if (runs || want.isEmpty()) return; runs = true; Thread t = new Thread(() -> {
      try { String from = Update.places(c)[1]; dir.mkdirs(); int wrong = 0; for (Walls.Item i : want) while (true) { try { if (i.far) { one(from + "thumbs/" + i.name + ".jpg", new File(dir, i.name + ".s.jpg"), 0xFFD8FF); try { one(from + "depth/" + i.name + ".jpg", new File(dir, i.name + ".d.jpg"), 0xFFD8FF); } catch (FileNotFoundException e) { /* then it is flat */ } } if (Scene.astc) one(from + i.file, new File(dir, i.file), 0xA1AB13); else one(from + "jpg/" + i.name + ".jpg", Walls.plainFile(dir, i), 0xFFD8FF); got.on(i); wrong = 0; break; } catch (FileNotFoundException e) { android.util.Log.i("Pack", "not there: " + i.name); break; } catch (Exception e) { android.util.Log.i("Pack", i.name + ": " + e); if (++wrong > 8) return; Thread.sleep(Math.min(600_000, 5000L << wrong)); } } } catch (InterruptedException e) { /* next time */ } finally { android.os.SystemClock.sleep(60_000); runs = false; }
    }, "Pack"); t.setPriority(2); t.start();
  }
  /** first: how such a file has to begin. */ private static void one(String url, File to, int first3) throws Exception {
    if (to.exists()) return; if (to.getParentFile().getUsableSpace() < 300_000_000L) throw new IOException("little room"); File part = new File(to.getPath() + ".part"); HttpURLConnection x = Net.open(url); try { if (x.getResponseCode() == 404) throw new FileNotFoundException(url); long all = x.getContentLength(), n = 0; int first = -1; byte[] b = new byte[65536]; try (InputStream in = x.getInputStream(); OutputStream o = new FileOutputStream(part)) { for (int k; (k = in.read(b)) > 0; ) { if (first < 0 && k > 3) first = b[0] & 255 | (b[1] & 255) << 8 | (b[2] & 255) << 16; o.write(b, 0, k); n += k; } } if (all > 0 && n != all || first != first3) throw new IOException("incomplete"); if (!part.renameTo(to)) throw new IOException("rename"); } finally { x.disconnect(); part.delete(); }
  }
}
