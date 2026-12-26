package com.dogonloop.phone;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.io.*;
import java.util.*;
import org.json.*;
/** Small things that go between phone and TV now and then: the calendar to the TV, and a copy of the TV's diary to the phone. */
public class Daily extends JobService {
  @Override public boolean onStartJob(JobParameters p) { new Thread(() -> { try { if (p.getJobId() == 42) Fresh.run(this); else sync(this, true); } finally { jobFinished(p, false); } }).start(); return true; } @Override public boolean onStopJob(JobParameters p) { return false; }
  static boolean may(Context c) { return c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED; } private static SharedPreferences p(Context c) { return c.getSharedPreferences("app", 0); }
  static void plan(Context c) { try { ((JobScheduler) c.getSystemService(JOB_SCHEDULER_SERVICE)).schedule(new JobInfo.Builder(41, new ComponentName(c, Daily.class)).setPeriodic(3 * 3_600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(false).build()); } catch (RuntimeException e) { /* then only while the app is open */ } }
  private static long last; /** Not on the main thread. */
  static synchronized void sync(Context c, boolean now) { long t = android.os.SystemClock.elapsedRealtime(); if (!now && last > 0 && t - last < 10 * 60_000) return; last = t; try { calendar(c, false); } catch (Exception e) { /* later */ } try { diary(c); } catch (Exception e) { /* later */ } }
  static void calendar(Context c, boolean off) throws Exception { SharedPreferences p = p(c); String s = off || !p.getBoolean("calendar", false) || !may(c) ? "[]" : read(c); if (s.equals("[]") && s.equals(p.getString("calendarWas", "[]"))) return; if (Tv.quick(c, "/day", s.getBytes("UTF-8")).equals("ok")) p.edit().putString("calendarWas", s.equals("[]") ? s : "sent").apply(); }
  private static String read(Context c) throws JSONException {
    Calendar k = Calendar.getInstance(); k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0); long a = k.getTimeInMillis(); Uri.Builder u = CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(u, a - 86_400_000L); ContentUris.appendId(u, a + 9 * 86_400_000L); JSONArray l = new JSONArray(); Set<String> had = new HashSet<>();
    try (Cursor q = c.getContentResolver().query(u.build(), new String[]{"title", "begin", "end", "allDay", "displayColor", "selfAttendeeStatus"}, "visible=1", null, "begin ASC")) { if (q == null) throw new JSONException("no calendar right now"); while (q.moveToNext() && l.length() < 60) { if (q.getInt(5) == 2) continue; String n = q.getString(0); if (n == null || n.trim().isEmpty()) continue; long f = q.getLong(1), t = q.getLong(2); boolean all = q.getInt(3) == 1; if (all) { TimeZone z = TimeZone.getDefault(); f -= z.getOffset(f); t -= z.getOffset(t); } if (t < a || !had.add(n + f)) continue; l.put(new JSONObject().put("n", n.length() > 80 ? n.substring(0, 80) : n).put("a", f).put("b", t).put("d", all).put("c", q.getInt(4))); } } return l.toString();
  }
  // ---- the copy of the TV's diary
  static File file(Context c) { return new File(c.getFilesDir(), "diary.jsonl"); }
  private static void diary(Context c) throws Exception {
    SharedPreferences p = p(c); for (int i = 0; i < 20; i++) { JSONObject o = new JSONObject(Tv.quick(c, "/diary?after=" + p.getLong("diaryAfter", 0), new byte[0])); String born = o.getString("born"), was = p.getString("diaryBorn", ""); if (!was.isEmpty() && !was.equals(born)) { p.edit().putBoolean("diaryOther", true).putString("diaryBorn", born).putLong("diaryAfter", 0).apply(); back(c); return; } JSONArray a = o.getJSONArray("rows"); if (a.length() > 0) try (OutputStream w = new FileOutputStream(file(c), true)) { long id = 0; for (int k = 0; k < a.length(); k++) { w.write((a.getJSONArray(k).toString() + "\n").getBytes("UTF-8")); id = Math.max(id, a.getJSONArray(k).getLong(0)); } p.edit().putLong("diaryAfter", id).apply(); } if (was.isEmpty()) p.edit().putString("diaryBorn", born).apply(); if (a.length() < 4000) return; }
  }
  /** The TV was reset: its history comes back from this phone. What it already has is not doubled there. */
  private static void back(Context c) throws Exception { File f = file(c); if (!f.exists()) return; JSONArray a = new JSONArray(); long top = 0; try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) { a.put(new JSONArray(l)); if (a.length() == 3000) { Tv.quick(c, "/diary", a.toString().getBytes("UTF-8")); a = new JSONArray(); } } } if (a.length() > 0) Tv.quick(c, "/diary", a.toString().getBytes("UTF-8")); }
}
