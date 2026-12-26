package com.dogonloop.playerone;
import android.content.Context;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;
/** The next days from the phone's calendar. They stay on this TV, so the card is right even when the phone is away. */
final class Day {
  static final class Item { String name; long from, to; boolean all; int color; } private static volatile List<Item> list; private static File file(Context c) { return new File(c.getFilesDir(), "day.json"); }
  static String put(Context c, String json) { try { List<Item> l = read(json); try (OutputStream o = new FileOutputStream(file(c))) { o.write(json.getBytes("UTF-8")); } list = l; Hub.get(c).ui.post(Hub.get(c).changed); return "ok"; } catch (Exception e) { return "no"; } }
  private static List<Item> read(String s) throws JSONException { List<Item> l = new ArrayList<>(); JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Item t = new Item(); t.name = o.getString("n"); t.from = o.getLong("a"); t.to = o.getLong("b"); t.all = o.optBoolean("d"); t.color = o.optInt("c", 0xFFF2B45A) | 0xFF000000; l.add(t); } Collections.sort(l, (x, y) -> Long.compare(x.from, y.from)); return l; }
  private static List<Item> all(Context c) { List<Item> l = list; if (l == null) { l = new ArrayList<>(); try (InputStream in = new FileInputStream(file(c))) { l = read(new String(Net.all(in), "UTF-8")); } catch (Exception e) { /* no calendar yet */ } list = l; } return l; }
  /** What is still to come today, or tomorrow when today is done. */
  static List<Item> next(Context c, String[] head) {
    long now = System.currentTimeMillis(); Calendar k = Calendar.getInstance(); k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0); long day = k.getTimeInMillis(); for (int d = 0; d < 2; d++) { k.setTimeInMillis(day); k.add(Calendar.DAY_OF_MONTH, d); long a = k.getTimeInMillis(); k.add(Calendar.DAY_OF_MONTH, 1); long b = k.getTimeInMillis(); List<Item> l = new ArrayList<>(); for (Item i : all(c)) if (i.from < b && i.to > a && i.to > now && (i.from >= a || d == 0)) l.add(i); if (!l.isEmpty()) { head[0] = d == 0 ? "Today" : "Tomorrow"; return l; } } return new ArrayList<>();
  }
  static String time(Item i) { if (i.all) return "All day"; long n = System.currentTimeMillis(), m = (i.from - n + 59_999) / 60_000; return i.from <= n ? "Now" : m < 60 ? "In " + m + " min" : new SimpleDateFormat("h:mm a", Locale.US).format(new Date(i.from)); }
}
