package com.dogonloop.playerone;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.util.*;
/** The home screen as Android sees it. All drawing and all buttons go to Ui. */
public class HomeActivity extends Activity {
  static volatile boolean showing, leaving; private static volatile HomeActivity top; private static long offAt;
  private final Handler main = new Handler(Looper.getMainLooper()), stage = new Handler(Looper.getMainLooper()); private Hub hub; private Ui ui;
  private final BroadcastReceiver packages = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { loadApps(); } }, screen = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) offAt = SystemClock.elapsedRealtime(); else if (showing) woke(); } };
  /** Every time the TV is switched on, the name flies together again. */
  private void woke() { long t = SystemClock.elapsedRealtime(); boolean was = offAt > 0; offAt = 0; if (was) ui.update.woke(); if (!was || t - openedAt < 30_000) return; openedAt = t; ui.open(true); } private static long openedAt = -60_000;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); Type.load(this); hub = Hub.get(this); boolean calm = shaky(); setContentView(new View(this)); getWindow().setBackgroundDrawable(null); getWindow().setFormat(PixelFormat.RGBX_8888); ui = new Ui(this, 2f, hub, () -> { ui.layers.forget(); ui.walls.again(); }); getWindow().takeSurface(ui.scene); hub.screen = () -> ui.layers.poke(); ui.walls.show(); loadApps();
    int boots = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0); if (boots != hub.prefs.getInt("boots", -1) || getIntent().hasExtra("intro")) { hub.prefs.edit().putInt("boots", boots).apply(); openedAt = SystemClock.elapsedRealtime(); ui.open(false); } owner(getIntent()); if (!Owner.known()) ui.setup.open(); else if (calm) main.postDelayed(() -> ui.say("Something went wrong, so I started with simple pictures"), 5000);
    IntentFilter power = new IntentFilter(Intent.ACTION_SCREEN_OFF); power.addAction(Intent.ACTION_SCREEN_ON); registerReceiver(screen, power); IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addDataScheme("package"); registerReceiver(packages, f); Intent s = new Intent(this, PhoneService.class); if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
  }
  /** A home screen that crashes again and again would lock its owner out. After three short lives in a row it starts with everything simple. */
  private static boolean counted; private boolean shaky() {
    if (counted) return false; counted = true; int n = hub.prefs.getInt("shaky", 0) + 1; hub.prefs.edit().putInt("shaky", n).commit(); Hub h = hub; h.ui.postDelayed(() -> h.prefs.edit().putInt("shaky", 0).apply(), 20_000); if (n < 4) return false;
    android.util.Log.w("HomeActivity", "short lives: " + n); hub.prefs.edit().remove("wallpaper").commit(); hub.set(Hub.DEPTH, 0); hub.set(Hub.AURA, 0); hub.set(Hub.BEAT, 0); return true;
  }
  @Override protected void onDestroy() { unregisterReceiver(packages); unregisterReceiver(screen); main.removeCallbacksAndMessages(null); stage.removeCallbacksAndMessages(null); ui.layers.run(false); ui.sounds.end(); ui.scene.end(); if (top == this) top = null; hub.screen = () -> { }; super.onDestroy(); }
  @Override protected void onResume() {
    super.onResume(); if (ui.leave.stay) ui.leave.back(); if (!Leave.gone(this)) { Stay.on(this); ui.leave.done(); } else if (!ui.leave.open && !ui.setup.open) ui.leave.open(); top = this; showing = true; leaving = false; Hub.front = null; Live.poke(); MusicListener.back(null); ui.titles.back(); if (Gallery.waits()) ui.gallery.start(); main.removeCallbacks(tick); main.post(tick); ui.touch(); ui.scene.onResume(); ui.layers.run(true); if (((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) woke();
  }
  @Override protected void onPause() {
    super.onPause(); showing = false; ui.walls.still(); if (SystemClock.elapsedRealtime() - Music.stay < 4000 && !leaving) { Music.stay = 0; main.postDelayed(() -> Apps.start(this, new Intent(this, HomeActivity.class).putExtra("stay", 1)), 250); } leaving = false; Beat.stop(); main.removeCallbacks(tick); if (ui.opening == null) { ui.scene.onPause(); ui.layers.run(false); }
  }
  @Override protected void onStop() { super.onStop(); stopShow(); ui.scene.onPause(); ui.layers.run(false); ui.home(); }
  /** An installer that has asked for the owner already passes the answers on, so the setup isn't shown. */
  private boolean owner(Intent i) { String o = i.getStringExtra("owner"); if (o == null || !Owner.from(o)) return false; Owner.save(hub.prefs); hub.newOwner(); if (ui.setup.open) ui.setup.close(); return true; }
  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i); if (i.hasExtra("stay") || owner(i)) return; if (ui.setup.open) return; /* a music app pushed itself in front; the page stays as it was */ boolean plain = i.getExtras() == null || i.getExtras().isEmpty(); if (ui.opening != null && plain) return; stopShow(); String w = i.getStringExtra("wall"), f = i.getStringExtra("find");
    if (i.hasExtra("say")) { ui.home(); ui.message(i.getStringExtra("say")); } else if (i.hasExtra("photo")) ui.photo(i.getStringExtra("photo")); else if (i.hasExtra("album")) { ui.home(); ui.gallery.start(); } else if (f != null) { ui.home(); ((SearchPage) ui.pages[Ui.SEARCH]).find(f.toLowerCase(Locale.ROOT)); ui.show(Ui.SEARCH); } else if (i.hasExtra("show")) show(i.getIntExtra("show", 1)); else if (i.hasExtra("intro")) ui.open(true); else if (w != null) { if (w.isEmpty() || w.equals("next") || !ui.walls.find(w.toLowerCase(Locale.ROOT))) ui.walls.step(1); }
    else if (i.hasExtra("go")) { ui.home(); String g = i.getStringExtra("go"); switch (g) { case "quick": ui.quick.open(); break; case "focus": ui.focus.open(); break; case "inputs": ui.sockets.open(); break; case "ears": if (!Tap.allowed(this)) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 6); break; case "rest": ui.rest.open(); break; case "karaoke": if (ui.hub.song == null) ui.say("Start a song first"); else { ui.sing.stage = true; ui.sing.open(); } break; case "me": ui.me.open(); break; case "wifi": wifi(); break; case "leave": ui.leave.open(); break; case "update": ui.update.ask(); break; case "guest": ui.guest.open(); break; case "year": ui.me.open(); ui.me.year(); break; case "black": ui.black = true; break; case "movie": ui.quick.movie(!hub.movie); break; case "discover": ui.show(Ui.DISCOVER); break; default: } } else { ui.home(); ui.home.zone = Home.DOCK; ui.home.at = 0; }
  }
  @Override public boolean dispatchKeyEvent(KeyEvent e) { return ui.key(e) || super.dispatchKeyEvent(e); }
  @Override public void onBackPressed() { }
  /** A button from the phone while this screen is in front. */
  static boolean press(int k) { HomeActivity a = top; if (a == null || !showing) return false; a.main.post(() -> { long t = SystemClock.uptimeMillis(); a.dispatchKeyEvent(new KeyEvent(t, t, 0, k, 0)); a.dispatchKeyEvent(new KeyEvent(t, t, 1, k, 0)); }); return true; }

  /** OK held down from the phone. */
  static boolean hold() { HomeActivity a = top; if (a == null || !showing) return false; long t = SystemClock.uptimeMillis(); a.main.post(() -> a.dispatchKeyEvent(new KeyEvent(t, t, 0, 23, 0))); a.main.postDelayed(() -> { for (int i = 1; i < 3; i++) a.dispatchKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), 0, 23, i)); }, 520); a.main.postDelayed(() -> a.dispatchKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), 1, 23, 0)), 640); return true; }
  /** Words typed on the phone go into the search page, letter by letter. */
  static boolean type(String s) { HomeActivity a = top; if (a == null || !showing) return false; a.main.post(() -> { if (a.ui.setup.open) { a.ui.setup.text(s); return; } ((SearchPage) a.ui.pages[Ui.SEARCH]).find(s.toLowerCase(Locale.ROOT)); a.ui.show(Ui.SEARCH); }); return true; }
  /** A short line on the home screen, if it is in front. */
  static void note(String s) { HomeActivity a = top; if (a != null && showing) a.main.post(() -> a.ui.say(s)); }
  /** A wallpaper chosen on the phone. It changes without leaving what is on the screen. */
  static Ui ui() { HomeActivity a = top; return a == null ? null : a.ui; }
  static boolean wall(String name) { HomeActivity a = top; if (a == null) return false; for (Walls.Item i : a.ui.walls.all) if (i.name.equals(name)) { a.main.post(() -> a.ui.walls.pick(i)); return true; } return false; }

  private final Runnable tick = new Runnable() { @Override public void run() { ui.second(); main.postDelayed(this, 1000); } };
  void awake(boolean on) { if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }

  void loadApps() {
    new Thread(() -> {
      List<Ui.Art> l = new ArrayList<>(); PackageManager pm = getPackageManager(); int w = 356, h = 200; Set<String> seen = new HashSet<>();
      for (Apps.App a : Apps.all(this)) try {
        Ui.Art x = new Ui.Art(); x.app = a; Drawable p = a.info.activityInfo.loadBanner(pm); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(0xFF1B2029);
        if (p != null) { float k = Math.max(w / (float) Math.max(1, p.getIntrinsicWidth()), h / (float) Math.max(1, p.getIntrinsicHeight())); int pw = p.getIntrinsicWidth() < 1 ? w : Math.round(p.getIntrinsicWidth() * k), ph = p.getIntrinsicHeight() < 1 ? h : Math.round(p.getIntrinsicHeight() * k); p.setBounds((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2); p.draw(c); }
        else { p = a.info.loadIcon(pm); Bitmap i = Bitmap.createBitmap(48, 27, Bitmap.Config.ARGB_8888); p.setBounds(-6, -16, 54, 44); p.draw(new Canvas(i)); int g = Walls.accentOf(i); float[] hsv = new float[3]; Color.colorToHSV(g, hsv); c.drawColor(Color.HSVToColor(new float[]{hsv[0], .45f, .24f})); p.setBounds(138, 36, 218, 116); p.draw(c); android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); t.setColor(-1); t.setTypeface(Type.medium); t.setTextSize(25); t.setTextAlign(Paint.Align.CENTER); c.drawText(android.text.TextUtils.ellipsize(a.label, t, 320, android.text.TextUtils.TruncateAt.END).toString(), w / 2f, 158, t); }
        x.pic = b; Hub.arts.put(a.pkg, b); x.glow = Walls.accentOf(b); l.add(x);
      } catch (Exception e) { /* leave out an app that is being updated */ }
      main.post(() -> { ui.arts = l; ui.layers.poke(); });
    }).start();
  }

  // ---- things only Android can open
  /** The direct pages for picture and sound are broken in this Sony system, so the list opens with a hint. */
  void picture() { settings(); android.widget.Toast.makeText(this, "Go down to Display, then Picture", android.widget.Toast.LENGTH_LONG).show(); }
  void sound() { settings(); android.widget.Toast.makeText(this, "Go down to Sound", android.widget.Toast.LENGTH_LONG).show(); } void settings() { Apps.start(this, new Intent(Settings.ACTION_SETTINGS)); } void wifi() { if (!Link.open(this)) ui.say("You find the Wi-Fi in your TV's settings"); }
  void askBeat() { if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) hub.set(Hub.BEAT, 1); else requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 4); }
  @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { boolean yes = r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED; if (code == 4) { hub.set(Hub.BEAT, yes ? 1 : 0); ui.say(yes ? "Your background now moves to the beat" : "Left off. You can turn it on later"); } else if (code == 6) ui.say(yes ? "Your phone can now play the TV's sound" : "Left off. Start listening on the phone to be asked again"); }
  void saved() { }

  // ---- a short show that drives the real interface
  void stopShow() { stage.removeCallbacksAndMessages(null); }
  private long at; private void then(int wait, int... keys) { for (int k : keys) { stage.postDelayed(() -> press(k), at); at += wait; } } private void then(long wait, Runnable r) { stage.postDelayed(r, at); at += wait; }
  private void show(int times) {
    ui.home(); at = 300; then(5200, () -> ui.message("Hey " + Owner.name + ". Welcome to your TV.")); then(4600, () -> { ui.message(null); ui.open(true); }); then(210, 22, 22, 22, 22); then(260, 20, 20); at += 1700; then(380, 22, 22, 22); at += 1500; then(600, 4); then(1900, () -> ui.walls.step(1)); then(1900, () -> ui.walls.step(1)); then(3600, () -> { if (hub.song != null) ui.sing.open(); else ui.rest.open(); }); then(500L, () -> { ui.home(); if (times > 1) show(times - 1); });
  }
}
