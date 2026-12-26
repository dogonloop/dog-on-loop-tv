package com.dogonloop.phone;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import org.json.*;
/** New versions of this app and of the TV app. It asks GitHub a few times a day, also while the app is closed, and says so once in a notification. */
final class Fresh {
  private static SharedPreferences p(Context c) { return c.getSharedPreferences("app", 0); } private static volatile long looked; private static volatile JSONObject news;
  private static JSONObject news(Context c) { JSONObject o = news; if (o == null) try { news = o = new JSONObject(p(c).getString("fresh", "{}")); } catch (JSONException e) { news = o = new JSONObject(); } return o; }
  static int mine(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return Integer.MAX_VALUE; } }
  /** GitHub has a newer version of this app. */ static boolean app(Context c) { JSONObject x = news(c).optJSONObject("phone"); return x != null && x.optInt("code") > mine(c); }
  /** The name of a newer version for the TV, or nothing. A TV that doesn't say its number has 3.2 or older. */ static String tv(Context c) { try { JSONObject h = new JSONObject(c.getSharedPreferences("tv", 0).getString("hub", "{}")), n = news(c); return h.length() > 0 && n.optInt("code") > h.optInt("ver", 5) ? n.optString("name") : ""; } catch (JSONException e) { return ""; } }

  static void plan(Context c) { try { ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(new JobInfo.Builder(42, new ComponentName(c, Daily.class)).setPeriodic(4 * 3_600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build()); } catch (RuntimeException e) { /* then only while the app is open */ } }
  /** While the app is open: every half hour. */ static void soon(Context c, Runnable then) { long t = SystemClock.elapsedRealtime(); if (looked > 0 && t - looked < 1_800_000) return; looked = t; new Thread(() -> { if (look(c)) new Handler(Looper.getMainLooper()).post(then); }, "Fresh").start(); }
  /** Not on the main thread. */
  static boolean look(Context c) { try { JSONObject o = new JSONObject(new String(load(place(c) + "version.json", 20_000), "UTF-8")); if (o.getInt("code") < 1) return false; news = o; p(c).edit().putString("fresh", o.toString()).apply(); return true; } catch (Exception e) { android.util.Log.i("Fresh", "no answer: " + e.getClass().getSimpleName()); return false; } }
  /** This app's newest version, checked against the number its makers wrote down for it. */
  static byte[] apk(Context c) throws Exception { JSONObject x = news(c).getJSONObject("phone"); byte[] b = load(place(c) + x.getString("apk"), 40_000_000); StringBuilder s = new StringBuilder(); for (byte q : java.security.MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", q)); if (!s.toString().equals(x.getString("sha256"))) throw new IOException("other file"); return b; }
  private static String place(Context c) throws IOException { try (InputStream i = c.getAssets().open("place.txt")) { return Finder.text(i, 500).trim(); } }
  private static byte[] load(String url, int most) throws IOException { HttpURLConnection x = (HttpURLConnection) new URL(url).openConnection(); x.setConnectTimeout(12_000); x.setReadTimeout(20_000); try { if (x.getResponseCode() != 200) throw new IOException("answer " + x.getResponseCode()); try (InputStream i = x.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[1 << 16]; for (int n; (n = i.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > most) throw new IOException("too long"); } return o.toByteArray(); } } finally { x.disconnect(); } }

  /** From the job, while nobody is looking at the app. */
  static void run(Context c) { if (!look(c)) return; boolean app = app(c); String tv = tv(c); JSONObject n = news(c); int code = n.optInt("code"); if (!app && tv.isEmpty() || p(c).getInt("freshTold", 0) >= code || Hold.seen) return; p(c).edit().putInt("freshTold", code).apply(); tell(c, n.optString("name"), app, !tv.isEmpty()); }
  static void tell(Context c, String name, boolean app, boolean tv) {
    NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); Notification.Builder b; if (Build.VERSION.SDK_INT >= 26) { m.createNotificationChannel(new NotificationChannel("news", "New versions", NotificationManager.IMPORTANCE_DEFAULT)); b = new Notification.Builder(c, "news"); } else b = new Notification.Builder(c);
    b.setSmallIcon(R.drawable.i_tv).setContentTitle("Dog on Loop " + name + " is here").setContentText(app && tv ? "An update for your TV and for this app" : tv ? "An update for your TV" : "An update for this app").setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c, 8, new Intent(c, Main.class).putExtra("tab", Main.REMOTE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); try { m.notify(77, b.build()); } catch (RuntimeException e) { /* not allowed */ }
  }
}
