package com.dogonloop.playerone;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.*;
/** A picture of what is on the TV, for the phone. Our own screens can always be taken; for other apps Android asks once on the TV. */
final class Shot {
  private static volatile MediaProjection may; private static volatile CountDownLatch asked;
  /** Android's own question. */
  public static class Ask extends Activity { @Override protected void onCreate(Bundle b) { super.onCreate(b); try { startActivityForResult(((MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE)).createScreenCaptureIntent(), 1); } catch (RuntimeException e) { done(null); } } @Override protected void onActivityResult(int r, int ok, Intent d) { MediaProjection p = null; if (ok == RESULT_OK && d != null) try { PhoneService.picture(true); p = ((MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE)).getMediaProjection(ok, d); p.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { may = null; PhoneService.picture(false); } }, new Handler(Looper.getMainLooper())); } catch (RuntimeException e) { PhoneService.picture(false); p = null; } done(p); } private void done(MediaProjection p) { may = p; CountDownLatch l = asked; if (l != null) l.countDown(); finish(); overridePendingTransition(0, 0); } }
  /** JPEG, or null with a reason in why[0]. Not on the main thread. */
  static byte[] take(Context c, String[] why) throws Exception {
    if (!Hub.get(c).awake()) { why[0] = "The TV is off"; return null; } Bitmap b = null; if (Build.VERSION.SDK_INT >= 26 && may == null) { android.view.Surface a = Cinema.showing() || !HomeActivity.showing || HomeActivity.ui() == null ? null : HomeActivity.ui().scene.surface(); if (a != null) { Bitmap x = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); int[] r = {-1}; CountDownLatch l = new CountDownLatch(1); Handler h = new Handler(Looper.getMainLooper()); h.post(() -> { try { android.view.PixelCopy.request(a, x, k -> { r[0] = k; l.countDown(); }, h); } catch (RuntimeException e) { l.countDown(); } }); l.await(3, TimeUnit.SECONDS); if (r[0] == 0 && !dark(x)) b = x; } else if (Cinema.showing()) b = Cinema.picture(); }
    if (b == null) { if (may == null) { asked = new CountDownLatch(1); if (!Apps.start(c, new Intent(c, Ask.class))) { why[0] = "The TV can't take pictures of this app"; return null; } if (!asked.await(25, TimeUnit.SECONDS) || may == null) { why[0] = "The TV has to allow it once. Try again and choose Start now on the TV"; return null; } Thread.sleep(700); } b = other(); if (Build.VERSION.SDK_INT >= 34 && may != null) may.stop(); /* here a yes is good for one picture */ } if (b == null) { why[0] = "That didn't work. Try again"; return null; } if (dark(b)) { why[0] = "This app doesn't allow pictures of its videos"; return null; } ByteArrayOutputStream o = new ByteArrayOutputStream(900_000); b.compress(Bitmap.CompressFormat.JPEG, 93, o); return o.toByteArray();
  }
  private static boolean dark(Bitmap b) { Bitmap s = Bitmap.createScaledBitmap(b, 32, 18, true); for (int y = 0; y < 18; y++) for (int x = 0; x < 32; x++) { int p = s.getPixel(x, y); if (Color.red(p) + Color.green(p) + Color.blue(p) > 24) return false; } return true; }
  private static Bitmap other() throws Exception {
    HandlerThread t = new HandlerThread("Shot"); t.start(); ImageReader r = ImageReader.newInstance(1920, 1080, PixelFormat.RGBA_8888, 3); VirtualDisplay v = null; try { CountDownLatch l = new CountDownLatch(3); r.setOnImageAvailableListener(x -> l.countDown(), new Handler(t.getLooper())); v = may.createVirtualDisplay("shot", 1920, 1080, 320, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.getSurface(), null, null); l.await(700, TimeUnit.MILLISECONDS); Image i = r.acquireLatestImage(); if (i == null) return null; Image.Plane p = i.getPlanes()[0]; int w = p.getRowStride() / p.getPixelStride(); Bitmap b = Bitmap.createBitmap(w, 1080, Bitmap.Config.ARGB_8888); b.copyPixelsFromBuffer(p.getBuffer()); i.close(); return w == 1920 ? b : Bitmap.createBitmap(b, 0, 0, 1920, 1080); } catch (SecurityException e) { may = null; return null; } finally { if (v != null) v.release(); r.close(); t.quitSafely(); }
  }
}
