package com.dogonloop.phone;
import android.content.Context;
import android.net.Uri;
import android.util.LruCache;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.JSONArray;
/** The ad blocker: which servers may not be reached, and which boxes on a page are hidden. Built from public filter lists by get-ads.py. */
final class Ads {
  private final Context c; private volatile byte[] all = new byte[0]; private volatile String[] parts = {}; private final LruCache<String, Boolean> known = new LruCache<>(2000); volatile boolean on = true; volatile int count;
  Ads(Context x) { c = x.getApplicationContext(); try { all = read("ads.bin"); parts = new String(read("paths.txt"), "UTF-8").split("\n"); } catch (IOException e) { /* then pages show their adverts */ } }
  private byte[] read(String n) throws IOException { try (InputStream in = c.getAssets().open(n)) { ByteArrayOutputStream o = new ByteArrayOutputStream(600_000); byte[] b = new byte[65536]; int k; while ((k = in.read(b)) > 0) o.write(b, 0, k); return o.toByteArray(); } }
  private boolean has(String h) {
    byte[] d; try { d = MessageDigest.getInstance("MD5").digest(h.getBytes("UTF-8")); } catch (Exception e) { return false; } byte[] a = all; int lo = 0, hi = a.length / 5 - 1;
    while (lo <= hi) { int m = (lo + hi) >>> 1, r = 0; for (int i = 0; i < 5 && r == 0; i++) r = (a[m * 5 + i] & 255) - (d[i] & 255); if (r == 0) return true; if (r < 0) lo = m + 1; else hi = m - 1; } return false;
  }
  /** An ad server, or a part of one. */
  boolean host(String s) { if (!on || s == null) return false; String h = s.toLowerCase(Locale.ROOT); Boolean k = known.get(h); if (k != null) return k; boolean r = false; for (String a = h; a.indexOf('.') > 0 && !r; a = a.substring(a.indexOf('.') + 1)) r = has(a); known.put(h, r); return r; }
  /** Whether a request from a page is for an advert. Films, pictures of films and subtitles always pass. */
  boolean bad(Uri u, boolean foreign) { if (!on) return false; if (host(u.getHost())) { count++; return true; } if (!foreign) return false; String s = u.toString(); if (s.length() > 1500 || s.matches("(?i).*\\.(m3u8|mpd|ts|m4s|mp4|webm|vtt|srt|ass|key)(\\?.*)?$")) return false; s = s.toLowerCase(Locale.ROOT); for (String p : parts) if (p.length() > 5 && s.contains(p)) { count++; return true; } return false; }
  /** The script that hides leftovers on every page. */
  String script() throws IOException { JSONArray names = new JSONArray(), fixed = new JSONArray(); for (String s : new String(read("hide.txt"), "UTF-8").split("\n")) (s.matches("[.#][\\w-]+") ? names : fixed).put(s); return new String(read("hide.js"), "UTF-8").replace("NAMES", names.toString()).replace("FIXED", fixed.toString()); }
  /** Extra rules for one site, as a script to run there. Takes a moment, so never call it on the screen's own thread. */
  String site(String host) {
    if (!on || host == null) return null; Set<String> want = new HashSet<>(); for (String a = host.toLowerCase(Locale.ROOT); a.indexOf('.') > 0; a = a.substring(a.indexOf('.') + 1)) want.add(a); StringBuilder b = new StringBuilder();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("sites.txt"), "UTF-8"), 65536)) { for (String l; (l = r.readLine()) != null; ) { int i = l.indexOf('\t'); if (i > 0 && want.contains(l.substring(0, i))) for (String s : l.substring(i + 1).split(",(?![^\\[]*\\])")) b.append(s).append("{display:none!important}\n"); } } catch (IOException e) { return null; }
    return b.length() == 0 ? null : "(function(){var s=document.createElement('style');s.textContent=" + org.json.JSONObject.quote(b.toString()) + ";(document.head||document.documentElement).appendChild(s)})()";
  }
}
