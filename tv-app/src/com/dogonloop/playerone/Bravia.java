package com.dogonloop.playerone;
import android.content.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
/** Sony's own network remote. After one PIN it can press any button in any app. */
final class Bravia {
  private static final String TV = "http://127.0.0.1/sony/"; private static final Map<String, String> KEYS = new HashMap<>();
  static {
    String[] k = {"Up", "AQAAAAEAAAB0", "Down", "AQAAAAEAAAB1", "Left", "AQAAAAEAAAA0", "Right", "AQAAAAEAAAAz", "OK", "AQAAAAEAAABl", "Home", "AQAAAAEAAABg", "Back", "AgAAAJcAAAAj", "VolUp", "AQAAAAEAAAAS", "VolDown", "AQAAAAEAAAAT", "Mute", "AQAAAAEAAAAU", "Play", "AgAAAJcAAAAa", "Pause", "AgAAAJcAAAAZ", "Rewind", "AgAAAJcAAAAb", "Forward", "AgAAAJcAAAAc", "Prev", "AgAAAJcAAAA8", "Next", "AgAAAJcAAAA9", "Options", "AgAAAJcAAAA2", "Input", "AQAAAAEAAAAl", "Off", "AQAAAAEAAAAv", "On", "AQAAAAEAAAAu", "PicOff", "AQAAAAEAAAA+", "Subtitles", "AgAAAJcAAAAo", "Blue", "AgAAAJcAAAAk", "Red", "AgAAAJcAAAAl", "Green", "AgAAAJcAAAAm", "Yellow", "AgAAAJcAAAAn"};
    for (int i = 0; i < k.length; i += 2) KEYS.put(k[i], "AAAA" + k[i + 1] + "Aw=="); for (int i = 0; i < 10; i++) KEYS.put("" + (i + 1) % 10, "AAAAAQAAAAEAAAA" + (char) ('A' + i) + "Aw==");
  }
  private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p1", 0); }
  static final boolean HERE = "Sony".equalsIgnoreCase(android.os.Build.MANUFACTURER);
  static boolean paired(Context c) { return prefs(c).getString("bravia", null) != null; }
  private static int post(Context c, String path, String body, String pin, String action) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(TV + path).openConnection(); h.setConnectTimeout(3000); h.setReadTimeout(5000); h.setDoOutput(true); h.setRequestProperty("Content-Type", action == null ? "application/json" : "text/xml; charset=UTF-8");
    String k = prefs(c).getString("bravia", null); if (k != null && pin == null) h.setRequestProperty("Cookie", k); if (pin != null) h.setRequestProperty("Authorization", "Basic " + android.util.Base64.encodeToString((":" + pin).getBytes("UTF-8"), android.util.Base64.NO_WRAP)); if (action != null) h.setRequestProperty("SOAPACTION", action);
    try {
      try (OutputStream o = h.getOutputStream()) { o.write(body.getBytes("UTF-8")); } int r = h.getResponseCode(); if (r == 200 && path.equals("accessControl")) for (Map.Entry<String, List<String>> e : h.getHeaderFields().entrySet()) if ("Set-Cookie".equalsIgnoreCase(e.getKey())) for (String v : e.getValue()) if (v.startsWith("auth=")) prefs(c).edit().putString("bravia", v.split(";")[0]).apply();
      try (InputStream in = r < 400 ? h.getInputStream() : h.getErrorStream()) { last = in == null ? "" : new String(Net.all(in), "UTF-8"); } return r;
    } finally { h.disconnect(); }
  }
  private static volatile String last = "";
  /** Without a PIN the TV shows one. With the right PIN it answers with a pass that is kept on this TV. */
  static boolean pair(Context c, String pin) throws Exception {
    String b = "{\"method\":\"actRegister\",\"id\":8,\"version\":\"1.0\",\"params\":[{\"clientid\":\"playerone:home\",\"nickname\":\"Phone remote\",\"level\":\"private\"},[{\"value\":\"yes\",\"function\":\"WOL\"}]]}"; return post(c, "accessControl", b, pin, null) == 200 && paired(c);
  }
  static void renew(Context c) { if (paired(c)) try { pair(c, null); } catch (Exception e) { /* the old pass may still work */ } }
  static boolean press(Context c, String key) {
    String v = KEYS.get(key); if (v == null || !paired(c)) return false;
    try {
      int r = post(c, "IRCC", "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:X_SendIRCC xmlns:u=\"urn:schemas-sony-com:service:IRCC:1\"><IRCCCode>" + v + "</IRCCCode></u:X_SendIRCC></s:Body></s:Envelope>", null, "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\"");
      if (r == 401 || r == 403) prefs(c).edit().remove("bravia").apply(); return r == 200;
    } catch (Exception e) { return false; }
  }
  /** Fills the text box that is open on the TV. */
  static boolean type(Context c, String s) { try { return post(c, "appControl", new JSONObject().put("method", "setTextForm").put("id", 9).put("version", "1.0").put("params", new JSONArray().put(s)).toString(), null, null) == 200 && !last.contains("\"error\""); } catch (Exception e) { return false; } }
}
