package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
/** Soft light in the black bars beside an old film or above a wide one, in the colours at the film's edge. It lies behind the picture. */
final class Glow extends View {
  private static final int N = 12; private final float[][] now = new float[2][N * 3], to = new float[2][N * 3]; private final Bitmap[] strip = {Bitmap.createBitmap(1, N, Bitmap.Config.ARGB_8888), Bitmap.createBitmap(1, N, Bitmap.Config.ARGB_8888)}, flat = {Bitmap.createBitmap(N, 1, Bitmap.Config.ARGB_8888), Bitmap.createBitmap(N, 1, Bitmap.Config.ARGB_8888)};
  private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), dark = new Paint(); private final RectF q = new RectF(); private int bar; private boolean sides; private long was; private final int[] px = new int[32 * 18];
  Glow(Context c) { super(c); }
  /** How wide the bars are, and whether they are at the sides. 0 switches the light off. */
  void bars(int size, boolean atSides) { if (size == bar && atSides == sides) return; bar = size; sides = atSides; dark.setShader(null); invalidate(); } boolean on() { return bar > 0; }
  /** A tiny copy of the picture, 32 by 18. */
  void feed(Bitmap b) {
    b.getPixels(px, 0, 32, 0, 0, 32, 18); for (int e = 0; e < 2; e++) for (int i = 0; i < N; i++) { float r = 0, g = 0, bl = 0; int n = 0; if (sides) { int y0 = i * 18 / N, y1 = Math.max(y0 + 1, (i + 1) * 18 / N); for (int y = Math.max(0, y0 - 1); y < Math.min(18, y1 + 1); y++) for (int x = 0; x < 5; x++) { int v = px[y * 32 + (e == 0 ? x : 31 - x)]; r += v >> 16 & 255; g += v >> 8 & 255; bl += v & 255; n++; } } else { int x0 = i * 32 / N, x1 = Math.max(x0 + 1, (i + 1) * 32 / N); for (int x = Math.max(0, x0 - 1); x < Math.min(32, x1 + 1); x++) for (int y = 0; y < 4; y++) { int v = px[(e == 0 ? y : 17 - y) * 32 + x]; r += v >> 16 & 255; g += v >> 8 & 255; bl += v & 255; n++; } } to[e][i * 3] = r / n; to[e][i * 3 + 1] = g / n; to[e][i * 3 + 2] = bl / n; } invalidate();
  }
  @Override protected void onDraw(Canvas c) {
    if (bar <= 0) return; int w = getWidth(), h = getHeight(); long t = SystemClock.uptimeMillis(); float k = Math.min(1, (t - was) / 420f); was = t; boolean moves = false; for (int e = 0; e < 2; e++) { for (int i = 0; i < N * 3; i++) { float d = to[e][i] - now[e][i]; now[e][i] += d * k; moves |= Math.abs(d) > 1.2f; } Bitmap b = sides ? strip[e] : flat[e]; for (int i = 0; i < N; i++) { int v = Color.rgb((int) (now[e][i * 3] * .62f), (int) (now[e][i * 3 + 1] * .62f), (int) (now[e][i * 3 + 2] * .62f)); if (sides) b.setPixel(0, i, v); else b.setPixel(i, 0, v); } }
    if (sides) { q.set(0, 0, bar + 2, h); c.drawBitmap(strip[0], null, q, p); q.set(w - bar - 2, 0, w, h); c.drawBitmap(strip[1], null, q, p); } else { q.set(0, 0, w, bar + 2); c.drawBitmap(flat[0], null, q, p); q.set(0, h - bar - 2, w, h); c.drawBitmap(flat[1], null, q, p); }
    // it fades out towards the edge of the screen
    if (dark.getShader() == null) { float f = bar / (float) (sides ? w : h); dark.setShader(new LinearGradient(0, 0, sides ? w : 0, sides ? 0 : h, new int[]{0xF2000000, 0x33000000, 0x33000000, 0xF2000000}, new float[]{0, f, 1 - f, 1}, Shader.TileMode.CLAMP)); } if (sides) { c.drawRect(0, 0, bar + 2, h, dark); c.drawRect(w - bar - 2, 0, w, h, dark); } else { c.drawRect(0, 0, w, bar + 2, dark); c.drawRect(0, h - bar - 2, w, h, dark); }
    if (moves) postInvalidateDelayed(50);
  }
}
