package com.dogonloop.playerone;
import android.content.SharedPreferences;
/** Whose TV this is. The setup asks for all of it, it stays on this TV, and none of it is written in the code. */
final class Owner {
  static volatile String name = "", city = "", git = ""; static volatile double lat, lon;
  static void load(SharedPreferences p) { name = p.getString("ownerName", ""); city = p.getString("ownerCity", ""); git = p.getString("ownerGit", ""); try { lat = Double.parseDouble(p.getString("ownerLat", "0")); lon = Double.parseDouble(p.getString("ownerLon", "0")); } catch (NumberFormatException e) { city = ""; } }
  static void save(SharedPreferences p) { p.edit().putString("ownerName", name).putString("ownerCity", city).putString("ownerGit", git).putString("ownerLat", "" + lat).putString("ownerLon", "" + lon).apply(); }
  static boolean known() { return !name.isEmpty(); }
  /** "name|city|latitude|longitude|GitHub name", from an installer that has already asked. Only while nobody has set up this TV. */
  static boolean from(String s) { String[] x = s.split("\\|", -1); if (known() || x.length != 5 || clean(x[0]).isEmpty()) return false; try { lat = Double.parseDouble(x[2]); lon = Double.parseDouble(x[3]); city = x[1].trim(); } catch (NumberFormatException e) { city = ""; } name = clean(x[0]); git = x[4].matches("[A-Za-z0-9-]{1,39}") ? x[4] : ""; return true; }
  /** Letters of any language, numbers and what belongs in a name. */ static String letters(String s) { return s.replaceAll("[^\\p{L}\\p{M}\\p{N} '.-]", ""); }
  static String clean(String s) { s = letters(s).trim().replaceAll("\\s+", " "); return s.length() > 14 ? s.substring(0, 14).trim() : s; }
}
