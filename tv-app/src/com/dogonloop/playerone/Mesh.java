package com.dogonloop.playerone;
import java.nio.*;
/**
 * Turns a depth map into a net of triangles that is fine along the edges of things and coarse where nothing changes.
 * It is made once per wallpaper, away from the screen, so while drawing the graphics chip only has to move the points.
 */
final class Mesh {
  /** Points on the finest net, and how many of them one coarse field is wide. */
  private static final int X = 256, Y = 144, TOP = 8, ROW = X + 1;
  /** Eight bytes per point: place in the picture, depth, character, and which way the surface looks. */
  final ByteBuffer points; final ShortBuffer index; final int count, size;

  /** px holds the depth map, red for near and green for the character. Null makes a flat picture. */
  Mesh(int[] px, int w, int h) {
    float[] g = new float[ROW * (Y + 1)], m = new float[g.length]; for (int y = 0; y <= Y; y++) for (int x = 0; x <= X; x++) { g[y * ROW + x] = px == null ? .5f : at(px, w, h, x / (float) X, y / (float) Y, 16); m[y * ROW + x] = px == null ? 0 : at(px, w, h, x / (float) X, y / (float) Y, 8); }
    byte[] leaf = null; int n = 0; for (float k = 1; k < 9; k *= 1.35f) { leaf = split(g, k); n = triangles(leaf, null, null, null); if (n <= 7000) break; } // very detailed pictures get a slightly coarser net
    int[] name = new int[g.length]; int[] used = {0}; ShortBuffer i = ByteBuffer.allocateDirect(n * 6).order(ByteOrder.nativeOrder()).asShortBuffer(); triangles(leaf, g, i, (at) -> { if (name[at] == 0) name[at] = ++used[0]; return name[at] - 1; });
    size = used[0]; ByteBuffer b = ByteBuffer.allocateDirect(size * 8).order(ByteOrder.nativeOrder()); for (int at = 0; at < name.length; at++) if (name[at] > 0) {
      int x = at % ROW, y = at / ROW, o = (name[at] - 1) * 8; float dx = g[y * ROW + Math.min(X, x + 2)] - g[y * ROW + Math.max(0, x - 2)], dy = g[Math.min(Y, y + 2) * ROW + x] - g[Math.max(0, y - 2) * ROW + x], nx = -dx * 5, ny = -dy * 5, l = (float) Math.sqrt(nx * nx + ny * ny + 1);
      b.putShort(o, (short) Math.round(x * 65535f / X)); b.putShort(o + 2, (short) Math.round(y * 65535f / Y)); b.put(o + 4, unit(g[at])); b.put(o + 5, unit(m[at])); b.put(o + 6, unit(nx / l * .5f + .5f)); b.put(o + 7, unit(ny / l * .5f + .5f));
    }
    points = b; count = n * 3; i.position(0); index = i;
  }
  private static byte unit(float v) { return (byte) Math.round(Math.max(0, Math.min(1, v)) * 255); }
  private static float at(int[] px, int w, int h, float u, float v, int shift) {
    float x = Math.max(0, Math.min(w - 1.001f, u * w - .5f)), y = Math.max(0, Math.min(h - 1.001f, v * h - .5f)); int i = (int) x, j = (int) y, o = j * w + i; float a = x - i, b = y - j;
    return ((px[o] >> shift & 255) * (1 - a) * (1 - b) + (px[o + 1] >> shift & 255) * a * (1 - b) + (px[o + w] >> shift & 255) * (1 - a) * b + (px[o + w + 1] >> shift & 255) * a * b) / 255f;
  }

  /** For every fine field: how wide the field is that covers it. Neighbours never differ by more than one step, so there are no cracks. */
  private static byte[] split(float[] g, float k) {
    byte[] s = new byte[X * Y]; for (int y = 0; y < Y; y += TOP) for (int x = 0; x < X; x += TOP) cut(g, s, x, y, TOP, k);
    for (boolean more = true; more; ) { more = false; for (int y = 0; y < Y; y++) for (int x = 0; x < X; x++) { int a = s[y * X + x]; if (x + 1 < X) more |= calm(s, x, y, a, x + 1, y); if (y + 1 < Y) more |= calm(s, x, y, a, x, y + 1); } }
    return s;
  }
  private static boolean calm(byte[] s, int x, int y, int a, int x2, int y2) { int b = s[y2 * X + x2]; if (a > 2 * b) { half(s, x / a * a, y / a * a, a); return true; } if (b > 2 * a) { half(s, x2 / b * b, y2 / b * b, b); return true; } return false; }
  private static void half(byte[] s, int x, int y, int n) { fill(s, x, y, n, n / 2); }
  private static void fill(byte[] s, int x, int y, int n, int v) { for (int j = y; j < y + n; j++) for (int i = x; i < x + n; i++) s[j * X + i] = (byte) v; }
  private static void cut(float[] g, byte[] s, int x, int y, int n, float k) {
    float a = g[y * ROW + x], b = g[y * ROW + x + n], c = g[(y + n) * ROW + x], e = g[(y + n) * ROW + x + n], off = 0; for (int j = 0; j <= n && n > 1; j++) for (int i = 0; i <= n; i++) { float p = i / (float) n, r = j / (float) n; off = Math.max(off, Math.abs(g[(y + j) * ROW + x + i] - (a * (1 - p) + b * p) * (1 - r) - (c * (1 - p) + e * p) * r)); }
    if (off < .016f * k) { fill(s, x, y, n, n); return; } /* one flat piece is close enough */ int q = n / 2; cut(g, s, x, y, q, k); cut(g, s, x + q, y, q, k); cut(g, s, x, y + q, q, k); cut(g, s, x + q, y + q, q, k);
  }

  private interface Name { int of(int at); }
  /** Counts the triangles, or writes them down when out is given. */
  private static int triangles(byte[] s, float[] g, ShortBuffer out, Name name) {
    int t = 0; int[] ring = new int[8]; for (int y = 0; y < Y; y++) for (int x = 0; x < X; x++) {
      int n = s[y * X + x]; if (x % n != 0 || y % n != 0) continue; int a = y * ROW + x, h = n / 2, k = 0; boolean up = y > 0 && s[(y - 1) * X + x] < n, right = x + n < X && s[y * X + x + n] < n, down = y + n < Y && s[(y + n) * X + x] < n, left = x > 0 && s[y * X + x - 1] < n;
      ring[k++] = a; if (up) ring[k++] = a + h; ring[k++] = a + n; if (right) ring[k++] = a + n + h * ROW; ring[k++] = a + n + n * ROW; if (down) ring[k++] = a + h + n * ROW; ring[k++] = a + n * ROW; if (left) ring[k++] = a + h * ROW; t += k == 4 ? 2 : k; if (out == null) continue;
      if (k == 4) { boolean turn = Math.abs(g[ring[0]] - g[ring[2]]) > Math.abs(g[ring[1]] - g[ring[3]]); int[] q = turn ? new int[]{1, 2, 3, 1, 3, 0} : new int[]{0, 1, 2, 0, 2, 3}; for (int i : q) out.put((short) name.of(ring[i])); }
      else { int c = a + h + h * ROW; for (int i = 0; i < k; i++) { out.put((short) name.of(c)); out.put((short) name.of(ring[i])); out.put((short) name.of(ring[(i + 1) % k])); } }
    }
    return t;
  }
}
