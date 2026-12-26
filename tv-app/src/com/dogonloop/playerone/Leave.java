package com.dogonloop.playerone;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.*;
/** Between this home screen and the one that came with the TV: switch over and come back whenever you like, or go back for good. All of it with the remote, without a computer. */
final class Leave extends Part {
  private static final int ALL = PackageManager.GET_DISABLED_COMPONENTS | PackageManager.GET_DISABLED_UNTIL_USED_COMPONENTS, CHOOSE = 0, BUSY = 1, HAND = 2, BACK = 3, NONE = 4, STUCK = 5; private String pkg; private int state, at; private volatile boolean asks; private boolean removing, gone; private float hx; private long looked; private final Dog dog; Leave(Ui u) { super(u); dog = new Dog(u); }
  static boolean off(Context c, String p) { try { PackageManager pm = c.getPackageManager(); int s = pm.getApplicationEnabledSetting(p); return s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED || s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER || !pm.getApplicationInfo(p, ALL).enabled; } catch (PackageManager.NameNotFoundException | IllegalArgumentException e) { return false; } }
  /** The home screen that came with the TV: one that is switched off as a whole, or else one that runs. Android also names helper screens of its own setup here; those are neither. */
  static String original(Context c) {
    PackageManager pm = c.getPackageManager(); Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME); Set<String> runs = new HashSet<>(), all = new LinkedHashSet<>(Arrays.asList("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher")); for (ResolveInfo r : pm.queryIntentActivities(h, 0)) runs.add(r.activityInfo.packageName); for (ResolveInfo r : pm.queryIntentActivities(h, ALL)) if ((r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) all.add(r.activityInfo.packageName);
    String on = null; for (String p : all) { if (p.equals(c.getPackageName()) || p.equals("android") || p.matches(".*(settings|provision|setup).*")) continue; if (off(c, p)) return p; if (on == null && runs.contains(p)) on = p; } return on;
  }
  /** The owner switched over to the original and has now opened this app again. */
  static boolean away(Context c) { return c.getSharedPreferences("p1", 0).getBoolean("away", false); }
  /** The same, unless the original has been switched off since, for example by the installer. */
  static boolean gone(Context c) { if (!away(c)) return false; String p = original(c); if (p != null && !off(c, p)) return true; c.getSharedPreferences("p1", 0).edit().putBoolean("away", false).apply(); return false; }
  /** The same from the phone: this app becomes the home screen again and opens. "ok", or a sentence for the person. */
  static synchronized String back(Context c) {
    Context a = c.getApplicationContext(); String p = original(a); if (gone(a) && p != null) try (Adb x = Adb.open(a, () -> { })) { android.util.Log.i("Leave", take(x, a, p)); } catch (Exception e) { android.util.Log.i("Leave", "from the phone: " + e); return String.valueOf(e.getMessage()).equals("not allowed") || e instanceof java.net.SocketTimeoutException ? "The TV didn't get a yes. Try again, and choose Allow on the TV" : "no"; }
    a.getSharedPreferences("p1", 0).edit().putBoolean("away", false).apply(); Stay.on(a); Hub.get(a).ui.post(() -> Dim.apply(a)); Door.show(a, false); Apps.start(a, new Intent(a, HomeActivity.class)); Live.poke(); return "ok";
  }
  /** It happened from the phone while this page was open. */ void done() { if (open && (state == BACK || state == STUCK) && !away(u.act)) close(); }
  private void away(boolean on) { u.hub.prefs.edit().putBoolean("away", on).apply(); Live.poke(); Dim.apply(u.act); Door.show(u.act, on); }

  @Override void open() { pkg = original(u.act); go(pkg == null ? NONE : away(u.act) ? BACK : CHOOSE); removing = false; super.open(); dog.say(state == BACK ? "You're back!" : "Going somewhere?"); u.sounds.drop(); }
  private void go(int s) { state = s; at = 0; hx = 0; u.layers.poke(); }
  private String title() { switch (state) { case BUSY: return "One moment"; case HAND: return off(u.act, pkg) ? "One press on your TV's own page" : "Ready when you are"; case BACK: return "Welcome back"; case STUCK: return "Almost"; default: return "Original TV"; } }
  private String text() {
    switch (state) {
      case BUSY: return asks ? "Your TV is asking \"Allow debugging?\". Tick \"Always allow\", then choose \"Allow\", not \"Cancel\". It's this app asking, nobody from outside." : removing ? "I'm switching your TV's own home screen on." : away(u.act) ? "I'm making Dog on Loop your home screen again." : "I'm handing over to your TV's own home screen.";
      case HAND: return off(u.act, pkg) ? "I can't switch it on myself on this TV. The next page belongs to your TV: choose \"Enable\" there, then press Back. You come right back here." : removing ? "Your TV's own home screen is on. If you remove Dog on Loop, its settings go too, and your TV is as it was before." : "Your TV's own home screen is on. To come back to Dog on Loop later, this TV needs the installer once more.";
      case BACK: return "Your TV's own home screen is on right now. Shall Dog on Loop be your home screen again? Everything is still here, just as you left it.";
      case STUCK: return "This TV doesn't let me do that by myself. Start the installer once more on your computer: it takes a minute, and all your settings stay.";
      case NONE: return "I can't find another home screen on this TV. So I don't leave: the Home button would do nothing.";
      default: return "Switch over, and Dog on Loop waits on your TV's own home screen, or behind its round Apps button. Open it there, or bring it back from your phone. Everything stays as you left it. Or remove it, and your TV is as it was before.";
    }
  }
  private String[] buttons() { switch (state) { case BUSY: return new String[0]; case HAND: return off(u.act, pkg) ? new String[]{"Open that page", "Stay here"} : new String[]{removing ? "Remove Dog on Loop" : "Switch over", "Stay here"}; case BACK: return new String[]{"Yes, make it my home", "Not now"}; case STUCK: case NONE: return new String[]{"OK"}; default: return new String[]{"Switch over", "Remove Dog on Loop", "Stay here"}; } }

  @Override void paint(Layers l, float dt, float a) {
    if (state == HAND && android.os.SystemClock.elapsedRealtime() - looked > 900) { looked = android.os.SystemClock.elapsedRealtime(); } l.poke(); u.box(l, 0, 0, Ui.W, Ui.H, 0, 0xFF05070C, .30f * a); l.push(0, (1 - a) * 40 * d, .96f + .04f * a, 480 * d, 270 * d, a); l.glow(300 * d, 200 * d, 700 * d, u.accent, .2f, 0);
    u.soft(l, title(), 46, Type.bold, 96, 176, -1, 1, Layers.LEFT, 0); l.para(text(), 19, Type.regular, 97 * d, 204 * d, 640 * d, 5, 0xFFE0E5EC, 1, true); if (state == BUSY) { float p = .5f + .5f * (float) Math.sin(u.time * 2.6f); u.box(l, 97, 372, 300, 5, 2.5f, 0x30FFFFFF, 1); u.box(l, 97 + 210 * p, 372, 90, 5, 2.5f, u.accent, 1); }
    String[] b = buttons(); if (at >= b.length) at = Math.max(0, b.length - 1); float bx = 96; for (int i = 0; i < b.length; i++) { float w = u.width(l, b[i], 17, Type.bold) + 56; u.glass(l, bx, 352, w, 48, 24, Ui.PANE, 1); if (i == at) { if (hx == 0) hx = bx; hx = near(hx, bx, 20, dt); u.box(l, hx, 352, w, 48, 24, u.accent, 1); } u.text(l, b[i], 17, Type.bold, bx + w / 2, 382, i == at ? Ui.DARK : -1, 1, Layers.CENTRE, 0); bx += w + 12; } l.pop(); if (u.hub.on(Hub.DOG)) dog.paint(l, dt, a, 0);
  }
  @Override void key(int k, int n) {
    if (n > 0 || state == BUSY) return; String[] b = buttons(); if (k == Ui.BACK) { close(); return; } if (k == Ui.LEFT && at > 0 || k == Ui.RIGHT && at < b.length - 1) { at += k == Ui.LEFT ? -1 : 1; u.sounds.tick(); return; } if (k != Ui.OK) return; u.sounds.drop();
    if (state == STUCK || state == NONE || at == b.length - 1) { close(); return; } if (state == BACK) { work(x -> take(x, u.act, pkg), this::taken, () -> go(STUCK)); return; }
    if (state == CHOOSE) { removing = at == 1; Runnable then = () -> { if (off(u.act, pkg)) go(HAND); else over(); }; work(this::give, then, () -> { if (removing && !off(u.act, pkg)) over(); else go(HAND); /* says first what coming back will need */ }); return; }
    if (off(u.act, pkg)) { stay = true; if (!Apps.start(u.act, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)))) u.act.settings(); } else over();
  }
  private interface Order { String on(Adb x) throws Exception; }
  private void work(Order o, Runnable then, Runnable not) { asks = false; go(BUSY); new Thread(() -> { boolean ok = false; try (Adb x = Adb.open(u.act.getApplicationContext(), () -> asks = true)) { android.util.Log.i("Leave", String.valueOf(o.on(x))); ok = true; } catch (Exception e) { android.util.Log.i("Leave", "by hand: " + e); } boolean yes = ok; u.hub.ui.postDelayed(() -> { asks = false; if (yes) then.run(); else not.run(); }, 900); }).start(); }

  /** The original is on: open it, or take this app away. */
  @SuppressWarnings("deprecation") private void over() {
    Stay.off(u.act); u.act.getPackageManager().clearPackagePreferredActivities(u.act.getPackageName()); stay = true; if (removing) { gone = true; Apps.start(u.act, new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + u.act.getPackageName()))); go(HAND); return; } away(true); close(); stay = false; if (!Apps.start(u.act, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg))) u.say("Press Home once");
  }
  /** Switches the original on and gives it the Home button, so Android has nothing to ask. */
  private String give(Adb x) throws Exception { String a = x.shell("pm enable --user 0 " + pkg + " || pm enable " + pkg); Thread.sleep(600); return a + "; " + x.shell("c=$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME " + pkg + " | tail -1); cmd package set-home-activity --user 0 $c"); }
  /** Back again: first this app becomes the home screen, then the other one goes to sleep. If anything breaks in between, the TV wakes it up again by itself. */
  private static String take(Adb x, Context c, String pkg) throws Exception {
    String me = c.getPackageName(), f = "/data/local/tmp/dol-back"; x.shell("cmd package set-home-activity --user 0 " + me + "/.HomeActivity"); if (home(x, me)) return "home again"; x.shell("echo 1 > " + f + "; nohup $(which setsid) sh -c 'sleep 60; [ -e " + f + " ] && rm -f " + f + " && pm enable " + pkg + "' </dev/null >/dev/null 2>&1 &"); x.shell("pm disable-user --user 0 " + pkg); Thread.sleep(1200); if (!home(x, me)) { x.shell("pm enable " + pkg + "; rm -f " + f); throw new java.io.IOException("still " + pkg); } x.shell("rm -f " + f); return "home again, the other one sleeps";
  }
  private static boolean home(Adb x, String me) throws java.io.IOException { return x.shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME").contains(me + "/"); }
  private void taken() { away(false); Stay.on(u.act); close(); u.open(true); }

  /** Set while the owner is on one of Android's pages, so this page is still here afterwards. */ boolean stay;
  /** Came back without removing it: then it stays, with everything it needs. */ void back() { stay = false; if (gone) { gone = false; if (!away(u.act)) Stay.on(u.act); } u.layers.poke(); }
}
