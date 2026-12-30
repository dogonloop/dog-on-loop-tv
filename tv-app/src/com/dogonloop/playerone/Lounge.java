package com.dogonloop.playerone;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
/**
 * The line to the YouTube app on this TV. It's the one that phones use when they work as YouTube's remote: YouTube tells what is playing and when an advert starts, and takes orders like "go to 1:32" or "skip".
 * How to talk to it was learned from pyytlounge and iSponsorBlockTV, both GPL-3.0. Nothing here needs Android, so it can be tried on a computer.
 */
final class Lounge {
  interface Ear { /** what is the name of the news, d what comes with it (never null). */ void on(String what, JSONObject d); }
  private static final String API = "https://www.youtube.com/api/lounge/"; private final String screen, device; private String token = "", sid = "", session = ""; private int sent; private volatile long last; private volatile HttpURLConnection line; private volatile boolean over;
  Lounge(String screen, String device) { this.screen = screen; this.device = device; }

  /** The number under Settings, "Link with TV code", becomes the lasting number of this YouTube. Null when the code is wrong or too old. */
  static String pair(String code) throws Exception { try { JSONObject o = new JSONObject(post(API + "pairing/get_screen", "pairing_code", code.replaceAll("\\D", ""))).optJSONObject("screen"); String s = o == null ? "" : o.optString("screenId"); return s.isEmpty() ? null : s; } catch (FileNotFoundException | JSONException e) { return null; } }

  /** Says hello. False when YouTube isn't open or doesn't know this number any more. */
  boolean open() throws Exception {
    JSONArray a = new JSONObject(post(API + "pairing/get_lounge_token_batch", "screen_ids", screen)).optJSONArray("screens"); if (a == null || a.length() == 0) return false; token = a.getJSONObject(0).optString("loungeToken"); if (token.isEmpty()) return false; a = new JSONObject(post(API + "pairing/get_screen_availability", "lounge_token", token)).optJSONArray("screens"); if (a == null || a.length() == 0 || !"online".equals(a.getJSONObject(0).optString("status"))) return false;
    String s = post(API + "bc/bind?RID=1&VER=8&CVER=1&auth_failure_option=send_error", "app", "web", "mdx-version", "3", "name", "Dog on Loop", "id", device, "device", "REMOTE_CONTROL", "capabilities", "que,dsdtr,atp,vsp", "magnaKey", "cloudPairedDevice", "ui", "false", "deviceContext", "user_agent=dunno&window_width_points=&window_height_points=&os_name=android&ms=", "theme", "cl", "loungeIdToken", token);
    sent = 1; read(new BufferedReader(new StringReader(s)), (w, d) -> { }); return !sid.isEmpty() && !session.isEmpty();
  }
  private String who() throws Exception { return "name=" + enc("Dog on Loop") + "&loungeIdToken=" + enc(token) + "&SID=" + enc(sid) + "&AID=" + last + "&gsessionid=" + enc(session) + "&device=REMOTE_CONTROL&app=youtube-desktop&VER=8&v=2"; }
  /** Stays here and passes on the news, until YouTube is closed or somebody calls close. */
  void listen(Ear e) throws Exception { HttpURLConnection c = (HttpURLConnection) new URL(API + "bc/bind?" + who() + "&RID=rpc&CI=0&TYPE=xmlhttp").openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(75_000); /* it says something at least twice a minute */ line = c; try { if (over || c.getResponseCode() != 200) return; read(new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"), 4096), e); } finally { line = null; c.disconnect(); } }
  /** News come as a number of letters, then that many letters of JSON. */
  private void read(BufferedReader r, Ear e) throws IOException {
    for (String l; !over && (l = r.readLine()) != null; ) { int n; try { n = Integer.parseInt(l.trim()); } catch (NumberFormatException x) { continue; } if (n <= 0 || n > 4_000_000) return; char[] b = new char[n]; int k = 0; for (int m; k < n && (m = r.read(b, k, n - k)) > 0; ) k += m; if (k < n) return;
      try { JSONArray a = new JSONArray(new String(b)); for (int i = 0; i < a.length(); i++) { JSONArray x = a.getJSONArray(i), y = x.getJSONArray(1); last = Math.max(last, x.getLong(0)); String w = y.optString(0); if (w.equals("c")) sid = y.optString(1); else if (w.equals("S")) session = y.optString(1); else { JSONObject d = y.optJSONObject(1); e.on(w, d == null ? new JSONObject() : d); } } } catch (JSONException x) { /* something new, not for us */ } }
  }
  /** An order, with what belongs to it as name, value, name, value. */
  synchronized boolean tell(String what, String... with) { try { String[] p = new String[6 + with.length]; p[0] = "count"; p[1] = "1"; p[2] = "ofs"; p[3] = "" + sent; p[4] = "req0__sc"; p[5] = what; for (int i = 0; i < with.length; i += 2) { p[6 + i] = "req0_" + with[i]; p[7 + i] = with[i + 1]; } sent++; post(API + "bc/bind?" + who() + "&RID=" + sent, p); return true; } catch (Exception e) { return false; } }
  void close() { over = true; HttpURLConnection c = line; if (c != null) c.disconnect(); }

  private static String enc(String s) throws UnsupportedEncodingException { return URLEncoder.encode(s, "UTF-8"); }
  private static String post(String url, String... p) throws Exception {
    StringBuilder b = new StringBuilder(); for (int i = 0; i < p.length; i += 2) b.append(i > 0 ? "&" : "").append(enc(p[i])).append('=').append(enc(p[i + 1])); HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(12_000); c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
    try { try (OutputStream o = c.getOutputStream()) { o.write(b.toString().getBytes("UTF-8")); } ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] x = new byte[8192]; try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(x)) > 0; ) o.write(x, 0, n); } return new String(o.toByteArray(), "UTF-8"); } finally { c.disconnect(); }
  }
}
