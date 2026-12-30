package com.dogonloop.playerone;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import androidx.media3.common.*;
import androidx.media3.common.text.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter;
import java.util.*;
import org.json.*;
/** The TV's own video player, for videos a phone sends. It sends the same headers as the phone's browser, so more sites work. */
public class Cinema extends Activity implements Player.Listener {
  static final class Job {
    String url, title = "", type = "", host = "", page = "", key = ""; int height; long at; boolean next, renewed; /** The name of the next one, when the person lined it up. */ String after = ""; JSONObject raw; final Map<String, String> heads = new LinkedHashMap<>(); final List<String[]> subs = new ArrayList<>();
    static Job from(JSONObject o) throws JSONException {
      Job j = new Job(); j.raw = o; j.page = o.optString("page"); j.url = o.getString("url"); if (!j.url.matches("(?i)https?://.+")) throw new JSONException("not a web address"); j.title = o.optString("title"); j.type = o.optString("type"); j.height = o.optInt("height"); j.at = o.optLong("at"); try { j.host = Uri.parse(o.optString("page")).getHost(); } catch (Exception e) { /* only for show */ } if (j.host == null) j.host = "";
      JSONObject h = o.optJSONObject("heads"); if (h != null) for (Iterator<String> i = h.keys(); i.hasNext(); ) { String k = i.next(); if (k.matches("[A-Za-z0-9-]{1,40}") && !k.matches("(?i)host|range|accept-encoding|connection|content-.*|if-.*")) j.heads.put(k, h.getString(k).replaceAll("[\\r\\n]", "")); }
      JSONArray s = o.optJSONArray("subs"); if (s != null) for (int i = 0; i < s.length() && i < 12; i++) j.subs.add(new String[]{s.getJSONObject(i).getString("url"), s.getJSONObject(i).optString("name", "Subtitles")}); return j;
    }
  }
  private static volatile Job job; private static volatile Cinema me; private static volatile String state = "{}";
  static String play(Context c, Job j) { try { j.raw.put("tvkey", j.key); } catch (JSONException e) { /* cannot happen */ } Job o = job; Cinema m = me; if (m != null && m.asking && o != null) j.renewed = o.renewed; job = j; Music.makeRoom(c); return Apps.start(c, new Intent(c, Cinema.class)) ? "ok" : "The TV couldn't open the player"; }
  /** Show, part and package, while a video really plays. Main thread. */ static String[] watching() { Cinema m = me; if (m == null || m.p == null || !m.p.isPlaying() || m.now == null || m.now.title.isEmpty()) return null; String[] n = Seen.split(m.now.title); return new String[]{n[0], n[1], m.getPackageName()}; }
  /** The film with everything on it. Not on the main thread. */
  static Bitmap picture() throws InterruptedException { Cinema m = me; if (m == null || Build.VERSION.SDK_INT < 24) return null; Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888), o = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1); boolean[] ok = {false}; m.h.post(() -> { try { PixelCopy.request(m.screen, b, r -> { ok[0] = r == PixelCopy.SUCCESS; android.graphics.Canvas c = new android.graphics.Canvas(o); android.graphics.Rect at = new android.graphics.Rect(m.screen.getLeft(), m.screen.getTop(), m.screen.getRight(), m.screen.getBottom()); c.drawColor(0xFF000000); c.scale(1920f / m.hud.getWidth(), 1080f / m.hud.getHeight()); c.drawBitmap(b, null, at, null); m.hud.draw(c); l.countDown(); }, m.h); } catch (RuntimeException e) { l.countDown(); } }); return l.await(3, java.util.concurrent.TimeUnit.SECONDS) && ok[0] ? o : null; }
  static boolean showing() { return me != null; } /** Main thread. */ static boolean plays() { Cinema m = me; return m != null && m.p != null && m.p.getPlayWhenReady(); } /** What the phone sees. */ static String state() { return me == null ? "{}" : state; }
  static String tell(String c, String v) { Cinema m = me; if (m == null) return "Nothing is playing"; m.h.post(() -> { try { m.act(c, v); } catch (Exception e) { /* a wrong number */ } }); return "ok"; }

  private final Handler h = new Handler(Looper.getMainLooper()); ExoPlayer p; private Hud hud; private SurfaceView screen; private Glow glow; private android.view.TextureView small; Peek peek; Show show; Job now; String error = "", words = ""; /** Subtitles that were found, and the ones in use. */ Subs mine; private List<Subs> found = new ArrayList<>(); private boolean hunting, auto, searched; private String none = ""; /** Intro, recap and credits of this episode. */ private List<Skips.Part> skips = new ArrayList<>(); private static volatile String skipWords = ""; /** For the button on a phone. */ static String skips() { return me == null ? "" : skipWords; } private boolean first, tried; /** The first picture has been on the screen. */ boolean seen; /** The phone is getting the next video, or a fresh link for this one. */ boolean asking, onward; private int alone; private long ended, still, looked, kept; private Bitmap tiny, look; long aim = -1, step = 10_000; float vw = 16, vh = 9;
  static final class Choice { final String group, name; final boolean on; final Runnable go; Choice(String g, String n, boolean o, Runnable r) { group = g; name = n; on = o; go = r; } }
  List<Choice> menu = new ArrayList<>(); boolean open; int at;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN); FrameLayout f = new FrameLayout(this); f.setBackgroundColor(0xFF000000); glow = new Glow(this); small = new android.view.TextureView(this); screen = new SurfaceView(this); hud = new Hud(this); f.addView(small, new FrameLayout.LayoutParams(256, 144, Gravity.CENTER)); f.addView(glow, new FrameLayout.LayoutParams(-1, -1)); f.addView(screen, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); f.addView(hud, new FrameLayout.LayoutParams(-1, -1)); setContentView(f);
    f.addOnLayoutChangeListener((v, l, t, r, bt, a, c, d, e) -> h.post(this::fit)); me = this; start();
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); me = this; start(); }
  @Override protected void onStop() { super.onStop(); end(); finish(); Hub.uncovered(this); }
  @Override protected void onDestroy() { end(); super.onDestroy(); }
  private void end() { keep(); if (asking) try { asking = false; Live.ask(now.key, new JSONObject().put("what", "stop")); } catch (JSONException e) { /* cannot happen */ } if (me == this) me = null; h.removeCallbacksAndMessages(null); if (peek != null) { peek.close(); peek = null; } if (p != null) { p.release(); p = null; } }
  /** Remembers the place, so the film can go on from the TV later. */
  private void keep() { if (p != null && now != null && seen && !p.isCurrentMediaItemLive()) Seen.get(this).put(now, p.getCurrentPosition(), len(), look); }

  private void start() {
    Job j = job; if (j == null) { finish(); return; } keep(); if (peek != null) { peek.close(); peek = null; } if (p != null) p.release(); h.removeCallbacksAndMessages(null); now = j; error = words = none = ""; mine = null; found = new ArrayList<>(); hunting = auto = searched = false; skips = new ArrayList<>(); first = true; tried = seen = asking = false; ended = 0; look = null; aim = -1; open = false; menu.clear(); glow.bars(0, true); hud.title = 1; hud.fresh(); String[] n = Seen.split(j.title); show = n[0].isEmpty() || !n[0].matches(".*\\p{L}.*") ? null : Show.of(this, n[0], !n[1].isEmpty(), hud::invalidate);
    String ua = null; String[] biscuit = {null}; Map<String, String> heads = new LinkedHashMap<>(j.heads); for (String k : j.heads.keySet()) if (k.equalsIgnoreCase("user-agent")) ua = heads.remove(k); else if (k.equalsIgnoreCase("cookie")) biscuit[0] = heads.remove(k); // cookies go only to the site they belong to
    DefaultHttpDataSource.Factory web = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(12_000).setReadTimeoutMs(15_000).setDefaultRequestProperties(heads); if (ua != null) web.setUserAgent(ua); String home = Uri.parse(j.url).getHost();
    ResolvingDataSource.Factory polite = new ResolvingDataSource.Factory(web, s -> biscuit[0] == null || home == null || !home.equalsIgnoreCase(s.uri.getHost()) ? s : s.withAdditionalHeaders(Collections.singletonMap("Cookie", biscuit[0])));
    DefaultTrackSelector pick = new DefaultTrackSelector(this); pick.setParameters(pick.buildUponParameters().setMaxVideoSize(1920, 1088).setExceedVideoConstraintsIfNecessary(true).setExceedRendererCapabilitiesIfNecessary(true));
    p = new ExoPlayer.Builder(this, new DefaultRenderersFactory(this) { @Override protected androidx.media3.exoplayer.audio.AudioSink buildAudioSink(Context c, boolean fl, boolean fast) { return Lead.sink(c); } }.setEnableDecoderFallback(true)).setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(new DefaultDataSource.Factory(this, polite))).setTrackSelector(pick)
      .setBandwidthMeter(new DefaultBandwidthMeter.Builder(this).setInitialBitrateEstimate(12_000_000).build()) // begin sharp, step down only if the Wi-Fi can't follow
      .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(20_000, 90_000, 1500, 3500).setTargetBufferBytes(44 << 20).build()).setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build();
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true); p.addListener(this); p.setVideoSurfaceView(screen);
    MediaItem.Builder m = new MediaItem.Builder().setUri(j.url); String t = j.type; if (t.equals("hls")) m.setMimeType(MimeTypes.APPLICATION_M3U8); else if (t.equals("dash")) m.setMimeType(MimeTypes.APPLICATION_MPD); else if (t.equals("smooth")) m.setMimeType(MimeTypes.APPLICATION_SS);
    List<MediaItem.SubtitleConfiguration> s = new ArrayList<>(); for (String[] x : j.subs) s.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(x[0])).setMimeType(x[0].toLowerCase(Locale.ROOT).contains(".srt") ? MimeTypes.APPLICATION_SUBRIP : MimeTypes.TEXT_VTT).setLabel(x[1]).setId(x[1]).build()); m.setSubtitleConfigurations(s);
    MediaItem item = m.build(); p.setMediaItem(item, j.at > 0 ? j.at : C.TIME_UNSET); p.setPlayWhenReady(true); p.prepare(); peek = new Peek(this, new DefaultMediaSourceFactory(this).setDataSourceFactory(new DefaultDataSource.Factory(this, polite)), new MediaItem.Builder().setUri(j.url).setMimeType(item.localConfiguration.mimeType).build(), small, hud::invalidate); hud.show(4); tick();
  }
  private void tick() {
    h.postDelayed(this::tick, 500); if (p == null) return; if (!auto && seen && show != null && show.done && len() > 0) { auto = true; if (kept().length() > 0) hunt(); } if (!searched && seen && show != null && show.done && len() > 0) { searched = true; Show s = show; Job j = now; String part = Seen.split(j.title)[1]; long n = len(); new Thread(() -> { List<Skips.Part> l = Skips.find(s, part, n); h.post(() -> { if (now == j) skips = l; }); }, "Skips").start(); } note(); long t = SystemClock.elapsedRealtime(); boolean plays = p.isPlaying(); if (plays || aim >= 0 || open || !error.isEmpty() || !seen) still = t; if (hud.title != 1) hud.title = seen && t - still > 6000 && !p.getPlayWhenReady() ? 2 : 0;
    if (seen && plays && (glow.on() && t - looked > 650 || look == null && p.getCurrentPosition() > 20_000 || t - kept > 20_000)) peep(t); if (left() == 0) { ended = 0; if (alone++ < 4) nextOne(); } hud.invalidate();
  }
  /** Looks at the picture on the screen: tiny for the light in the bars, and small as the picture for "Continue watching". */
  private void peep(long t) {
    if (Build.VERSION.SDK_INT < 24 || !screen.getHolder().getSurface().isValid()) return; try { if (glow.on()) { looked = t; Bitmap b = tiny == null ? Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888) : tiny; tiny = null; PixelCopy.request(screen, b, r -> { if (r == PixelCopy.SUCCESS) glow.feed(b); tiny = b; }, h); }
      if (t - kept > 20_000) { kept = t; Bitmap b = Bitmap.createBitmap(428, 240, Bitmap.Config.ARGB_8888); PixelCopy.request(screen, b, r -> { if (r != PixelCopy.SUCCESS) return; look = b; keep(); }, h); } } catch (Exception e) { android.util.Log.i("Cinema", "can't look at the picture: " + e); glow.bars(0, true); }
  }
  // ---- the next episode comes from the phone, which has the page
  static final long PAUSE = 9000; boolean offers() { return now != null && now.next && !asking && error.isEmpty() && seen && (ended > 0 || p.getPlaybackState() == Player.STATE_ENDED || len() > 300_000 && len() - pos() < 25_000 && aim < 0) && Live.has(now.key); }
  /** Time until the next episode starts by itself, or -1. */ long left() { return ended == 0 || !offers() ? -1 : Math.max(0, PAUSE - (SystemClock.elapsedRealtime() - ended)); }
  /** The part that is on right now and can be skipped. */ private Skips.Part skip() { if (p == null || !seen || asking || aim >= 0 || !error.isEmpty() || p.getPlaybackState() == Player.STATE_ENDED) return null; long t = p.getCurrentPosition(); for (Skips.Part s : skips) if (t >= s.from - 300 && t < s.to - 2500) return s; return null; }
  /** On the TV the button stays for a quarter of a minute; after that, OK is pause again. */ String skipping() { Skips.Part s = open || offers() || hud.title != 0 ? null : skip(); return s != null && p.getCurrentPosition() - s.from < 15_000 ? s.label() : ""; }
  private void nextOne() { onward = true; try { if (!Live.ask(now.key, new JSONObject().put("what", "next").put("page", now.page))) { gone(); return; } } catch (JSONException e) { return; } hold(30_000); }
  /** A link from the web runs out after some hours. The phone opens the page again and sends a new one. */
  private boolean renew() { if (now.renewed || now.page.isEmpty()) return false; now.renewed = true; onward = false; try { if (!Live.ask(now.key, new JSONObject().put("what", "again").put("page", now.page).put("at", pos()))) return false; } catch (JSONException e) { return false; } hold(30_000); return true; }
  private void hold(long ms) { keep(); asking = true; ended = 0; seen = false; p.setPlayWhenReady(false); hud.title = 1; hud.fresh(); h.postDelayed(late, ms); note(); } private final Runnable late = () -> { if (asking) gone(); };
  private void gone() { asking = false; hud.title = 0; seen = true; error = "Open Dog on Loop on your phone, then press OK"; hud.show(9999); note(); }
  long len() { long d = p == null ? 0 : p.getDuration(); return d == C.TIME_UNSET ? 0 : d; } long pos() { return aim >= 0 ? aim : p == null ? 0 : p.getCurrentPosition(); }
  String sharp() { Format f = p == null ? null : p.getVideoFormat(); return f == null || f.height <= 0 ? "" : tall(f) + "p"; }
  /** Wide films are cut in height, so the width says more about the quality. */
  private static int tall(Format f) { int w = f.width, k = f.height; if (w <= 0) return k; int s = Math.round(Math.max(k, w * 9 / 16f)); for (int n : new int[]{2160, 1440, 1080, 720, 576, 480, 360, 240, 144}) if (Math.abs(s - n) <= n / 12) return n; return k; }
  private void note() {
    try { JSONObject o = new JSONObject().put("on", true).put("title", now.title).put("host", now.host).put("url", now.url).put("at", pos()).put("len", len()).put("live", p.isCurrentMediaItemLive()).put("playing", p.getPlayWhenReady() && p.getPlaybackState() != Player.STATE_ENDED).put("loading", p.getPlaybackState() == Player.STATE_BUFFERING).put("ended", p.getPlaybackState() == Player.STATE_ENDED).put("sharp", sharp()).put("error", error).put("speed", p.getPlaybackParameters().speed).put("next", now.next).put("asking", asking); Skips.Part sk = skip(); skipWords = sk == null ? "" : sk.label(); o.put("skip", skipWords);
      JSONArray a = new JSONArray(); for (Choice c : menu) a.put(new JSONObject().put("g", c.group).put("n", c.name).put("on", c.on)); state = o.put("menu", a).toString(); Live.poke(); } catch (JSONException e) { /* cannot happen */ }
  }

  // ---- what can be chosen
  private void list() {
    List<Choice> l = new ArrayList<>(); if (p == null) return; Tracks t = p.getCurrentTracks(); TrackSelectionParameters q = p.getTrackSelectionParameters(); TreeMap<Integer, Object[]> tall = new TreeMap<>(Collections.reverseOrder()); boolean fixed = false, any = false;
    for (Tracks.Group g : t.getGroups()) if (g.getType() == C.TRACK_TYPE_VIDEO) { if (q.overrides.containsKey(g.getMediaTrackGroup())) fixed = true; for (int i = 0; i < g.length; i++) if (g.isTrackSupported(i)) { Format f = g.getTrackFormat(i); int k = f.height > 0 ? tall(f) : 0; Object[] o = tall.get(k); if (k > 0 && (o == null || ((Format) o[2]).bitrate < f.bitrate)) tall.put(k, new Object[]{g, i, f}); } }
    if (tall.size() > 1) { l.add(new Choice("Quality", "Automatic", !fixed, () -> set(b -> b.clearOverridesOfType(C.TRACK_TYPE_VIDEO)))); for (Map.Entry<Integer, Object[]> e : tall.entrySet()) { Tracks.Group g = (Tracks.Group) e.getValue()[0]; int i = (Integer) e.getValue()[1]; l.add(new Choice("Quality", e.getKey() + "p", fixed && g.isTrackSelected(i), () -> set(b -> b.setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), i))))); } }
    List<Choice> s = new ArrayList<>(), a = new ArrayList<>(); for (Tracks.Group g : t.getGroups()) for (int i = 0; i < g.length; i++) { int kind = g.getType(); if (kind != C.TRACK_TYPE_TEXT && kind != C.TRACK_TYPE_AUDIO || !g.isTrackSupported(i)) continue; Format z = g.getTrackFormat(i); if (kind == C.TRACK_TYPE_TEXT && z.label == null && z.language == null && String.valueOf(z.sampleMimeType).startsWith("application/cea")) continue; /* every stream claims to have these, and they are empty */ int n = i; boolean on = g.isTrackSelected(i); Runnable r = () -> set(kind == C.TRACK_TYPE_TEXT, b -> b.setTrackTypeDisabled(kind, false).setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), n))); if (kind == C.TRACK_TYPE_TEXT) { any |= on; s.add(new Choice("Subtitles", name(g.getTrackFormat(i), s.size() + 1, "Subtitles"), on, r)); } else a.add(new Choice("Sound", name(g.getTrackFormat(i), a.size() + 1, "Track"), on, r)); }
    boolean ask = show != null && len() > 0 && !p.isCurrentMediaItemLive(); if (!s.isEmpty() || !found.isEmpty() || ask) { l.add(new Choice("Subtitles", "Off", !any && mine == null, () -> set(true, b -> b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)))); l.addAll(s); for (Subs x : found) l.add(new Choice("Subtitles", x.name, mine == x, () -> use(x))); if (ask) l.add(new Choice("Subtitles", hunting ? "Looking for them" : !none.isEmpty() ? none : found.isEmpty() ? s.isEmpty() ? "Find subtitles" : "Find better ones" : "Look again", false, this::hunt)); }
    if (mine != null) { long k = mine.shift; l.add(new Choice("Subtitle timing", "Earlier", false, () -> move(-500))); l.add(new Choice("Subtitle timing", "Later", false, () -> move(500))); l.add(new Choice("Subtitle timing", k == 0 ? "As they are" : String.format(Locale.ROOT, "%+.1f s, set to 0", k / 1000f), true, () -> move(-mine.shift))); int w = place(); for (int i = 0; i < PLACES.length; i++) { int n = i; l.add(new Choice("Subtitle place", PLACES[i], w == i, () -> { getSharedPreferences("p1", 0).edit().putInt("subplace", n).apply(); list(); })); } }
     if (a.size() > 1) l.addAll(a);
    if (now.next) l.add(0, new Choice("Episode", now.after.isEmpty() ? "Next episode" : "Up next", false, () -> { open = false; nextOne(); })); float v = p.getPlaybackParameters().speed; for (float x : new float[]{1, 1.25f, 1.5f, 2}) l.add(new Choice("Speed", x == 1 ? "Normal" : (x == 2 ? "2" : String.valueOf(x)) + "x", Math.abs(v - x) < .01f, () -> { p.setPlaybackSpeed(x); list(); })); if (Build.VERSION.SDK_INT >= 24) for (boolean x : new boolean[]{true, false}) l.add(new Choice("Light in black bars", x ? "On" : "Off", lit() == x, () -> { getSharedPreferences("p1", 0).edit().putBoolean("glow", x).apply(); fit(); list(); })); menu = l; at = Math.min(at, l.size() - 1); hud.invalidate();
  }
  private boolean lit() { return getSharedPreferences("p1", 0).getBoolean("glow", true); }
  // ---- subtitles from outside
  private static final String[] PLACES = {"Bottom", "Top", "Over the old ones"}; int place() { return getSharedPreferences("p1", 0).getInt("subplace", 0); }
  /** What was chosen for this show: the next episode gets its subtitles from the same people, with the same timing. */
  private String memory() { return "subs_" + Seen.split(now.title)[0].toLowerCase(Locale.ROOT); } private JSONObject kept() { try { return new JSONObject(getSharedPreferences("p1", 0).getString(memory(), "{}")); } catch (JSONException e) { return new JSONObject(); } }
  private void save() { SharedPreferences.Editor e = getSharedPreferences("p1", 0).edit(); if (mine == null) e.remove(memory()); else try { JSONObject o = new JSONObject(); for (Subs x : found) if (x.set && !x.team.isEmpty()) o.put(x.team, x.shift); e.putString(memory(), new JSONObject().put("team", mine.team).put("shifts", o).toString()); } catch (JSONException x) { /* cannot happen */ } e.apply(); }
  private void hunt() {
    Show s = show; if (hunting || s == null || p == null) return; hunting = true; none = ""; list(); Job j = now; String part = Seen.split(j.title)[1]; JSONObject had = kept(); long len = len();
    new Thread(() -> { List<Subs> l = null; try { for (int i = 0; i < 70 && !s.done; i++) Thread.sleep(200); l = Subs.find(s, part, len, j.subs, had); } catch (Exception e) { android.util.Log.i("Cinema", "no subtitles: " + e); } List<Subs> r = l; h.post(() -> {
      if (now != j || p == null) return; hunting = false; if (r == null) none = "No answer, try again"; else if (r.isEmpty()) none = "None for this one"; else { List<Subs> all = new ArrayList<>(r); for (Subs x : found) if (x.team.isEmpty()) all.add(x); found = all; use(r.get(0)); if (open) for (int i = 0; i < menu.size(); i++) if (menu.get(i).group.equals("Subtitles") && menu.get(i).on) at = i; } list(); note(); }); }, "Subs").start();
  }
  private void use(Subs s) { if (!s.set && !s.team.isEmpty()) { Long k = Subs.before(s.team, kept()); if (k != null) s.shift = k; } s.set = true; for (Subs x : found) if (!x.set) x.follow(s); set(false, b -> b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)); mine = s; words = ""; save(); list(); say(); }
  private void move(long by) { if (mine == null) return; mine.shift += by; for (Subs x : found) if (x != mine) x.follow(mine); /* the others need the same step */ save(); list(); say(); }
  /** Puts the right line on the screen, and wakes up when the next one is due. */
  private final Runnable later = this::say;
  private void say() { h.removeCallbacks(later); Subs s = mine; if (p == null || s == null) return; long t = p.getCurrentPosition() - s.shift; String w = s.at(t); if (!w.equals(words)) { words = w; hud.invalidate(); } long n = p.isPlaying() ? (long) ((s.next(t) - t) / Math.max(.5f, p.getPlaybackParameters().speed)) : 250; h.postDelayed(later, Math.max(15, Math.min(250, n))); }
  /** A subtitle file from the phone. */
  static String file(String name, String text) { Cinema m = me; if (m == null) return "Start the video on the TV first"; Subs s = Subs.read(text); if (s.lines.isEmpty()) return "That file has no subtitles the TV can read"; s.name = name.length() > 22 ? name.substring(0, 21) + "\u2026" : name; m.h.post(() -> { if (m.p == null) return; m.found.add(0, s); m.use(s); m.note(); }); return "ok"; }
  private void set(boolean words0, Edit e) { if (words0) { mine = null; words = ""; hud.invalidate(); save(); } set(e); }
  private interface Edit { TrackSelectionParameters.Builder on(TrackSelectionParameters.Builder b); }
  private void set(Edit e) { p.setTrackSelectionParameters(e.on(p.getTrackSelectionParameters().buildUpon()).build()); h.postDelayed(this::list, 250); }
  private static String name(Format f, int n, String or) { if (f.label != null && !f.label.isEmpty()) return f.label; if (f.language != null && !f.language.equals("und")) { String s = new Locale(f.language).getDisplayLanguage(Locale.ENGLISH); if (!s.isEmpty()) return Character.toUpperCase(s.charAt(0)) + s.substring(1); } return or + " " + n; }

  // ---- buttons, from the remote or a phone
  private void act(String c, String v) {
    if (p == null) return; switch (c) {
      case "toggle": if (!error.isEmpty()) { again(); break; } if (p.getPlaybackState() == Player.STATE_ENDED) p.seekTo(0); p.setPlayWhenReady(!p.getPlayWhenReady()); hud.show(p.getPlayWhenReady() ? 2.5f : 9999); break; case "play": p.setPlayWhenReady(true); hud.show(2.5f); break; case "pause": p.setPlayWhenReady(false); hud.show(9999); break;
      case "seek": aim(Long.parseLong(v)); break; case "by": aim(pos() + Long.parseLong(v)); break; case "stop": finish(); break; case "next": if (now.next) nextOne(); break; case "skip": { Skips.Part s = skip(); if (s == null) break; if (now.next && s.kind.equals("credits") && s.to > len() - 45_000 && Live.has(now.key)) nextOne(); else { p.seekTo(Math.min(s.to, len() - 1500)); hud.show(2); } break; } case "hasnext": now.next = v.startsWith("1"); now.after = v.length() > 2 ? v.substring(2) : ""; if (now.raw != null) list(); break; case "failed": if (asking) { h.removeCallbacks(late); asking = false; seen = true; hud.title = 0; error = v.isEmpty() ? "The phone didn't find it" : v; if (v.startsWith("That was the last")) now.next = false; hud.show(9999); } break; case "pick": menu.get(Integer.parseInt(v)).go.run(); break;
    } note();
  }
  private void again() { if (error.startsWith("Open Dog on Loop")) { error = ""; if (p.getPlaybackState() == Player.STATE_ENDED || now.next) nextOne(); else renew(); return; } long k = pos(); error = ""; p.seekTo(k); p.prepare(); p.setPlayWhenReady(true); hud.show(5); }
  private final Runnable jump = () -> { if (p != null && aim >= 0) { p.seekTo(aim); aim = -1; } };
  private void aim(long t) {
    if (len() <= 0) return; ended = 0; step = Math.max(10_000, Math.min(60_000, Math.abs(t - pos()))); aim = Math.max(0, Math.min(len() - 1000, t)); h.removeCallbacks(jump); h.postDelayed(jump, 750); hud.show(p.getPlayWhenReady() ? 3 : 9999);
    if (peek != null && !p.isCurrentMediaItemLive()) { List<Long> l = new ArrayList<>(); for (int i = 0; i <= 3; i++) for (int s = i == 0 ? 1 : -1; s <= 1; s += 2) { long x = aim + i * s * step; if (x >= 0 && x < len()) l.add(x); } peek.want(l); }
  }
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    int k = e.getKeyCode(); alone = 0; still = SystemClock.elapsedRealtime(); if (hud.title == 2 && e.getAction() == KeyEvent.ACTION_DOWN) { hud.title = 0; hud.show(9999); if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DPAD_DOWN) return true; } if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e);
    if (open) { switch (k) { case KeyEvent.KEYCODE_DPAD_UP: at = Math.max(0, at - 1); break; case KeyEvent.KEYCODE_DPAD_DOWN: at = Math.min(menu.size() - 1, at + 1); break; case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (at >= 0 && at < menu.size()) menu.get(at).go.run(); break; case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MENU: open = false; hud.show(2.5f); break; default: return super.dispatchKeyEvent(e); } hud.invalidate(); return true; }
    int n = e.getRepeatCount(); if (asking && k != KeyEvent.KEYCODE_BACK) return true; boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER; if (ok && n == 0 && aim >= 0) { h.removeCallbacks(jump); jump.run(); return true; } if (ok && n == 0 && offers()) { nextOne(); return true; } if (ok && n == 0 && !skipping().isEmpty()) { act("skip", ""); return true; } long step = n < 8 ? 10_000 : n < 24 ? 30_000 : 60_000;
    switch (k) {
      case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_SPACE: if (n == 0) act("toggle", ""); return true; case KeyEvent.KEYCODE_MEDIA_PLAY: act("play", ""); return true; case KeyEvent.KEYCODE_MEDIA_PAUSE: act("pause", ""); return true; case KeyEvent.KEYCODE_MEDIA_STOP: finish(); return true;
      case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_REWIND: aim(pos() - step); return true; case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: aim(pos() + step); return true;
      case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_MENU: list(); at = 0; for (int i = 0; i < menu.size(); i++) if (menu.get(i).on) { at = i; break; } open = !menu.isEmpty(); hud.invalidate(); return true; case KeyEvent.KEYCODE_DPAD_DOWN: hud.show(hud.up() ? 0 : 5); return true;
      case KeyEvent.KEYCODE_BACK: if (n > 0) return true; if (ended > 0) { ended = 0; now.next = false; return true; } if (aim >= 0) { h.removeCallbacks(jump); aim = -1; hud.show(1); return true; } if (hud.up() && p != null && p.getPlayWhenReady() && error.isEmpty()) hud.show(0); else finish(); return true;
    } return super.dispatchKeyEvent(e);
  }

  // ---- news from the player
  @Override public void onTracksChanged(Tracks t) { if (p == null) return; list(); if (first && !t.isEmpty()) { first = false; if (now.height > 0) for (Choice c : menu) if (c.group.equals("Quality") && c.name.equals(now.height + "p")) { c.go.run(); break; } } }
  @Override public void onVideoSizeChanged(VideoSize s) { if (s.width > 0 && s.height > 0) { vw = s.width * s.pixelWidthHeightRatio; vh = s.height; fit(); } }
  private void fit() { View f = (View) screen.getParent(); int W = f.getWidth(), H = f.getHeight(); if (W == 0) return; float k = Math.min(W / vw, H / vh); int w = Math.round(vw * k), q = Math.round(vh * k); if (Math.abs(w - W) < 6) w = W; if (Math.abs(q - H) < 6) q = H; ViewGroup.LayoutParams l = screen.getLayoutParams(); if (l.width != w || l.height != q) { l.width = w; l.height = q; screen.setLayoutParams(l); } int bar = Math.max((W - w) / 2, (H - q) / 2); glow.bars(lit() && bar > 14 ? bar : 0, W - w > H - q); }
  @Override public void onRenderedFirstFrame() { if (asking) return; seen = true; still = SystemClock.elapsedRealtime(); hud.title = 0; hud.invalidate(); }
  @Override public void onPlaybackStateChanged(int s) { if (s == Player.STATE_READY) { error = ""; if (hud.stays() && p.getPlayWhenReady()) hud.show(3); } if (s == Player.STATE_ENDED && !asking) { hud.show(9999); if (!Night.over(this) && now.next) ended = SystemClock.elapsedRealtime(); } hud.invalidate(); }
  @Override public void onCues(CueGroup g) { if (mine != null) return; StringBuilder b = new StringBuilder(); for (Cue c : g.cues) if (c.text != null) b.append(b.length() > 0 ? "\n" : "").append(c.text); words = b.toString(); hud.invalidate(); }
  @Override public void onPlayerError(PlaybackException e) {
    android.util.Log.w("Cinema", e); if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) { p.seekToDefaultPosition(); p.prepare(); return; } if (!tried) { tried = true; h.postDelayed(() -> { if (p != null) p.prepare(); }, 900); return; }
    int code = 0; for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof HttpDataSource.InvalidResponseCodeException) code = ((HttpDataSource.InvalidResponseCodeException) t).responseCode; if (e.errorCode >= 2000 && e.errorCode < 4000 && renew()) return; seen = true; hud.title = 0;
    error = code == 403 || code == 401 ? "This site doesn't let the TV play the video" : code == 404 || code == 410 ? "This video link has run out. Open the page again on your phone" : e.errorCode >= 2000 && e.errorCode < 3000 ? "The TV can't reach the video right now" : e.errorCode >= 4000 && e.errorCode < 5000 ? "This TV can't show that video format" : e.errorCode >= 6000 && e.errorCode < 7000 ? "This video is protected, so only the site's own app can play it" : "The video stopped working"; hud.show(9999); note();
  }
}
