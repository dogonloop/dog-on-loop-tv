package com.dogonloop.playerone;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.util.Log;
import android.widget.Toast;
import java.security.*;
import java.util.*;
import org.json.*;
/**
 * YouTube with fewer interruptions. While the YouTube app is on the screen, this listens to it through Lounge: parts in which somebody advertises something are jumped over,
 * YouTube's own adverts are muted, and skipped as soon as YouTube allows it. It presses the same buttons a person would, and changes nothing in the YouTube app.
 * Which parts are advertising is known by SponsorBlock, a list that viewers keep together (sponsor.ajay.app, CC BY-NC-SA 4.0). It's asked for with four letters of a scrambled number, so it doesn't learn which video it is.
 */
final class Tube {
  static final String APP = "com.google.android.youtube.tv"; private static final Handler h = new Handler(Looper.getMainLooper()); private static Thread run; private static volatile Lounge line; private static volatile boolean want, quiet; private static boolean runs; private static long quietAt;
  /** What is playing, and where it was at that moment. */ private static volatile String vid = "", name = ""; private static volatile long keptAt; private static volatile double at, len; private static volatile long when; private static volatile boolean plays; private static volatile List<double[]> parts = new ArrayList<>(); private static final Set<String> done = Collections.synchronizedSet(new HashSet<>()); /** An advert of YouTube's own is on; when its button may be pressed next, or 0 when it has none. */ private static volatile boolean ad; private static volatile long skipAt; private static String aim = ""; private static double aimAt;

  static boolean known(Context c) { return !Hub.get(c).prefs.getString("tube", "").isEmpty(); }
  /** Main thread, once. */ static void start(Context x) { Context c = x.getApplicationContext(); if (runs) return; runs = true; Hub b = Hub.get(c); if (b.prefs.getBoolean("tubeQuiet", false)) { b.prefs.edit().remove("tubeQuiet").apply(); if (Tap.before < 0 && b.prefs.getInt("silentFrom", 0) == 0) b.muteNow(false); } h.postDelayed(() -> beat(c), 5000); h.post(() -> watch(c)); }
  /** Is YouTube in front? Then the line is opened, and closed again afterwards. */
  private static void beat(Context c) { h.postDelayed(() -> beat(c), 4000); Hub b = Hub.get(c); boolean w = known(c) && b.awake() && !HomeActivity.showing && !Cinema.showing() && (APP.equals(Hub.front) || MusicListener.film(APP) != null); want = w; if (!w) { if (line != null) { Lounge l = line; new Thread(l::close).start(); } hush(c, false); return; } if (run == null || !run.isAlive()) { run = new Thread(() -> listen(c), "Tube"); run.start(); } }
  private static void listen(Context c) {
    int wrong = 0; while (want) { try { Lounge l = new Lounge(Hub.get(c).prefs.getString("tube", ""), device(c)); if (l.open()) { wrong = 0; line = l; Log.i("Tube", "listening"); l.listen((w, d) -> news(c, l, w, d)); } else wrong++; } catch (Exception e) { wrong++; Log.i("Tube", "" + e); } finally { line = null; plays = ad = false; h.post(() -> hush(c, false)); } SystemClock.sleep(want ? Math.min(30_000, 1500L << Math.min(4, wrong)) : 0); }
  }
  private static String device(Context c) { SharedPreferences p = Hub.get(c).prefs; String s = p.getString("tubeMe", ""); if (s.isEmpty()) p.edit().putString("tubeMe", s = "dol-" + digits(16)).apply(); return s; }
  private static String digits(int n) { SecureRandom r = new SecureRandom(); StringBuilder b = new StringBuilder(); for (int i = 0; i < n; i++) b.append(r.nextInt(10)); return b.toString(); }

  private static void news(Context c, Lounge l, String w, JSONObject d) {
    if (Log.isLoggable("Tube", Log.DEBUG)) Log.i("Tube", w + " " + d); Hub b = Hub.get(c); switch (w) {
      case "nowPlaying": case "onStateChange": {
        String v = d.optString("videoId", w.equals("nowPlaying") ? "" : vid), st = d.optString("state"); if (!v.equals(vid)) { keep(c); plays = false; vid = v; name = ""; parts = new ArrayList<>(); done.clear(); at = len = 0; if (!v.isEmpty()) new Thread(() -> { if (b.on(Hub.SPONSOR)) parts(v); if (!b.on(Hub.PRIVATE)) name(v); }).start(); }
        if (st.equals("1081")) { advert(c, l, null); break; } /* what comes with it are the place and the length of the advert */ if (!st.isEmpty()) { plays = st.equals("1"); ad = false; h.post(() -> { h.removeCallbacks(over); hush(c, false); }); } if (d.has("currentTime")) { at = d.optDouble("currentTime", 0); when = SystemClock.elapsedRealtime(); } if (d.optDouble("duration", 0) > 0) len = d.optDouble("duration");
        if (plays && vid.equals(aim) && aimAt > 0 && len >= 240) { double t = aimAt; aim = ""; if (at < t - 5) l.tell("seekTo", "newTime", "" + t); } keep(c); break; }
      case "adPlaying": advert(c, l, d); break;
      case "onAdStateChange": { String x = d.optString("adState"); boolean end = x.equals("0") || x.equals("1082"); if (!end || d.optString("isSkipEnabled").equals("true")) advert(c, l, d); else if (ad) h.post(() -> { h.removeCallbacks(over); h.postDelayed(over, 2500); }); break; } /* often the next one follows at once, so the sound waits a moment */
      default:
    }
  }
  /** An advert is on. d says whether it has a button, when YouTube tells. It's silent until it's over or skipped. */
  private static void advert(Context c, Lounge l, JSONObject d) { ctx = c; long t = SystemClock.elapsedRealtime(); boolean first = !ad; ad = true; plays = false; if (first) skipAt = 0; if (!Hub.get(c).on(Hub.ADS)) return; if (d != null) { if (d.optString("isSkipEnabled").equals("true")) { l.tell("skipAd"); skipAt = t + 1500; } else skipAt = d.optString("isSkippable").equals("true") ? t + 5200 : 0; } h.post(() -> { h.removeCallbacks(over); if (ad) hush(c, true); }); }
  private static Context ctx; private static final Runnable over = () -> { ad = false; if (ctx != null) hush(ctx, false); };
  /** Asks which parts of this video are advertising. */
  private static void parts(String v) { try { StringBuilder s = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(v.getBytes("UTF-8"))) s.append(String.format("%02x", x)); JSONArray a = new JSONArray(Net.text("https://sponsor.ajay.app/api/skipSegments/" + s.substring(0, 4) + "?categories=" + Uri.encode("[\"sponsor\",\"selfpromo\",\"interaction\"]"))); List<double[]> l = new ArrayList<>(); for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optString("videoID").equals(v)) { JSONArray g = a.getJSONObject(i).getJSONArray("segments"); for (int k = 0; k < g.length(); k++) { JSONObject o = g.getJSONObject(k); JSONArray t = o.getJSONArray("segment"); if (o.optString("actionType", "skip").equals("skip") && t.getDouble(1) - t.getDouble(0) > 1) l.add(new double[]{t.getDouble(0), t.getDouble(1)}); } } Collections.sort(l, (x, y) -> Double.compare(x[0], y[0])); if (v.equals(vid)) parts = l; } catch (Exception e) { /* nobody has marked anything in it */ } }
  /** Four times a second: has one of those parts begun? */
  private static void watch(Context c) {
    h.postDelayed(() -> watch(c), 250); Lounge l = line; if (l != null && ad && skipAt > 0 && SystemClock.elapsedRealtime() > skipAt && Hub.get(c).on(Hub.ADS)) { skipAt = SystemClock.elapsedRealtime() + 1500; new Thread(() -> l.tell("skipAd")).start(); } if (quiet && SystemClock.elapsedRealtime() - quietAt > 180_000) hush(c, false); if (l == null || !plays) return; if (SystemClock.elapsedRealtime() - keptAt > 30_000) keep(c); if (!Hub.get(c).on(Hub.SPONSOR)) return; double p = at + (SystemClock.elapsedRealtime() - when) / 1000.0;
    for (double[] s : parts) if (p >= s[0] - .15 && p < s[1] - 1.2 && done.add(vid + s[0])) { double to = len > 0 ? Math.min(s[1], len - .5) : s[1]; at = to; when = SystemClock.elapsedRealtime(); new Thread(() -> l.tell("seekTo", "newTime", "" + to)).start(); Toast.makeText(c, "Sponsor skipped  \u00B7  " + Math.round(s[1] - s[0]) + " seconds", Toast.LENGTH_SHORT).show(); }
  }
  /** Mutes only what was loud, and only makes loud again what it has muted itself. A TV that is silent for another reason stays silent. */
  private static void hush(Context c, boolean on) { Hub b = Hub.get(c); if (on) { if (quiet || Tap.before >= 0 || b.really() == 0) return; quiet = true; quietAt = SystemClock.elapsedRealtime(); b.prefs.edit().putBoolean("tubeQuiet", true).apply(); b.muteNow(true); } else if (quiet) { quiet = false; b.prefs.edit().remove("tubeQuiet").apply(); if (Tap.before < 0 && b.prefs.getInt("silentFrom", 0) == 0) b.muteNow(false); } }
  /** The place in this video, for "Continue". Episodes from our own lists are looked after by Titles. */
  private static void keep(Context c) { String v = vid, s = name; double n = len, p = plays ? Math.min(n, at + (SystemClock.elapsedRealtime() - when) / 1000.0) : at; if (v.isEmpty() || s.isEmpty() || n < 240 || p < 60) return; keptAt = SystemClock.elapsedRealtime(); h.post(() -> { if (Titles.which(c, s) == null) Seen.get(c).tube(v, s, (long) (p * 1000), (long) (n * 1000)); }); }
  /** YouTube's own name for it. What the player calls itself can be the name of an advert. */
  private static void name(String v) { try { String s = new JSONObject(Net.text("https://www.youtube.com/oembed?format=json&url=" + Uri.encode("https://www.youtube.com/watch?v=" + v))).optString("title"); if (v.equals(vid)) name = s; } catch (Exception e) { /* then it isn't in the list */ } }
  /** Opens a video again at its place. */ static boolean go(Context c, String v, long ms) { aim = v; aimAt = Math.max(0, ms / 1000.0 - 4); return Apps.start(c, new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + v + "&t=" + Math.max(0, ms / 1000 - 4) + "s")).setPackage(APP)); }

  interface Said { /** "ok", "code" when a person has to type YouTube's number, or what went wrong. */ void on(String s); }
  /** YouTube opens with a secret number in its address, and that number is the key to it. Nobody has to type anything. */
  static void connect(Context x, Said said) {
    Context c = x.getApplicationContext(); if (!Shop.here(c, APP)) { said.on("YouTube isn't on this TV"); return; } String code = digits(12); Music.makeRoom(c); if (!Apps.start(c, new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/tv?pairingCode=" + code + "&theme=cl")).setPackage(APP))) { said.on("YouTube didn't open"); return; }
    new Thread(() -> { String s = null; for (int i = 0; i < 9 && s == null; i++) { SystemClock.sleep(2200); try { s = Lounge.pair(code); } catch (Exception e) { /* once more */ } if (i == 4 && s == null) dial(code); } String r = s; h.post(() -> { if (r != null) { Hub.get(c).prefs.edit().putString("tube", r).apply(); anew(); Hub.get(c).changed.run(); } Log.i("Tube", r != null ? "connected" : "needs the code"); said.on(r != null ? "ok" : "code"); }); }, "Tube").start();
  }
  /** TVs with Cast can also be asked over the way that phones use. */
  private static void dial(String code) { try { java.net.HttpURLConnection u = Net.open("http://127.0.0.1:8008/apps/YouTube"); u.setConnectTimeout(1500); u.setDoOutput(true); u.setRequestProperty("Origin", "https://www.youtube.com"); u.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); try (java.io.OutputStream o = u.getOutputStream()) { o.write(("pairingCode=" + code + "&theme=cl").getBytes("UTF-8")); } u.getResponseCode(); u.disconnect(); } catch (Exception e) { /* this TV has no such door */ } }
  /** The number from YouTube's own settings, typed on a phone. Not on the main thread. */
  static String code(Context c, String code) { if (code.replaceAll("\\D", "").length() != 12) return "The number has 12 digits"; try { String s = Lounge.pair(code); if (s == null) return "That number didn't work. Ask YouTube for a new one"; Hub.get(c).prefs.edit().putString("tube", s).apply(); anew(); Hub.get(c).ui.post(Hub.get(c).changed); return "ok"; } catch (Exception e) { return "YouTube didn't answer. Try again"; } }
  /** There is a new key, or none: the old line ends. */ private static void anew() { Lounge l = line; if (l != null) new Thread(l::close).start(); }
  static void forget(Context c) { Hub.get(c).prefs.edit().remove("tube").apply(); anew(); Hub.get(c).changed.run(); }
}
