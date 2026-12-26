package com.dogonloop.playerone;
import java.io.*;
import java.net.*;
import org.json.JSONObject;
final class Net {
  interface Test<T> { boolean is(T t); }
  /** Takes out what fits. Android 6 can't do this by itself yet. */ static <T> boolean drop(java.util.Collection<T> c, Test<T> t) { boolean any = false; for (java.util.Iterator<T> i = c.iterator(); i.hasNext(); ) if (t.is(i.next())) { i.remove(); any = true; } return any; }
  static JSONObject json(String url) throws Exception { return new JSONObject(text(url)); }
  static String text(String url) throws Exception { return new String(bytes(url), "UTF-8"); }
  /** When something last came from the internet. */ static volatile long worked;
  static byte[] bytes(String url) throws Exception { HttpURLConnection c = open(url); try (InputStream in = c.getInputStream()) { byte[] b = all(in); if (!url.contains("//127.")) worked = android.os.SystemClock.elapsedRealtime(); return b; } finally { c.disconnect(); } }
  /** Also follows a redirect from https to another host, which Java does, and never waits forever. */
  static HttpURLConnection open(String url) throws Exception { HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(12000); return c; }
  static String post(String url, String body) throws Exception {
    HttpURLConnection c = open(url); c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("Accept", "application/json");
    try { try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes("UTF-8")); } try (InputStream in = c.getInputStream()) { return new String(all(in), "UTF-8"); } } finally { c.disconnect(); }
  }
  static byte[] all(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
    while ((n = in.read(b)) > 0) o.write(b, 0, n);
    return o.toByteArray();
  }
  /** This TV's address on the home network, or null. */
  static String localIp() {
    try {
      for (NetworkInterface n : java.util.Collections.list(NetworkInterface.getNetworkInterfaces()))
        for (InetAddress a : java.util.Collections.list(n.getInetAddresses()))
          if (a instanceof Inet4Address && a.isSiteLocalAddress() && !n.getName().startsWith("p2p")) return a.getHostAddress();
    } catch (Exception e) { /* no network yet */ }
    return null;
  }
}
