package com.dogonloop.playerone;
import android.content.Intent;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
/** Everything on the screen. Knows which part is in front, sends it the remote's buttons, and tells Scene how the background should look. */
final class Ui implements Layers.Painter {
  static final int UP = 19, DOWN = 20, LEFT = 21, RIGHT = 22, OK = 23, BACK = 4, SUB = 0xFFC9D0DB, DIM = 0xFF9AA4B6, DARK = 0xFF0B0D12, PANE = 0x73101318, W = 960, H = 540;
  static final int SEARCH = 0, APPS = 1, DISCOVER = 2, WALLS = 3, MUSIC = 4, FOCUS = 5;
  final HomeActivity act; final float d; final Hub hub; final Scene scene; final Walls walls; final Sounds sounds; final Pics pics; final Titles titles; final Layers layers;
  final Home home; final Bar bar; final Island island; final Quick quick; final Menu menu; final Detail detail; final Episodes eps; final Gallery gallery; final Me me; final Guest guest; final PhonePanel phone; final Sockets sockets; final Sing sing; final Rest rest; final Focus focus; final Rows[] pages; final Setup setup; final Update update; final Leave leave; Opening opening;
  private float night; private int tint; int page = -1, accent = 0xFFF2B45A; boolean onBar, black, photo, musicOn; final Spring pv = new Spring(0, 150, 1), cover = new Spring(0, 190, 1); float time;
  String clock = "", date = "", greet = "", message; private long said, touched = SystemClock.elapsedRealtime(), downAt; private final Spring says = new Spring(0, 190, 1); private boolean okDown, held; private int albumAccent = 0xFFF2B45A; private Bitmap artShown; private long woke;
  List<Art> arts = new ArrayList<>(); final List<String[]> thoughts = new ArrayList<>(); private int thoughtAt;
  /** One app's picture, ready to draw. */
  /** The colour of the moment, for phones. */ static volatile int live = 0xFFF2B45A;
  static final class Art { Apps.App app; Bitmap pic; int glow; }

  Ui(HomeActivity a, float d, Hub h, Runnable lost) {
    act = a; this.d = d; hub = h; scene = new Scene(d, () -> h.ui.post(lost)); walls = new Walls(a, h, scene); sounds = new Sounds(a, h); pics = new Pics(a, h); titles = new Titles(a, h); layers = new Layers(scene, this, d);
    home = new Home(this); bar = new Bar(this); island = new Island(this); quick = new Quick(this); menu = new Menu(this); detail = new Detail(this); eps = new Episodes(this); gallery = new Gallery(this); me = new Me(this); guest = new Guest(this); setup = new Setup(this); update = new Update(this); leave = new Leave(this); phone = new PhonePanel(this); sockets = new Sockets(this); sing = new Sing(this); rest = new Rest(this); focus = new Focus(this); pages = new Rows[]{new SearchPage(this), new AppsPage(this), new Discover(this), new WallsPage(this)};
    try (BufferedReader r = new BufferedReader(new InputStreamReader(a.getAssets().open("thoughts.txt"), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) { String[] x = l.split("\\|"); if (x.length >= 2 && !x[0].trim().isEmpty()) thoughts.add(x.length > 2 && x[2].trim().equals("idea") ? new String[]{x[1], x[0], x[2]} : x); } } catch (IOException e) { /* the screens work without them */ } Collections.shuffle(thoughts); second();
  }
  String[] thought() { return thoughts.isEmpty() ? null : thoughts.get(Math.floorMod(thoughtAt++, thoughts.size())); }

  // ---- drawing shortcuts, all in the same units as the layout: 960 by 540
  void text(Layers l, String s, float size, Typeface f, float x, float y, int c, float a) { l.text(s, size, f, x * d, y * d, c, a, Layers.LEFT, 0, false); }
  void text(Layers l, String s, float size, Typeface f, float x, float y, int c, float a, int align, float max) { l.text(s, size, f, x * d, y * d, c, a, align, max * d, false); }
  void soft(Layers l, String s, float size, Typeface f, float x, float y, int c, float a, int align, float max) { l.text(s, size, f, x * d, y * d, c, a, align, max * d, true); }
  float width(Layers l, String s, float size, Typeface f) { return l.width(s, size, f) / d; }
  void icon(Layers l, int k, float cx, float cy, float size, int c, float a) { float n = (float) Math.ceil(size * d); Layers.Tex t = l.ink(0x1C0000L + k * 512L + (long) n, n, n, g -> Icons.draw(g, k, n)); l.pic(t, cx * d - n / 2, cy * d - n / 2, n, n, 0, c, a); }
  void box(Layers l, float x, float y, float w, float h, float r, int c, float a) { l.box(x * d, y * d, w * d, h * d, r * d, c, a); }
  void glass(Layers l, float x, float y, float w, float h, float r, int c, float a) { l.glass(x * d, y * d, w * d, h * d, r * d, c, a); }
  Layers.Tex qr(Layers l, String url) { boolean[][] q = codes.get(url); if (q == null) codes.put(url, q = Qr.make(url)); boolean[][] m = q; int n = q.length, z = (n + 8) * 8; return l.make(Layers.id("qr" + url), z, z, c -> { Paint p = new Paint(); p.setColor(Color.BLACK); for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (m[y][x]) c.drawRect((x + 4) * 8, (y + 4) * 8, (x + 5) * 8, (y + 5) * 8, p); }); } private final Map<String, boolean[][]> codes = new HashMap<>();
  static int blend(int a, int b, float k) { return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k)); }

  // ---- one frame
  @Override public boolean paint(Layers l, float dt) {
    time += dt; if (opening != null) opening.step(l, dt); background(dt); pv.step(dt); says.step(dt); boolean full = setup.open || leave.open || sing.open || rest.open || focus.open || black || photo || message != null || gallery.open; cover.to = full ? 1 : 0; cover.step(dt);
    float clear = 1 - Part.clamp(cover.v), side = Part.clamp(quick.vis.v), ph = Math.max(Math.max(Part.clamp(me.vis.v), Part.clamp(guest.vis.v)), Math.max(Part.clamp(phone.vis.v), Part.clamp(sockets.vis.v))), p = Part.clamp(pv.v), a = clear * (1 - ph) * (1 - .8f * side); if (opening != null) a *= opening.shown();
    if (a > .004f) {
      if (p < .996f) home.paint(l, dt, a * (1 - p) * (1 - p));
      float dv = Part.clamp(detail.vis.v); for (int i = 0; i < pages.length; i++) { Rows q = pages[i]; q.vis.to = q.open ? 1 : 0; q.frame(l, dt, a * (1 - dv)); } bar.paint(l, dt, a * (1 - dv)); float ev = Part.clamp(eps.vis.v); detail.frame(l, dt, a * (1 - ev)); eps.frame(l, dt, a);
    }
    rest.frame(l, dt, 1); focus.frame(l, dt, 1); sing.frame(l, dt, 1); float ia = opening != null ? opening.shown() : 1; island.paint(l, dt, (1 - ph) * ia * (setup.open || leave.open || black || message != null || photo || rest.open || sing.open || focus.open ? clear : 1)); quick.frame(l, dt, clear); phone.frame(l, dt, clear); sockets.frame(l, dt, clear); me.frame(l, dt, clear); guest.frame(l, dt, clear); gallery.frame(l, dt, 1); setup.frame(l, dt, 1); update.frame(l, dt, 1); leave.frame(l, dt, 1); menu.frame(l, dt, gallery.open || setup.open || leave.open ? 1 : clear);
    if (message != null || says.v > .004f) saying(l, Part.clamp(says.v)); if (opening != null) opening.over(l); if (black != Dim.black) { Dim.black = black; hub.ui.post(() -> Dim.apply(act)); } int dark = Dim.inside(hub); night = Part.near(night, Color.alpha(dark) / 255f, 5, dt); if (dark != 0) tint = dark; if (night > .006f) box(l, 0, 0, W, H, 0, 0xFF000000 | tint, night); return opening != null;
  }
  private long coverAt; private void background(float dt) {
    boolean arty = page == DISCOVER || page == WALLS || detail.open || page == SEARCH && pages[SEARCH].covers(); Music m = hub.song; long t = SystemClock.elapsedRealtime();
    if (hub.cover != null) coverAt = t; /* without a cover there are no album colours, only black; between two songs it's gone for a moment */ boolean want = m != null && !setup.open && !gallery.open && !focus.open && !photo && !rest.open && (sing.open || !arty && hub.on(Hub.LOOK) && coverAt > 0 && t - coverAt < 5000 && (m.playing || island.open || hub.playedAt > 0 && t - hub.playedAt < 8000));
    if (want != musicOn) { musicOn = want; scene.music(want); } scene.full(sing.open); scene.words(sing.singing()); scene.stage(sing.karaoke()); scene.playing(m != null && m.playing); if (musicOn && m.playing && hub.on(Hub.BEAT) && page < 0) Beat.start(scene); else Beat.stop();
    if (m != null && hub.cover != null && hub.cover != artShown) { Bitmap b = artShown = hub.cover; new Thread(() -> { int[] c = Sing.palette(b); scene.song(new Album(b), Sing.bake(b, d)); int x = Sing.accent(c[1]); hub.ui.post(() -> { if (b == artShown) albumAccent = x; }); }).start(); }
    float dim = black || message != null || gallery.open ? 0 : setup.open ? setup.dim() : leave.open ? .34f : sing.open || rest.open || photo ? 1 : focus.open ? .74f : me.open ? .42f : guest.open ? .34f : phone.open ? .34f : sockets.open ? .42f : eps.open ? .62f : detail.open ? .95f : quick.open ? .6f : page == APPS ? .30f : page == SEARCH ? .34f : page == DISCOVER ? .95f : island.open ? .72f : 1; scene.dim(dim);
    scene.shade(rest.open || photo || focus.open ? 0 : page < 0 && !detail.open && home.poster() ? .5f : 1); int dp = hub.val(Hub.DEPTH); scene.depth(dp == 0 || photo ? 0 : (dp == 1 ? .6f : 1.15f) * (rest.open ? 1.3f : 1)); Walls.Item i = walls.shown(); int hue = musicOn ? albumAccent : walls.accent; if (hue != live) { live = hue; Live.poke(); } accent = near(accent, hue, dt); scene.look(photo || i == null ? Scene.MOTE : i.mood, musicOn ? albumAccent : walls.accent); scene.aura(hub.on(Hub.AURA) ? musicOn || photo ? Rings.SOFT : walls.ring : -1, musicOn ? albumAccent : walls.accent2); scene.sky(hub.wet && !arty && !photo, arty || photo ? 0 : hub.haze);
  }
  private static int near(int a, int b, float dt) { if (a == b) return a; float k = 1 - (float) Math.exp(-dt * 5); int o = blend(a, b, k); return o == a ? b : o; }
  private void saying(Layers l, float a) {
    String s = message == null ? lastSaid : message; lastSaid = s; if (s == null) return; int n = (int) Math.min(s.length(), Math.max(0, SystemClock.uptimeMillis() - said - 350) / 38); float size = s.length() > 90 ? 34 : s.length() > 40 ? 44 : 60; String q = s.substring(0, n); if (n > 0) { int lines = 1 + (int) (l.width(s, size, Type.bold) / (760 * d)); l.para(q, size, Type.bold, 90 * d, (270 - lines * size * .62f) * d, 780 * d, 7, -1, a, false); } if (n >= s.length() && SystemClock.uptimeMillis() - said > 9000 + s.length() * 38) message(null);
  }
  private String lastSaid;
  void message(String s) { if (s != null) { s = s.trim(); if (s.length() > 240) s = s.substring(0, 240); said = SystemClock.uptimeMillis(); } message = s; says.to = s == null ? 0 : 1; touch(); }
  void say(String s) { island.say(s, 3200); }
  /** A wallpaper from the library, straight onto the screen. */ void wall(Library.Entry e) { boolean had = walls.has(e.id); walls.get(e, true, s -> { if (!s.equals("ok")) say(s); else if (!had) say(e.title + " is your wallpaper"); }); }

  // ---- once a second
  void second() {
    Calendar c = Calendar.getInstance(); Date n = c.getTime(); clock = new SimpleDateFormat("h:mm", Locale.US).format(n); date = new SimpleDateFormat("EEEE, d MMMM", Locale.US).format(n); int h = c.get(Calendar.HOUR_OF_DAY); greet = h < 5 ? "Up late, " : h < 12 ? "Good morning, " : h < 17 ? "Good afternoon, " : "Good evening, "; long t = SystemClock.elapsedRealtime(); if (opening != null) { layers.poke(); return; }
    String line = Link.second(act, () -> { hub.online(); titles.again(); Pack.again(); ((Discover) pages[DISCOVER]).again(); }); if (line != null && !setup.open && !leave.open && page < 0 && front() == null && !rest.open && !black && !photo && message == null) island.say(line, 7000);
    hub.listen(); hub.refresh(); News.look(titles, hub); Music m = hub.song; hub.won.win("start"); if (h >= 1 && h < 5) hub.won.win("owl"); if (m != null && m.playing && m.artist != null) { String w = m.artist.toLowerCase(Locale.US); if (w.matches(".*(mf doom|madvillain|viktor vaughn|danger ?doom|king geedorah).*")) hub.won.win("doom"); if (w.contains("the weeknd") && (h >= 22 || h < 4)) hub.won.win("weeknd"); }
    if (page < 0 && !setup.open && !gallery.open && !me.open && !island.open && !quick.open && !focus.open && !sing.open && !rest.open && !black && !photo && message == null) { String s = hub.won.next(); if (s != null) { island.say(s, 4500); sounds.win(); } else if ((s = News.next()) != null) island.say(s, 9000); else if ((s = Note.missed()) != null) island.say(s, 6000); }
    walls.second(page == WALLS); if (musicOn || black) walls.still(); if (!setup.open && !leave.open) update.second(page < 0 && front() == null && !island.open && !rest.open && !sing.open && !black && !photo && !gallery.open && message == null && t - touched > 6000);
    int every = hub.val(Hub.EVERY); if (every > 0 && !setup.open && t - walls.since > every * 1000L && (rest.open || focus.open || page < 0 && !phone.open && !sockets.open && !quick.open && !musicOn && !photo && !black)) walls.next(focus.open ? 3 : hub.val(Hub.SET));
    int idle = hub.val(Hub.REST); if (idle > 0 && !setup.open && t - touched > idle * 60_000L && !rest.open && !focus.open && !sing.open && !black && !photo && !gallery.open && !phone.open && !sockets.open && message == null && !menu.open) { home(); if (musicOn) sing.open(); else rest.open(); } focus.second();
    act.awake(true); /* the system's screen saver never comes over this app */ layers.poke();
  }
  void touch() { touched = SystemClock.elapsedRealtime(); layers.poke(); }

  // ---- moving between screens
  /** Closes everything above the home screen. */
  void home() { if (update.open) update.close(); if (leave.open && !leave.stay) leave.close(); if (gallery.open) gallery.close(); if (me.open) me.close(); if (guest.open) guest.close(); if (rest.open) rest.close(); if (focus.open) focus.close(); if (sing.open) sing.close(); if (quick.open) quick.close(); if (phone.open) phone.close(); if (sockets.open) sockets.close(); if (island.open) island.close(); if (menu.open) menu.close(); if (eps.open) eps.close(); if (detail.open) detail.close(); show(-1); if (photo) photoOff(); black = false; if (message != null) message(null); }
  void show(int p) {
    if (p == page) { if (p >= 0) onBar = false; return; } int was = page; page = p; onBar = false; if (was >= 0) pages[was].close(); if (p >= 0) { bar.at = p; pages[p].open(); } pv.to = p < 0 ? 0 : 1; if (p < 0 || p == APPS || p == SEARCH) walls.show(); touch();
  }
  void press(int tab) { if (tab <= WALLS) show(tab); else if (tab == FOCUS) { show(-1); focus.open(); } else music(); }
  void music() { if (hub.song != null) { show(-1); sing.open(); return; } for (String p : new String[]{"com.spotify.tv.android", "com.google.android.youtube.tvmusic"}) if (Apps.open(act, p)) return; say("Start a song in a music app first"); }
  void run(Art a) { hub.won.seen("apps", a.app.pkg, "apps", 8); sounds.drop(); if (!Apps.open(act, a.app.pkg)) say("Couldn't open " + a.app.label); }
  void photo(String path) {
    home(); photo = true; scene.depth(0); new Thread(() -> { Bitmap b = Photo.load(path); hub.ui.post(() -> { if (b == null) { photoOff(); say("This TV can't read that photo type"); } else if (photo) walls.show("photo" + System.nanoTime(), b); }); }).start();
  }
  private void photoOff() { photo = false; walls.show(); }
  /** Held OK on an app. */
  void options(Art a) {
    List<String> n = new ArrayList<>(); List<Runnable> r = new ArrayList<>(); n.add("Open"); r.add(() -> run(a)); if (hub.open().contains(a.app.pkg)) { n.add("Close it"); r.add(() -> { hub.close(a.app.pkg); say(a.app.label + " closed"); }); }
    n.add("Force stop if it is stuck"); r.add(() -> quick.force(a.app.pkg));
    n.add("Move to the front"); r.add(() -> { Apps.first(act, a.app.pkg); act.loadApps(); }); n.add("App info and uninstall"); r.add(() -> Apps.start(act, new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.app.pkg)))); menu.show(a.app.label, n, r);
  }
  Part front() { return menu.open ? menu : setup.open ? setup : update.open ? update : leave.open ? leave : gallery.open ? gallery : me.open ? me : guest.open ? guest : phone.open ? phone : sockets.open ? sockets : quick.open ? quick : focus.open ? focus : sing.open ? sing : eps.open ? eps : detail.open ? detail : page >= 0 && !onBar ? pages[page] : null; }

  // ---- the remote
  boolean key(KeyEvent e) {
    int k = e.getKeyCode(), n = e.getRepeatCount(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; if (k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A) k = OK; if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) return false; touch();
    if (k == OK && !down) { if (okDown && !held) ok(0); okDown = false; return true; } if (!down) return true; if (n == 0 && k != BACK && SystemClock.elapsedRealtime() - woke < 250) return true;
    if (opening != null) { if (n == 0) opening.skip(); return true; }
    if (message != null) { if (n == 0) { act.stopShow(); message(null); woke(); } return true; } if (black || photo || rest.open) { if (n == 0) { if (black) black = false; else if (photo) photoOff(); else rest.close(); woke(); } return true; }
    if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == KeyEvent.KEYCODE_MEDIA_PLAY || k == KeyEvent.KEYCODE_MEDIA_PAUSE) { if (n == 0) { boolean on = hub.playing(); if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || on == (k == KeyEvent.KEYCODE_MEDIA_PAUSE)) hub.toggle(); } return true; } if (k == KeyEvent.KEYCODE_MEDIA_NEXT || k == KeyEvent.KEYCODE_MEDIA_PREVIOUS) { if (n == 0) hub.skip(k == KeyEvent.KEYCODE_MEDIA_NEXT ? 1 : -1); return true; }
    if (n == 0 && !setup.open) {
      code = code * 8 + (k == UP ? 1 : k == DOWN ? 2 : k == LEFT ? 3 : k == RIGHT ? 4 : 0) & 0xFFFFFF; if (code == konami) { code = 0; hub.won.win("code"); home(); open(true); return true; }
      if (k == KeyEvent.KEYCODE_PROG_RED) { if (sing.open) sing.close(); else music(); return true; } if (k == KeyEvent.KEYCODE_PROG_GREEN) { if (quick.open) quick.close(); show(SEARCH); return true; } if (k == KeyEvent.KEYCODE_PROG_YELLOW) { walls.step(1); return true; } if (k == KeyEvent.KEYCODE_PROG_BLUE) { if (quick.open) quick.close(); else { if (island.open) island.close(); quick.open(); } return true; }
      if (front() == null && page < 0 && k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) { List<Art> x = home.apps(); int i = k - KeyEvent.KEYCODE_1; if (i < x.size()) { home.at = i; run(x.get(i)); } return true; }
    }
    if (front() == setup && setup.type(k, e.getUnicodeChar())) return true; if (page == SEARCH && !onBar && front() == pages[SEARCH] && ((SearchPage) pages[SEARCH]).type(k, e.getUnicodeChar())) return true;
    if (k == OK) { if (n == 0) { okDown = true; held = false; downAt = e.getEventTime(); if (!holding()) { okDown = false; ok(0); } } else if (okDown && !held && e.getEventTime() - downAt > 480) { held = true; hold(); } return true; }
    if (k != UP && k != DOWN && k != LEFT && k != RIGHT && k != BACK) return false; if (k == BACK && n > 0) return true; send(k, n); return true;
  }
  private int code; private static final int konami; static { int c = 0; for (int x : new int[]{1, 1, 2, 2, 3, 4, 3, 4}) c = c * 8 + x; konami = c & 0xFFFFFF; }
  private void woke() { woke = SystemClock.elapsedRealtime(); hub.listen(); }
  private boolean holding() { Part f = front(); return f != null ? f.holds() : !island.open && page < 0 && home.holds(); }
  private void hold() { Part f = front(); if (f != null) f.hold(); else home.hold(); }
  private void ok(int n) { send(OK, n); }
  private void send(int k, int n) { Part f = front(); if (f != null) f.key(k, n); else if (island.open) island.key(k, n); else if (page >= 0) bar.key(k, n); else home.key(k, n); }

  /** The opening: sparks become the name, then everything flies to its place. */
  void open(boolean again) { if (setup.open) return; if (!Owner.known()) { setup.open(); return; } if (again) home(); if (opening == null) { scene.second(walls.accent2); opening = new Opening(this); } layers.poke(); }
}
