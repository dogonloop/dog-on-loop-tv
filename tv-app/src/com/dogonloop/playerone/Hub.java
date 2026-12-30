package com.dogonloop.playerone;
import android.app.ActivityManager;
import android.content.*;
import android.graphics.*;
import android.media.AudioManager;
import android.media.session.*;
import android.os.*;
import java.util.*;
import org.json.*;
/** The one place that knows what is going on. The TV screens and the phone page both read from here, so they always agree. */
final class Hub {
  /** A choice in the settings. */
  static final class Opt { final String key, label; final String[] names; final int[] values; final int def; Opt(String k, String l, String n, int def, int... v) { key = k; label = l; names = n.split(","); values = v; this.def = def; } }
  static final Opt EVERY = new Opt("every", "Wallpaper changes every", "20 seconds,30 seconds,50 seconds,100 seconds,5 minutes,20 minutes,Never", 30, 20, 30, 50, 100, 300, 1200, 0),
    SET = new Opt("set", "Wallpapers from", "Everything,Anime,Games,Calm,Harry Potter,Marvel,My photos,Bollywood,Hollywood,Series,From the web,Moving", 0, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11), DEPTH = new Opt("depth", "3D depth", "Off,Gentle,Strong", 2, 0, 1, 2), REST = new Opt("restAfter", "Rest screen after", "Never,5 minutes,10 minutes,30 minutes", 0, 0, 5, 10, 30),
    STYLE = new Opt("style", "Look", "Classic,Poster", 0, 0, 1), AURA = new Opt("aura", "Highlight", "Simple,From the wallpaper", 1, 0, 1), LOOK = new Opt("lookOn", "Album colours", "Off,On", 1, 0, 1), BEAT = new Opt("beatOn", "Move to the beat", "Off,On", 0, 0, 1), TICKS = new Opt("ticks", "Button sounds", "Off,On", 1, 0, 1), DOG = new Opt("dog", "Dog on Loop", "Off,On", 1, 0, 1), WORDS = new Opt("wordsOn", "Lyrics", "Off,On", 1, 0, 1), INTRO = new Opt("introSound", "Opening with sound", "Off,On", 1, 0, 1),
    LENGTH = new Opt("focusMin", "Focus for", "15 minutes,25 minutes,50 minutes,As long as I like", 25, 15, 25, 50, 0), BREATH = new Opt("breath", "Breathing guide", "Off,On", 0, 0, 1), NIGHT = new Opt("night", "Night look", "Off,On", 0, 0, 1), /** Nothing that is watched or heard is written down. It ends when the TV is switched off. */ PRIVATE = new Opt("private", "Incognito", "Off,On", 0, 0, 1);
  /** Ready-made sounds, see Tune. */ static final Opt EQ = new Opt("eq", "Sound", "Normal,Bass boost,Deep bass,Clear voices,Cinema,Music,Rock,Acoustic,Treble,Night,My own", 0, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
  /** What Tube does while the YouTube app is on. */ static final Opt SPONSOR = new Opt("sponsor", "Skip sponsors", "Off,On", 1, 0, 1), ADS = new Opt("tubeAds", "Skip or mute ads", "Off,On", 1, 0, 1);
  static final Opt GOON = new Opt("goon", "Continue on the home screen", "Off,On", 1, 0, 1);
  static final Opt[] BANDS = {new Opt("eq0", "Deep bass, 60 Hz", "-12 dB,-10 dB,-8 dB,-6 dB,-4 dB,-2 dB,0 dB,+2 dB,+4 dB,+6 dB,+8 dB,+10 dB,+12 dB", 0, -12, -10, -8, -6, -4, -2, 0, 2, 4, 6, 8, 10, 12), new Opt("eq1", "Bass, 230 Hz", "-12 dB,-10 dB,-8 dB,-6 dB,-4 dB,-2 dB,0 dB,+2 dB,+4 dB,+6 dB,+8 dB,+10 dB,+12 dB", 0, -12, -10, -8, -6, -4, -2, 0, 2, 4, 6, 8, 10, 12), new Opt("eq2", "Middle, 910 Hz", "-12 dB,-10 dB,-8 dB,-6 dB,-4 dB,-2 dB,0 dB,+2 dB,+4 dB,+6 dB,+8 dB,+10 dB,+12 dB", 0, -12, -10, -8, -6, -4, -2, 0, 2, 4, 6, 8, 10, 12), new Opt("eq3", "Voices, 3.6 kHz", "-12 dB,-10 dB,-8 dB,-6 dB,-4 dB,-2 dB,0 dB,+2 dB,+4 dB,+6 dB,+8 dB,+10 dB,+12 dB", 0, -12, -10, -8, -6, -4, -2, 0, 2, 4, 6, 8, 10, 12), new Opt("eq4", "Treble, 14 kHz", "-12 dB,-10 dB,-8 dB,-6 dB,-4 dB,-2 dB,0 dB,+2 dB,+4 dB,+6 dB,+8 dB,+10 dB,+12 dB", 0, -12, -10, -8, -6, -4, -2, 0, 2, 4, 6, 8, 10, 12)};
  static final Opt[] ALL = {STYLE, NIGHT, PRIVATE, EVERY, SET, DEPTH, AURA, REST, LOOK, WORDS, BEAT, INTRO, TICKS, DOG, LENGTH, BREATH, GOON, SPONSOR, ADS, EQ, BANDS[0], BANDS[1], BANDS[2], BANDS[3], BANDS[4]};
  private static Hub me; static synchronized Hub get(Context c) { if (me == null) me = new Hub(c.getApplicationContext()); return me; }

  final Context c; final SharedPreferences prefs; final Handler ui = new Handler(Looper.getMainLooper()); final Trophies won; final Timer timer; private final Map<String, Integer> kept = new HashMap<>(); private final AudioManager audio;
  /** The app that was opened last from here; null while the home screen is in front. */ static volatile String front;
  volatile int volume, loudest = 100; volatile boolean muted, movie; volatile String focusState = ""; /** What redraws the TV's own screen. */ volatile Runnable screen = () -> { }; final Runnable changed = () -> { screen.run(); Live.poke(); }; /** Pictures of the apps, by package. */ static final Map<String, Bitmap> arts = new java.util.concurrent.ConcurrentHashMap<>();
  // music
  volatile Music song; Bitmap cover; private String coverFor = ""; long playedAt; private MediaController heard;
  // apps opened since the TV started, newest first
  private final LinkedHashMap<String, Long> running = new LinkedHashMap<>();
  // the world
  volatile String weather = "Hello"; volatile boolean wet; volatile int haze; private long weatherAt, gitAt; GitView.Stats git;

  private Hub(Context c) {
    this.c = c; prefs = c.getSharedPreferences("p1", 0); Owner.load(prefs); won = new Trophies(prefs); timer = new Timer(this); audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); loudest = Math.max(1, audio.getStreamMaxVolume(3)); hearVolume(); if (SystemClock.elapsedRealtime() < 300_000) prefs.edit().remove("private").apply(); if (prefs.getBoolean("mutedFor", false)) { if (SystemClock.elapsedRealtime() < 300_000) { int v = prefs.getInt("silentFrom", 0); prefs.edit().remove("mutedFor").remove("silentFrom").apply(); if (v > 0) force(v); muteNow(false); } else if (!prefs.contains("silentFrom")) prefs.edit().putInt("silentFrom", Math.max(1, audio.getStreamVolume(3))).apply(); } /* the TV has just been switched on: with sound. If only this app has started again, it stays silent */ int quiet = prefs.getInt("quietFrom", 0); if (quiet > 0) { prefs.edit().remove("quietFrom").apply(); force(quiet - 1); } // the app ended while a phone listened
    BroadcastReceiver loud = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { hearVolume(); changed.run(); } }; IntentFilter turned = new IntentFilter("android.media.VOLUME_CHANGED_ACTION"); if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(loud, turned, Context.RECEIVER_NOT_EXPORTED); else c.registerReceiver(loud, turned);
    IntentFilter power = new IntentFilter(Intent.ACTION_SCREEN_ON); power.addAction(Intent.ACTION_SCREEN_OFF); c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { Scope.stop(c); Tap.stop(c); } else Tune.apply(c); changed.run(); } }, power);
    String was = prefs.getString("git", null); if (was != null) try { git = GitView.Stats.from(was); } catch (Exception e) { /* a fresh copy comes soon */ }
  }
  // ---- settings
  int val(Opt o) { Integer v; synchronized (kept) { v = kept.get(o.key); if (v == null) kept.put(o.key, v = prefs.getInt(o.key, o.def)); } return v; }
  boolean on(Opt o) { return val(o) != 0; }
  /** Without telling anybody. */ void quiet(Opt o, int v) { synchronized (kept) { kept.put(o.key, v); } prefs.edit().putInt(o.key, v).apply(); }
  static boolean band(Opt o) { for (Opt b : BANDS) if (b == o) return true; return false; }
  void set(Opt o, int v) { if (band(o)) { int[] was = Tune.now(this); for (int i = 0; i < 5; i++) quiet(BANDS[i], BANDS[i] == o ? v : was[i] / 2 * 2); o = EQ; v = Tune.OWN; } synchronized (kept) { kept.put(o.key, v); } prefs.edit().putInt(o.key, v).apply(); ui.post(changed); if (o == EQ) Tune.apply(c); if (o == PRIVATE) { if (v == 0) synchronized (running) { running.keySet().removeAll(hidden); hidden.clear(); } HomeActivity.note(v == 1 ? "Incognito. Nothing you watch is saved" : "Incognito has ended"); Live.poke(); } if (o == NIGHT) { ui.post(() -> Dim.apply(c)); Dim.ask(this); } }
  private static int index(Opt o, int v) { for (int i = 0; i < o.values.length; i++) if (o.values[i] == v) return i; return 0; }
  /** The bands show what is really on, also when a ready-made sound is chosen. */ int index(Opt o) { if (band(o)) for (int i = 0; i < 5; i++) if (BANDS[i] == o) return index(o, Math.round(Tune.now(this)[i] / 2f) * 2); return index(o, val(o)); } String name(Opt o) { return o.names[index(o)]; }
  void turn(Opt o, int by) { if (band(o)) { Tune.own(this, o, by); return; } set(o, o.values[Math.floorMod(index(o) + by, o.values.length)]); }
  static Opt opt(String key) { for (Opt o : ALL) if (o.key.equals(key)) return o; return null; }

  // ---- volume
  /** How loud the TV is this very moment; 0 when it's muted. */ int really() { return audio.isStreamMute(3) ? 0 : audio.getStreamVolume(3); }
  void force(int v) { audio.setStreamVolume(3, Math.max(0, Math.min(loudest, v)), 0); hearVolume(); } void muteNow(boolean on) { audio.adjustStreamVolume(3, on ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0); hearVolume(); ui.postDelayed(() -> { hearVolume(); changed.run(); }, 300); /* Android doesn't always tell when a sound comes back */ }
  private void hearVolume() { if (Tap.before >= 0) { volume = Tap.before; muted = false; return; } /* a phone has the sound */ volume = audio.getStreamVolume(3); muted = audio.isStreamMute(3); }
  /** While a phone has the sound, nobody touches the TV's own volume, or it would shout when it comes back. */ private static boolean lent() { return Tap.before >= 0; }
  void volume(int by) { if (lent()) return; if (muted && by != 0) audio.adjustStreamVolume(3, AudioManager.ADJUST_UNMUTE, 0); audio.adjustStreamVolume(3, by, 0); hearVolume(); ui.post(changed); }
  /** Twenty steps from silent to loudest, so on most TVs it goes 5, 10, 15. */ void step(int by) { if (lent() || muted && by < 0) return; if (muted) mute(false); int s = Math.max(1, Math.round(loudest / 20f)); setVolume(by > 0 ? (volume / s + 1) * s : ((volume + s - 1) / s - 1) * s); }
  void setVolume(int v) { if (lent()) return; if (v > 0 && prefs.getInt("silentFrom", 0) > 0) { prefs.edit().remove("silentFrom").remove("mutedFor").apply(); muteNow(false); } audio.setStreamVolume(3, Math.max(0, Math.min(loudest, v)), 0); hearVolume(); ui.post(changed); }
  void mute(boolean on) { if (lent()) return; audio.adjustStreamVolume(3, on ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0); hearVolume(); ui.post(changed); }

  // ---- music
  private final MediaController.Callback ear = new MediaController.Callback() { @Override public void onPlaybackStateChanged(PlaybackState s) { listen(); changed.run(); } @Override public void onMetadataChanged(android.media.MediaMetadata m) { listen(); changed.run(); } @Override public void onSessionDestroyed() { listen(); changed.run(); } };
  /** Main thread. Finds what is playing and its cover. */
  void listen() {
    Music m = Music.now(c); if (m == null && MusicListener.interrupted != null && song != null) { song.playing = false; return; } song = m; MediaController p = m == null ? null : m.player; if (p == null ? heard != null : heard == null || !p.getSessionToken().equals(heard.getSessionToken())) { if (heard != null) heard.unregisterCallback(ear); heard = p; if (p != null) p.registerCallback(ear, ui); }
    if (m == null) return; if (m.playing) playedAt = SystemClock.elapsedRealtime(); if (!m.id().equals(coverFor)) { if (!m.playing) playedAt = 0; coverFor = m.id(); cover = null; coverSum = 0; }
    int sum = m.art == null ? 0 : look(m.art); if (m.art != null && sum != coverSum) { if (sum != lastSum) { lastCover = m.art; lastSum = sum; } cover = lastCover; coverSum = sum; } // apps send the new title first and the new cover a moment later
    else if (cover == null && m.artUri != null && m.artUri.startsWith("http")) { String id = coverFor, u = m.artUri; m.artUri = null; new Thread(() -> { try { byte[] b = Net.bytes(u); Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length); ui.post(() -> { if (id.equals(coverFor) && cover == null) { cover = x; changed.run(); } }); } catch (Exception e) { /* no cover then */ } }).start(); }
  }
  private Music timed; private long timedAt; /** Where the song is right now. */ synchronized long position(Music m) { long t = SystemClock.elapsedRealtime(); if (m != timed) { timed = m; timedAt = t; } long p = Math.max(0, m.pos + (m.playing ? t - timedAt : 0)); return m.len > 0 ? Math.min(p, m.len) : p; }
  private Bitmap lastCover; private int lastSum; private int coverSum; /** A quick look at a picture, to see whether it is a different one. */ private static int look(Bitmap b) { int s = b.getWidth() * 31 + b.getHeight(); try { for (int y = 1; y < 8; y++) for (int x = 1; x < 8; x++) s = s * 31 + b.getPixel(b.getWidth() * x / 8, b.getHeight() * y / 8); } catch (RuntimeException e) { s = b.getGenerationId(); } return s == 0 ? 1 : s; }
  /** Jumps to a place in the song or video, in any app that allows it. */ void seek(long ms) { Music m = Music.now(c); if (m == null) return; MusicListener.mine(); m.player.getTransportControls().seekTo(Math.max(0, ms)); again(); }
  boolean playing() { Music m = song; return m != null && m.playing; }
  void toggle() { Music m = Music.now(c); if (m == null) return; MusicListener.mine(); MusicListener.interrupted = null; if (m.playing) m.player.getTransportControls().pause(); else Music.resume(m.player); again(); }
  void skip(int by) { Music m = Music.now(c); if (m == null) return; if (by > 0) m.player.getTransportControls().skipToNext(); else m.player.getTransportControls().skipToPrevious(); again(); }
  private void again() { ui.postDelayed(() -> { listen(); changed.run(); }, 250); }

  // ---- open apps
  /** Opened in incognito. */ private final Set<String> hidden = new HashSet<>();
  /** The app below our own player. */ static volatile String under;
  /** Our player has ended. */ static void uncovered(Context c) { String u = under; under = null; if ("gone".equals(u) && front == null && !HomeActivity.showing && !Leave.gone(c)) Apps.start(c, new Intent(c, HomeActivity.class)); }
  void opened(String pkg) { if (pkg == null || pkg.equals(c.getPackageName()) || pkg.startsWith("com.android.tv.settings")) return; synchronized (running) { if (running.remove(pkg) == null && on(PRIVATE)) hidden.add(pkg); running.put(pkg, SystemClock.elapsedRealtime()); } room(pkg); if (val(EQ) > 0) Tune.apply(c); }
  /** A TV has little memory, and three big apps at once make everything slow. The last two stay ready, older ones are let go, but never the one with the music. */
  private void room(String now) {
    ActivityManager a = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE); ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); a.getMemoryInfo(m); if (m.totalMem > 2_600_000_000L) return; Music s = song; String music = s == null ? "" : s.player.getPackageName(); List<String> old = new ArrayList<>(); synchronized (running) { int n = running.size(); for (String p : running.keySet()) if (n-- > 2 && !p.equals(music) && !p.equals(MusicListener.interrupted)) old.add(p); running.keySet().removeAll(old); }
    for (String p : old) ui.postDelayed(() -> { boolean back; synchronized (running) { back = running.containsKey(p); } if (!back && !p.equals(front)) { a.killBackgroundProcesses(p); android.util.Log.i("Hub", "made room: " + p); } }, 2500);
  }
  /** Newest first. An app that is playing something counts as open, however it was started. */
  List<String> open() { List<String> l; synchronized (running) { l = new ArrayList<>(running.keySet()); } Collections.reverse(l); Music m = song; if (m != null) { String p = m.player.getPackageName(); if (!l.contains(p)) l.add(0, p); } return l; }
  /** Stops the app's sound and lets go of its memory. */
  void close(String pkg) {
    if (pkg.equals(under) && (Cinema.showing() || Mirror.showing())) under = "gone"; /* it was closed while a film covered it: afterwards comes the home screen, not this app again */
    if (pkg.equals(front) && !Cinema.showing() && !Mirror.showing() && !HomeActivity.showing) Apps.start(c, new Intent(c, HomeActivity.class)); /* only what is really in front makes room for the home screen, never a film that covers it */ synchronized (running) { running.remove(pkg); } if (pkg.equals(MusicListener.interrupted)) MusicListener.interrupted = null; MusicListener.mine();
    try { for (MediaController x : ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(c, MusicListener.class))) if (x.getPackageName().equals(pkg)) { x.getTransportControls().pause(); x.getTransportControls().stop(); } } catch (SecurityException e) { /* no access to sessions */ }
    if (song != null && song.player.getPackageName().equals(pkg)) { song = null; playedAt = 0; Music.closed = pkg; Music.closedAt = SystemClock.elapsedRealtime(); } ActivityManager a = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE); for (int i = 1; i <= 3; i++) ui.postDelayed(() -> a.killBackgroundProcesses(pkg), i * 900); ui.post(changed);
  }

  // ---- weather and GitHub
  void refresh() {
    long t = SystemClock.elapsedRealtime(); if (weatherAt == 0 || t - weatherAt > 1_800_000) { weatherAt = t; new Thread(this::sky).start(); } if (gitAt == 0 || t - gitAt > 1_800_000) { gitAt = t; new Thread(this::github).start(); }
  }
  /** After the setup: everything about the owner is fetched anew. */
  /** The internet is back: nothing waits half an hour for its next turn. */ void online() { weatherAt = gitAt = 0; refresh(); }
  void newOwner() { weatherAt = gitAt = 0; weather = "Hello"; wet = false; haze = 0; refresh(); }
  private void sky() {
    if (Owner.city.isEmpty()) return;
    try {
      JSONObject w = Net.json("https://api.open-meteo.com/v1/forecast?latitude=" + Owner.lat + "&longitude=" + Owner.lon + "&current=temperature_2m,weather_code").getJSONObject("current"); String aqi = ""; int air = 0;
      try { aqi = "   AQI " + (air = Net.json("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + Owner.lat + "&longitude=" + Owner.lon + "&current=us_aqi").getJSONObject("current").getInt("us_aqi")); } catch (Exception e) { /* weather alone is fine */ }
      int k = w.getInt("weather_code"); weather = Owner.city + " " + Math.round(w.getDouble("temperature_2m")) + "\u00B0   " + (k == 0 ? "Clear" : k <= 3 ? "Cloudy" : k <= 48 ? "Fog" : k <= 57 ? "Drizzle" : k <= 67 ? "Rain" : k <= 77 ? "Snow" : k <= 82 ? "Showers" : "Storm") + aqi; wet = k >= 51 && k <= 67 || k >= 80; haze = k >= 45 && k <= 48 ? 0xFFDDE4EA : air >= 200 ? 0xFFC9B79A : 0; ui.post(changed);
    } catch (Exception e) { weatherAt = SystemClock.elapsedRealtime() - 1_740_000; }
  }
  private void github() { String who = Owner.git; if (who.isEmpty()) return; try { GitView.Stats s = GitView.load(who); if (!who.equals(Owner.git)) return; prefs.edit().putString("git", s.toString()).apply(); ui.post(() -> { git = s; if (s.streak >= 7) won.win("streak"); if (s.total >= 1500) won.win("level"); changed.run(); }); } catch (Exception e) { gitAt = SystemClock.elapsedRealtime() - 1_680_000; } }

  boolean awake() { return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive(); }
  private int newest = -1; /** The newest version of the phone app, which this TV hands out. */ private int newest() { if (newest < 0) try (java.io.InputStream in = c.getAssets().open("phone.txt")) { newest = Integer.parseInt(new String(Net.all(in), "UTF-8").trim()); } catch (Exception e) { newest = 0; } return newest; }
  private String mac; private String mac() { if (mac == null) { mac = ""; try { java.net.NetworkInterface n = java.net.NetworkInterface.getByInetAddress(java.net.InetAddress.getByName(Net.localIp())); byte[] b = n.getHardwareAddress(); StringBuilder s = new StringBuilder(); for (byte x : b) s.append(s.length() > 0 ? ":" : "").append(String.format("%02x", x)); mac = s.toString(); } catch (Exception e) { /* then it can't be woken over the network */ } } return mac; }
  private String label(String pkg) { try { android.content.pm.PackageManager pm = c.getPackageManager(); return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return "An app"; } }
  /** Everything the phone needs to show the same state as the TV. */
  JSONObject state() throws JSONException {
    JSONObject o = new JSONObject(); JSONArray s = new JSONArray(); for (Opt x : ALL) s.put(new JSONObject().put("key", x.key).put("g", Quick.group(x)).put("label", x.label).put("names", new JSONArray(Arrays.asList(x.names))).put("at", index(x))); o.put("settings", s).put("volume", volume).put("max", loudest).put("muted", muted).put("bright", Dim.bright(this)).put("away", Tap.before >= 0).put("awake", awake()).put("home", !Leave.gone(c)).put("setup", !Owner.known()).put("net", Link.state).put("movie", movie).put("focus", focusState).put("timer", timer.state()).put("night", Night.words()).put("skip", Skips.label(this)).put("seen", Seen.get(c).list.size()).put("tube", Tube.known(c)).put("guest", prefs.getString("wifiName", "")).put("me", Me.picture(c).exists());
    Music m = song; if (m != null) o.put("song", new JSONObject().put("title", m.title).put("artist", m.artist == null ? "" : m.artist).put("album", m.album == null ? "" : m.album).put("playing", m.playing).put("len", m.len).put("app", m.player.getPackageName()).put("cover", cover == null ? "" : Integer.toHexString(m.id().hashCode()) + Integer.toHexString(coverSum))); Walls w = Walls.me; Walls.Item i = w == null ? null : w.now; if (i != null) o.put("wall", new JSONObject().put("n", i.name).put("t", i.title)); o.put("accent", Ui.live & 0xFFFFFF).put("paired", Bravia.paired(c) || !Bravia.HERE).put("full", Bravia.paired(c) || Hand.ready()).put("hand", Hand.ready() ? 2 : Bravia.paired(c) ? 1 : 0).put("sony", Bravia.HERE).put("update", Update.waiting()).put("ver", Update.code(c)).put("asked", Hand.asked(c)).put("private", on(PRIVATE)).put("silent", Scope.silent(this)).put("mac", mac()).put("app", newest()).put("front", front == null ? "" : front.equals("input") ? "Input" : label(front)); JSONArray a = new JSONArray(); android.content.pm.PackageManager pm = c.getPackageManager(); for (String p : open()) try { a.put(new JSONObject().put("pkg", p).put("label", pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString())); } catch (Exception e) { /* it was uninstalled */ } return o.put("open", a);
  }
}
