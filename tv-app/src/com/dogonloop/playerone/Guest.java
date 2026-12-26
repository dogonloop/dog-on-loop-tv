package com.dogonloop.playerone;
import org.json.*;
/** The home Wi-Fi as a code: a visitor points the camera at the TV and is connected. The password was typed once on the owner's phone and stays on this TV. */
final class Guest extends Part {
  private String name = "", pass = ""; Guest(Ui u) { super(u); }
  static String keep(Hub h, String name, String pass) { if (name.isEmpty()) { h.prefs.edit().remove("wifiName").remove("wifiPass").apply(); return "ok"; } if (name.trim().isEmpty() || name.length() > 32 || pass.length() > 63 || !pass.isEmpty() && pass.length() < 8) return "A Wi-Fi password has 8 to 63 letters"; if (code(name, pass).getBytes(java.nio.charset.StandardCharsets.UTF_8).length > Qr.MOST) return "That name and password are too long for the code"; h.prefs.edit().putString("wifiName", name.trim()).putString("wifiPass", pass).apply(); return "ok"; }
  static boolean has(Hub h) { return !h.prefs.getString("wifiName", "").isEmpty(); }
  private static String safe(String s) { return s.replaceAll("([\\\\;,:\"])", "\\\\$1"); }
  private static String code(String n, String p) { return "WIFI:T:" + (p.isEmpty() ? "nopass" : "WPA") + ";S:" + safe(n) + ";" + (p.isEmpty() ? "" : "P:" + safe(p) + ";") + ";"; }
  @Override void open() { name = u.hub.prefs.getString("wifiName", ""); pass = u.hub.prefs.getString("wifiPass", ""); if (name.isEmpty()) { u.say("On your phone: Tools, then Guest Wi-Fi"); return; } super.open(); u.sounds.drop(); }
  @Override void paint(Layers l, float dt, float a) {
    if (name.isEmpty()) return; l.push(0, (1 - a) * 40 * d, .95f + .05f * a, 480 * d, 270 * d, a); u.glass(l, 150, 95, 660, 350, 34, 0x8C0E1118, 1); u.box(l, 184, 129, 282, 282, 22, -1, 1); Layers.Tex q = u.qr(l, code(name, pass)); l.pic(q, 189 * d, 134 * d, 272 * d, 272 * d, 0, -1, 1);
    u.text(l, "Welcome", 34, Type.bold, 500, 196, -1, 1); l.para("Point your phone's camera at the code and you're on the Wi-Fi.", 16, Type.regular, 500 * d, 212 * d, 270 * d, 3, Ui.SUB, 1, false); u.text(l, "Wi-Fi", 13, Type.medium, 500, 314, u.accent, 1); u.text(l, name, 22, Type.bold, 500, 341, -1, 1, Layers.LEFT, 280); u.text(l, "Back closes this", 13, Type.regular, 500, 396, Ui.SUB, 1); l.pop();
  }
  @Override void key(int k, int n) { if (n == 0 && (k == Ui.BACK || k == Ui.OK)) close(); }
}
