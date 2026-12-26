package com.dogonloop.playerone;
import java.net.*;
import java.util.*;
import java.util.regex.*;
/** Public GitHub activity: 100 contributions is one level. */
final class GitView {
  static final class Stats {
    int total, streak; boolean today; int[] levels;
    @Override public String toString() { StringBuilder q = new StringBuilder(total + "," + streak + "," + (today ? 1 : 0)); for (int v : levels) q.append(',').append(v); return q.toString(); }
    static Stats from(String was) { String[] x = was.split(","); Stats o = new Stats(); o.total = Integer.parseInt(x[0]); o.streak = Integer.parseInt(x[1]); o.today = x[2].equals("1"); o.levels = new int[x.length - 3]; for (int i = 3; i < x.length; i++) o.levels[i - 3] = Integer.parseInt(x[i]); return o; }
  }
  static Stats load(String user) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL("https://github.com/users/" + user + "/contributions").openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(12000);
    String h; try { h = new String(Net.all(c.getInputStream()), "UTF-8"); } finally { c.disconnect(); }
    TreeMap<String, Integer> days = new TreeMap<>(); Matcher m = Pattern.compile("data-date=\"([\\d-]+)\"[^>]*?data-level=\"(\\d)\"").matcher(h);
    while (m.find()) days.put(m.group(1), Integer.parseInt(m.group(2)));
    Matcher t = Pattern.compile("([\\d,]+)\\s+contributions?\\s+in the last year").matcher(h);
    if (days.isEmpty() || !t.find()) throw new Exception("GitHub page changed");
    Stats s = new Stats(); s.total = Integer.parseInt(t.group(1).replace(",", "")); List<Integer> l = new ArrayList<>(days.values()); int n = l.size();
    s.today = l.get(n - 1) > 0; for (int i = s.today ? n - 1 : n - 2; i >= 0 && l.get(i) > 0; i--) s.streak++;
    String[] e = days.lastKey().split("-"); Calendar k = Calendar.getInstance(); k.set(Integer.parseInt(e[0]), Integer.parseInt(e[1]) - 1, Integer.parseInt(e[2]));
    int want = Math.min(n, 17 * 7 + k.get(Calendar.DAY_OF_WEEK)); s.levels = new int[want]; for (int i = 0; i < want; i++) s.levels[i] = l.get(n - want + i);
    return s;
  }
}
