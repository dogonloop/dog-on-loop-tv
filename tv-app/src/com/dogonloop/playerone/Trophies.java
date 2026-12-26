package com.dogonloop.playerone;
import android.content.SharedPreferences;
import java.util.*;
/** Small achievements for things that really happened on this TV. */
final class Trophies {
  static final String[][] ALL = {{"start", "Player one", "Made this TV yours"}, {"sing", "Karaoke", "Opened live lyrics"}, {"doom", "Villain", "Played some DOOM"}, {"weeknd", "After hours", "The Weeknd after 10 pm"}, {"owl", "Night owl", "Still up after 1 am"}, {"streak", "On fire", "7-day GitHub streak"}, {"level", "Level 15", "1,500 contributions"}, {"focus", "Locked in", "Finished a focus round"}, {"walls", "Curator", "Picked 10 wallpapers"}, {"apps", "Explorer", "Opened 8 different apps"}, {"movie", "Lights down", "Started movie night"}, {"code", "Old school", "Up up down down\u2026"}};
  private final SharedPreferences p; private final ArrayDeque<String> queue = new ArrayDeque<>(); Trophies(SharedPreferences p) { this.p = p; }
  boolean has(String id) { return p.getBoolean("t_" + id, false); } int count() { int n = 0; for (String[] t : ALL) if (has(t[0])) n++; return n; }
  void win(String id) { if (has(id)) return; p.edit().putBoolean("t_" + id, true).apply(); for (String[] t : ALL) if (t[0].equals(id)) queue.add("\uD83C\uDFC6  Trophy unlocked  \u00B7  " + t[1]); }
  /** Counts different things, such as apps opened, and gives the trophy at the goal. */
  void seen(String set, String what, String id, int goal) { if (p.getInt("private", 0) == 1) return; Set<String> s = new HashSet<>(p.getStringSet("s_" + set, new HashSet<>())); if (s.add(what)) p.edit().putStringSet("s_" + set, s).apply(); if (s.size() >= goal) win(id); }
  String next() { return queue.poll(); }
}
