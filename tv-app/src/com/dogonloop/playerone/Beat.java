package com.dogonloop.playerone;
import android.media.audiofx.Visualizer;
/** Turns the TV's own sound into one number that jumps on every bass hit. Nothing is recorded or kept. */
final class Beat {
  private static Visualizer v; private static float avg = .1f, peak = .2f;
  static boolean start(Scene s) {
    if (v != null) return true;
    try {
      Visualizer x = new Visualizer(0); x.setEnabled(false); x.setCaptureSize(Math.max(256, Visualizer.getCaptureSizeRange()[0])); x.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
      x.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
        @Override public void onWaveFormDataCapture(Visualizer q, byte[] b, int r) { }
        @Override public void onFftDataCapture(Visualizer q, byte[] b, int r) {
          float e = 0; for (int i = 1; i <= 3; i++) e += (float) Math.hypot(b[i * 2], b[i * 2 + 1]); e /= 380; avg += (e - avg) * .06f; float jump = Math.max(0, e - avg); peak = Math.max(.05f, Math.max(jump, peak * .992f)); s.beat(Math.min(1, jump / peak));
        }
      }, Visualizer.getMaxCaptureRate(), false, true); x.setEnabled(true); v = x; return true;
    } catch (Throwable e) { android.util.Log.w("Beat", "no sound access: " + e); return false; }
  }
  static void stop() { if (v != null) { try { v.setEnabled(false); v.release(); } catch (Exception e) { } v = null; } }
}
