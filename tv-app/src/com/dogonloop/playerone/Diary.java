package com.dogonloop.playerone;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/** What was watched and heard on this TV, and for how long. A small database on the TV only; the owner's phone keeps a copy. */
final class Diary extends SQLiteOpenHelper {
  static final String APP = "app", VIDEO = "video", SONG = "song"; private static Diary me; static synchronized Diary get(Context c) { if (me == null) me = new Diary(c.getApplicationContext()); return me; }
  private final Context c; private final Handler h = new Handler(Looper.getMainLooper()); private final ExecutorService work = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Diary"); t.setPriority(2); return t; }); private static final int STEP = 10;
  private static final class Now { String name, part, pkg; long start; int secs, saved; long row = -1; } private final Map<String, Now> open = new HashMap<>();
  private Diary(Context c) { super(c, "diary.db", null, 1); this.c = c; setWriteAheadLoggingEnabled(true); }
  @Override public void onCreate(SQLiteDatabase d) { d.execSQL("CREATE TABLE seen(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT, name TEXT, part TEXT, pkg TEXT, start INTEGER, secs INTEGER)"); d.execSQL("CREATE INDEX seen_start ON seen(start)"); }
  @Override public void onUpgrade(SQLiteDatabase d, int a, int b) { }
  private boolean runs; void start() { if (!runs) { runs = true; h.postDelayed(beat, 4000); } }
  /** Every ten seconds: what is on right now? */
  private final Runnable beat = new Runnable() { @Override public void run() {
    h.postDelayed(this, STEP * 1000L); Hub u = Hub.get(c); if (!u.awake() || u.on(Hub.PRIVATE)) { stop(APP); stop(VIDEO); stop(SONG); return; } String[] film = Cinema.watching(); String front = HomeActivity.showing || Cinema.showing() ? null : Hub.front;
    if (front != null && !front.equals("?") && !front.startsWith("com.android")) add(APP, front, "", front); else stop(APP); if (film == null && front != null) film = MusicListener.film(front); if (film != null) add(VIDEO, film[0], film[1], film[2]); else stop(VIDEO); Music m = u.song; if (m != null && m.playing && m.title != null && !m.player.getPackageName().equals("com.google.android.youtube.tv")) add(SONG, m.title, m.artist == null ? "" : m.artist, m.player.getPackageName()); else stop(SONG);
  } };
  private void add(String kind, String name, String part, String pkg) { Now n = open.get(kind); if (n != null && (!n.name.equals(name) || !n.part.equals(part))) { stop(kind); n = null; } if (n == null) { n = new Now(); n.name = name; n.part = part; n.pkg = pkg; n.start = System.currentTimeMillis(); open.put(kind, n); } n.secs += STEP; if (n.secs - n.saved >= 60 || n.saved == 0 && n.secs >= 30) save(kind, n); }
  private void stop(String kind) { Now n = open.remove(kind); if (n != null && n.secs >= 30 && n.secs > n.saved) save(kind, n); }
  private void save(String kind, Now n) { int secs = n.saved = n.secs; work.execute(() -> { try { ContentValues v = new ContentValues(); v.put("secs", secs); if (n.row < 0) { v.put("kind", kind); v.put("name", n.name); v.put("part", n.part); v.put("pkg", n.pkg); v.put("start", n.start); n.row = getWritableDatabase().insert("seen", null, v); } else getWritableDatabase().update("seen", v, "id=" + n.row, null); } catch (SQLiteException e) { android.util.Log.w("Diary", e); } }); }

  // ---- reading
  static final class Top { String name, part, pkg; int secs, times; } /** One year, ready to show. */ static final class Year { int year, hours, minutes, days, songs, shows; long first; final List<Top> apps = new ArrayList<>(), videos = new ArrayList<>(), music = new ArrayList<>(), artists = new ArrayList<>(); final int[] clock = new int[24], months = new int[12]; String best = ""; int bestSecs; }
  interface Got<T> { void on(T t); }
  void year(int y, Got<Year> g) { work.execute(() -> { Year r = new Year(); try { r = read(y); } catch (RuntimeException e) { android.util.Log.w("Diary", e); } Year x = r; h.post(() -> g.on(x)); }); }
  private Year read(int y) {
    Year r = new Year(); r.year = y; Calendar k = Calendar.getInstance(); k.clear(); k.set(y, 0, 1); long a = k.getTimeInMillis(); k.set(y + 1, 0, 1); long b = k.getTimeInMillis(); SQLiteDatabase d = getReadableDatabase(); String in = " start>=" + a + " AND start<" + b + " "; Map<String, Integer> day = new HashMap<>(); Set<String> days = new HashSet<>(); int sum = 0;
    try (Cursor q = d.rawQuery("SELECT kind,start,secs FROM seen WHERE" + in + "ORDER BY start", null)) { while (q.moveToNext()) { long s = q.getLong(1); int n = q.getInt(2); if (r.first == 0) r.first = s; k.setTimeInMillis(s); String t = k.get(Calendar.MONTH) + "/" + k.get(Calendar.DAY_OF_MONTH); days.add(t); boolean own = q.getString(0).equals(VIDEO); if (q.getString(0).equals(SONG)) continue; /* a video inside an app is already counted with the app */ if (own) { r.shows++; continue; } sum += n; r.clock[k.get(Calendar.HOUR_OF_DAY)] += n; r.months[k.get(Calendar.MONTH)] += n; Integer o = day.get(t); day.put(t, (o == null ? 0 : o) + n); } }
    try (Cursor q = d.rawQuery("SELECT start,secs FROM seen WHERE" + in + "AND kind='video' AND pkg='" + c.getPackageName() + "'", null)) { while (q.moveToNext()) { int n = q.getInt(1); k.setTimeInMillis(q.getLong(0)); sum += n; r.clock[k.get(Calendar.HOUR_OF_DAY)] += n; r.months[k.get(Calendar.MONTH)] += n; String t = k.get(Calendar.MONTH) + "/" + k.get(Calendar.DAY_OF_MONTH); Integer o = day.get(t); day.put(t, (o == null ? 0 : o) + n); } }
    for (Map.Entry<String, Integer> e : day.entrySet()) if (e.getValue() > r.bestSecs) { r.bestSecs = e.getValue(); String[] x = e.getKey().split("/"); k.set(y, Integer.parseInt(x[0]), Integer.parseInt(x[1])); r.best = new java.text.SimpleDateFormat("d MMMM", Locale.US).format(k.getTime()); }
    r.hours = sum / 3600; r.minutes = sum / 60 % 60; r.days = days.size(); top(d, r.apps, "name,'' part,pkg", "name", in + "AND kind='app'"); top(d, r.videos, "name,'' part,pkg", "name", in + "AND kind='video'"); top(d, r.music, "name,part,pkg", "name,part", in + "AND kind='song'"); top(d, r.artists, "part name,'' part,pkg", "part", in + "AND kind='song' AND part<>''"); try (Cursor q = d.rawQuery("SELECT COUNT(DISTINCT name||part) FROM seen WHERE" + in + "AND kind='song'", null)) { if (q.moveToFirst()) r.songs = q.getInt(0); } return r;
  }
  private static void top(SQLiteDatabase d, List<Top> l, String cols, String by, String where) { try (Cursor q = d.rawQuery("SELECT " + cols + ",SUM(secs) s,COUNT(*) FROM seen WHERE" + where + " GROUP BY " + by + " ORDER BY s DESC LIMIT 5", null)) { while (q.moveToNext()) { Top t = new Top(); t.name = q.getString(0); t.part = q.getString(1); t.pkg = q.getString(2); t.secs = q.getInt(3); t.times = q.getInt(4); l.add(t); } } }
  /** The latest things, newest first: name, part, package, start, seconds. */
  void last(int n, Got<List<String[]>> g) { work.execute(() -> { List<String[]> l = new ArrayList<>(); try (Cursor q = getReadableDatabase().rawQuery("SELECT name,part,pkg,start,secs,kind FROM seen WHERE kind<>'app' ORDER BY start DESC LIMIT " + n, null)) { while (q.moveToNext()) l.add(new String[]{q.getString(0), q.getString(1), q.getString(2), q.getString(3), q.getString(4), q.getString(5)}); } catch (RuntimeException e) { /* nothing yet */ } h.post(() -> g.on(l)); }); }
  /** Null removes everything. */
  void remove(String name, String part, Runnable then) { if (name == null) open.clear(); else for (Iterator<Now> i = open.values().iterator(); i.hasNext(); ) { Now n = i.next(); if (n.name.equals(name) && n.part.equals(part)) i.remove(); } work.execute(() -> { try { if (name == null) getWritableDatabase().delete("seen", null, null); else getWritableDatabase().delete("seen", "name=? AND part=?", new String[]{name, part}); } catch (SQLiteException e) { /* it stays */ } h.post(then); }); }

  // ---- the copy on the phone
  /** Everything after this row, for the phone. */
  String after(long id) throws Exception { return work.submit(() -> { JSONArray a = new JSONArray(); try (Cursor q = getReadableDatabase().rawQuery("SELECT id,kind,name,part,pkg,start,secs FROM seen WHERE id>" + id + " AND start<" + (System.currentTimeMillis() - 6 * 3_600_000L) + " ORDER BY id LIMIT 4000", null)) { while (q.moveToNext()) a.put(new JSONArray().put(q.getLong(0)).put(q.getString(1)).put(q.getString(2)).put(q.getString(3)).put(q.getString(4)).put(q.getLong(5)).put(q.getInt(6))); } long n = 0; try (Cursor q = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM seen", null)) { if (q.moveToFirst()) n = q.getLong(0); } return new JSONObject().put("rows", a).put("count", n).put("born", born()).toString(); }).get(8, TimeUnit.SECONDS); }
  private String born() { SharedPreferences p = c.getSharedPreferences("p1", 0); String s = p.getString("diaryBorn", null); if (s == null) p.edit().putString("diaryBorn", s = Long.toHexString(System.nanoTime() ^ System.currentTimeMillis())).apply(); return s; }
  /** Puts the phone's copy back, after the TV was reset. What is already there is not doubled. */
  String back(String json) throws Exception { return work.submit(() -> { JSONArray a = new JSONArray(json); SQLiteDatabase d = getWritableDatabase(); int n = 0; d.beginTransaction(); try { for (int i = 0; i < a.length(); i++) { JSONArray x = a.getJSONArray(i); try (Cursor q = d.rawQuery("SELECT 1 FROM seen WHERE start=? AND kind=?", new String[]{"" + x.getLong(5), x.getString(1)})) { if (q.moveToFirst()) continue; } ContentValues v = new ContentValues(); v.put("kind", x.getString(1)); v.put("name", x.getString(2)); v.put("part", x.getString(3)); v.put("pkg", x.getString(4)); v.put("start", x.getLong(5)); v.put("secs", x.getInt(6)); d.insert("seen", null, v); n++; } d.setTransactionSuccessful(); } finally { d.endTransaction(); } return "" + n; }).get(20, TimeUnit.SECONDS); }
}
