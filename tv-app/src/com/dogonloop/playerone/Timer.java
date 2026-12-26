package com.dogonloop.playerone;
import android.widget.Toast;
import org.json.*;
/** One timer for the whole TV. It is large on the focus screen, small at the top of the home screen, and it rings over any app. */
final class Timer {
  static final int[] MINUTES = {1, 3, 5, 10, 15, 20, 25, 30, 45, 60, 90, 120}; private final Hub h; private long end, left; long all; private final Runnable ring = this::ring;
  Timer(Hub h) { this.h = h; long e = h.prefs.getLong("timerEnd", 0); if (e > System.currentTimeMillis()) { end = e; all = Math.max(h.prefs.getLong("timerAll", 0), e - System.currentTimeMillis()); h.ui.postDelayed(ring, e - System.currentTimeMillis()); } }
  boolean on() { return all > 0; } boolean runs() { return end > 0; } /** What is left, in milliseconds. */ long now() { return end > 0 ? Math.max(0, end - System.currentTimeMillis()) : left; }
  String clock() { long s = (now() + 999) / 1000; return s >= 3600 ? s / 3600 + String.format(java.util.Locale.ROOT, ":%02d:%02d", s / 60 % 60, s % 60) : s / 60 + String.format(java.util.Locale.ROOT, ":%02d", s % 60); }
  void start(long ms) { all = Math.max(1000, Math.min(24 * 3_600_000L, ms)); left = 0; end = System.currentTimeMillis() + all; keep(); }
  void pause() { if (!on()) return; if (end > 0) { left = now(); end = 0; } else { end = System.currentTimeMillis() + left; left = 0; } keep(); }
  void stop() { all = end = left = 0; keep(); }
  private void keep() { h.ui.removeCallbacks(ring); if (end > 0) h.ui.postDelayed(ring, now()); h.prefs.edit().putLong("timerEnd", end).putLong("timerAll", all).apply(); h.ui.post(h.changed); }
  private void ring() { if (end == 0) return; long over = System.currentTimeMillis() - end; if (over < -400) { h.ui.postDelayed(ring, -over); return; } String n = name(all); stop(); Ui a = HomeActivity.ui(); if (a != null) a.sounds.ring(); if (HomeActivity.showing && a != null) a.island.say("Time's up  \u00B7  " + n, 15_000); else for (int i = 0; i < 2; i++) h.ui.postDelayed(() -> Toast.makeText(h.c, "Time's up  \u00B7  " + n, Toast.LENGTH_LONG).show(), i * 3600L); }
  static String name(long ms) { long m = Math.round(ms / 60_000.0); return ms < 60_000 ? ms / 1000 + " seconds" : m == 1 ? "1 minute" : m % 60 == 0 ? m / 60 + (m == 60 ? " hour" : " hours") : m + " minutes"; }
  /** "15", "15 minutes", "1 hour 30 minutes", "90 seconds". 0 when it isn't a time. */
  static long read(String s) {
    s = s.toLowerCase(java.util.Locale.ROOT).replaceAll("\\ban? hour and a half\\b", "90 minutes").replaceAll("\\bhalf an hour\\b", "30 minutes").replaceAll("\\ban? (?=hour|minute)", "1 "); String[] w = {"one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "fifteen", "twenty", "twenty five", "thirty", "forty five", "sixty"}; int[] v = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 15, 20, 25, 30, 45, 60}; for (int i = w.length - 1; i >= 0; i--) s = s.replaceAll("\\b" + w[i] + "\\b", "" + v[i]);
    long t = 0; java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)\\s*(h\\w*|s\\w*|m\\w*)?").matcher(s); while (m.find()) { long n = Long.parseLong(m.group(1).length() > 5 ? "0" : m.group(1)); String u = m.group(2); t += n * (u == null || u.startsWith("m") ? 60_000 : u.startsWith("h") ? 3_600_000 : 1000); } return t;
  }
  JSONObject state() throws JSONException { return new JSONObject().put("end", end).put("left", left).put("all", all); }
}
