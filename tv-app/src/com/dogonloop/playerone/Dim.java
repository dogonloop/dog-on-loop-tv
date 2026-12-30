package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
/** Brightness and the warm night look for the whole TV: an even layer over everything, also over other apps. It can only make the picture darker than the TV's own setting, never brighter. Without Android's permission for that, only this app's own screens get darker. */
final class Dim {
  static final int LOW = 10; /** The black screen stays really black. */ static volatile boolean black; private static View layer; private static float a, r, g, b; private static boolean asked; private static android.animation.ValueAnimator run;
  static int bright(Hub h) { return Math.max(LOW, Math.min(100, h.prefs.getInt("bright", 100))); }
  /** How the layer looks: how much it covers, and its colour. */
  private static float[] want(Hub h) { boolean n = h.on(Hub.NIGHT); float now = bright(h) / 100f * Night.light, through = now * (n ? .487f : 1), add = n && !black ? now : 0; through = Math.max(.07f, through); float k = 1 - through; return new float[]{k, k < .01f ? 0 : 15.4f * add / k, k < .01f ? 0 : 6.6f * add / k, k < .01f ? 0 : .7f * add / k}; }
  /** For screens that have to do it themselves. 0 when the layer does it for all of them, or when there is nothing to do. */
  static int inside(Hub h) { if (layer != null) return 0; float[] w = want(h); return Color.argb(Math.round(w[0] * 255), Math.round(w[1]), Math.round(w[2]), Math.round(w[3])); }
  static void set(Hub h, int v) { h.prefs.edit().putInt("bright", Math.max(LOW, Math.min(100, v))).apply(); h.ui.post(() -> { apply(h.c); h.changed.run(); }); Live.poke(); ask(h); }
  /** On the main thread. While the TV's own home screen is in use, nothing of this stays on it. */
  @SuppressWarnings("deprecation") static void apply(Context x) {
    Context c = x.getApplicationContext(); Hub h = Hub.get(c); float[] w = want(h); boolean yes = w[0] > .005f && !Leave.gone(c) && Settings.canDrawOverlays(c); WindowManager m = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
    if (yes && layer == null) try { View v = new View(c); WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT); p.setTitle("Dog on Loop brightness"); m.addView(v, p); layer = v; a = 0; r = w[1]; g = w[2]; b = w[3]; } catch (RuntimeException e) { android.util.Log.i("Dim", "only inside: " + e); }
    View v = layer; if (v == null) return; if (run != null) run.cancel(); float[] from = {a, r, g, b}, to = yes ? w : new float[]{0, r, g, b}; run = android.animation.ValueAnimator.ofFloat(0, 1).setDuration(220); run.addUpdateListener(q -> { float k = (Float) q.getAnimatedValue(); a = from[0] + (to[0] - from[0]) * k; r = from[1] + (to[1] - from[1]) * k; g = from[2] + (to[2] - from[2]) * k; b = from[3] + (to[3] - from[3]) * k; v.setBackgroundColor(Color.argb(Math.round(a * 255), Math.round(r), Math.round(g), Math.round(b))); if (k >= 1 && !yes && layer == v) { layer = null; try { m.removeViewImmediate(v); } catch (RuntimeException e) { /* it was gone */ } } }); run.start();
  }
  /** Installed before this existed: the TV gives the permission itself, once, when its owner uses it for the first time. */
  static void ask(Hub h) {
    if (asked || Settings.canDrawOverlays(h.c)) return; asked = true; new Thread(() -> { try (Adb x = Adb.open(h.c, () -> HomeActivity.note("Choose Allow, and it works in every app"))) { x.shell("appops set " + h.c.getPackageName() + " SYSTEM_ALERT_WINDOW allow"); Thread.sleep(400); } catch (Exception e) { android.util.Log.i("Dim", "no permission: " + e); } h.ui.post(() -> apply(h.c)); }).start();
  }
}
