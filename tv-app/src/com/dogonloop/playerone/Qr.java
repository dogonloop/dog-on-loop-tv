package com.dogonloop.playerone;
/** Minimal QR code, error level L, mask 0: version 3 up to 53 bytes for the phone link, version 5 up to 106 bytes for the Wi-Fi. */
final class Qr {
  static final int MOST = 106;
  static boolean[][] make(String text) {
    byte[] in = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    if (in.length > MOST) throw new IllegalArgumentException("too long"); boolean big = in.length > 53; int N = big ? 37 : 29, D = big ? 108 : 55, E = big ? 26 : 15, A = N - 7;
    int[] cw = new int[D + E]; int[] bit = {0};
    put(cw, bit, 4, 4); put(cw, bit, in.length, 8); for (byte b : in) put(cw, bit, b & 255, 8);
    put(cw, bit, 0, Math.min(4, D * 8 - bit[0])); bit[0] = (bit[0] + 7) / 8 * 8;
    for (int i = bit[0] / 8, p = 0xEC; i < D; i++, p ^= 0xEC ^ 0x11) cw[i] = p;
    int[] g = new int[E]; g[E - 1] = 1; int root = 1;
    for (int i = 0; i < E; i++) { for (int j = 0; j < E; j++) { g[j] = mul(g[j], root); if (j + 1 < E) g[j] ^= g[j + 1]; } root = mul(root, 2); }
    int[] r = new int[E];
    for (int i = 0; i < D; i++) { int f = cw[i] ^ r[0]; System.arraycopy(r, 1, r, 0, E - 1); r[E - 1] = 0; for (int j = 0; j < E; j++) r[j] ^= mul(g[j], f); }
    System.arraycopy(r, 0, cw, D, E);
    boolean[][] m = new boolean[N][N], fix = new boolean[N][N];
    for (int i = 0; i < N; i++) { set(m, fix, 6, i, i % 2 == 0); set(m, fix, i, 6, i % 2 == 0); }
    int[][] c = {{3, 3}, {3, N - 4}, {N - 4, 3}};
    for (int[] a : c) for (int y = -4; y <= 4; y++) for (int x = -4; x <= 4; x++) {
      int d = Math.max(Math.abs(x), Math.abs(y)), yy = a[0] + y, xx = a[1] + x;
      if (yy >= 0 && yy < N && xx >= 0 && xx < N) set(m, fix, yy, xx, d != 2 && d != 4);
    }
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) set(m, fix, A + y, A + x, Math.max(Math.abs(x), Math.abs(y)) != 1);
    int data = 1 << 3, rem = data; for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >> 9) * 0x537);
    int fmt = (data << 10 | rem) ^ 0x5412;
    for (int i = 0; i <= 5; i++) set(m, fix, i, 8, bit(fmt, i));
    set(m, fix, 7, 8, bit(fmt, 6)); set(m, fix, 8, 8, bit(fmt, 7)); set(m, fix, 8, 7, bit(fmt, 8));
    for (int i = 9; i < 15; i++) set(m, fix, 8, 14 - i, bit(fmt, i));
    for (int i = 0; i < 8; i++) set(m, fix, 8, N - 1 - i, bit(fmt, i));
    for (int i = 8; i < 15; i++) set(m, fix, N - 15 + i, 8, bit(fmt, i));
    set(m, fix, N - 8, 8, true);
    int k = 0;
    for (int right = N - 1; right >= 1; right -= 2) {
      if (right == 6) right = 5;
      for (int v = 0; v < N; v++) for (int j = 0; j < 2; j++) {
        int x = right - j, y = ((right + 1) & 2) == 0 ? N - 1 - v : v;
        if (fix[y][x]) continue;
        boolean b = k < (D + E) * 8 && ((cw[k >> 3] >> (7 - (k & 7))) & 1) == 1; k++;
        m[y][x] = b ^ ((x + y) % 2 == 0);
      }
    }
    return m;
  }
  private static boolean bit(int v, int i) { return ((v >> i) & 1) == 1; }
  private static void set(boolean[][] m, boolean[][] f, int y, int x, boolean v) { m[y][x] = v; f[y][x] = true; }
  private static void put(int[] cw, int[] at, int v, int n) { for (int i = n - 1; i >= 0; i--, at[0]++) if (((v >> i) & 1) == 1) cw[at[0] >> 3] |= 128 >> (at[0] & 7); }
  private static int mul(int a, int b) { int z = 0; for (int i = 7; i >= 0; i--) { z = (z << 1) ^ ((z >> 7) * 0x11D); z ^= ((b >> i) & 1) * a; } return z; }
}
