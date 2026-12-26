package com.dogonloop.playerone;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import java.util.*;
/** The full music screen: song, progress and lyrics. Scene draws the moving colours and the cover behind it. */
final class Sing extends Part {
  private static final int B = 5; private Music m; private long seen, opened; private String id = "", asked = ""; private Lyrics words; private boolean known; private float ly; private final Map<String, Lyrics> kept = new HashMap<>(); private StaticLayout title; private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  Sing(Ui u) { super(u); big.setColor(-1); big.setTypeface(Type.bold); big.setTextSize(44 * d); }
  /** Karaoke: one large line in the middle that lights up while it is sung. */ boolean stage; private float stg; private Lyrics bigOf; private StaticLayout[] bigs; private float[] ky, kg; private final TextPaint huge = new TextPaint(Paint.ANTI_ALIAS_FLAG); boolean karaoke() { return open && stage && words != null; }
  boolean singing() { return open && words != null && u.hub.on(Hub.WORDS); }
  long position(Music x) { if (x != m) { m = x; seen = SystemClock.elapsedRealtime(); } long p = Math.max(0, x.pos + (x.playing ? SystemClock.elapsedRealtime() - seen : 0)); return x.len > 0 ? Math.min(p, x.len) : p; }
  @Override void open() { super.open(); opened = SystemClock.uptimeMillis(); }
  private void look() { Music s = u.hub.song; if (s == null) return; position(s); String n = s.id(); if (!n.equals(id)) { id = n; title = null; words = kept.get(n); known = kept.containsKey(n); } if (open && !known && !n.equals(asked)) { asked = n; new Thread(() -> { Lyrics l = Lyrics.load(s.title, s.artist, s.album, s.len, d); u.hub.ui.post(() -> { if (kept.size() > 30) kept.clear(); kept.put(n, l); if (l != null) u.hub.won.win("sing"); if (n.equals(id)) { words = l; known = true; } u.layers.poke(); }); }).start(); } }
  @Override void paint(Layers l, float dt, float a) {
    look(); if (u.hub.song == null && open) { close(); return; } if (m == null) return; ly = near(ly, singing() ? 1 : 0, 7, dt); stg = near(stg, karaoke() ? 1 : 0, 6, dt); float all = clamp(vis.v * 2 - 1) * (open ? 1 : a); if (all < .01f) return; long age = SystemClock.uptimeMillis() - opened; if (age < 6000) u.soft(l, (words != null ? "Up  lyrics " + (u.hub.on(Hub.WORDS) ? "off" : "on") : known ? "No timed lyrics for this song" : "Looking for lyrics") + (words != null ? "     Down  karaoke" + (stage ? " off" : "") : "") + "     OK  " + (m.playing ? "pause" : "play") + "     Left, Right  songs     Back  home", 13, Type.medium, 912, 38, -1, all * .75f * Math.min(1, (6000 - age) / 600f), Layers.RIGHT, 0);
    long pos = position(m); if (stg > .01f) stage(l, all * stg, pos, dt); all *= clamp(1 - stg * 1.6f); if (all < .01f) return; float s = all * clamp(ly * 2 - 1); if (s > 0) sing(l, s, pos, dt); s = all * clamp(1 - ly * 2); if (s == 0) return; float x = 428, w = Ui.W - x - 52;
    if (title == null) { title = new StaticLayout(m.title, big, (int) (w * d), Layout.Alignment.ALIGN_NORMAL, .95f, 0, false); if (title.getLineCount() > 3) title = new StaticLayout(m.title.substring(0, title.getLineEnd(2) - 1).trim() + "\u2026", big, (int) (w * d), Layout.Alignment.ALIGN_NORMAL, .95f, 0, false); }
    float h = title.getHeight() / d, y = 280 - (h + 104) / 2; l.layout(5, title, x * d, Math.round(y * d), s, 1); y += h + 28; u.text(l, m.artist, 22, Type.medium, x, y, -1, s * .92f, Layers.LEFT, w); y += 26; u.text(l, m.album, 16, Type.regular, x, y, -1, s * .75f, Layers.LEFT, w); y += 34; bar(l, x, y, w, 13, pos, s);
  }
  private StaticLayout large(Lyrics q, int i) { if (bigs[i] == null) { huge.setColor(-1); huge.setTypeface(Type.bold); String s = q.line[i].getText().toString(); huge.setTextSize((s.length() > 70 ? 38 : 48) * d); bigs[i] = new StaticLayout(s, huge, (int) (872 * d), Layout.Alignment.ALIGN_CENTER, 1, 0, false); } return bigs[i]; }
  private void stage(Layers l, float a, long pos, float dt) {
    Lyrics q = words; if (q == null) return; int n = q.now(pos), c = q.line.length; if (bigOf != q) { bigOf = q; bigs = new StaticLayout[c]; ky = new float[c]; kg = new float[c]; Arrays.fill(ky, 1e6f); } float mid = 236 * d, x0 = 44 * d; if (n != q.was) { if (q.was > -2 && n >= 0 && !q.rest(n)) u.scene.wave(.8f); q.was = n; } l.glow(480 * d, 240 * d, 760 * d, u.accent, a * .13f, 0);
    float down = mid; for (int i = Math.max(0, n - 1); i <= Math.min(c - 1, n + 3); i++) {
      StaticLayout b = large(q, i); boolean on = i == n; float want = on ? 1 : .56f; kg[i] = near(kg[i], on ? 1 : 0, 8, dt); float s = mix(.56f, 1, kg[i]), h = b.getHeight(), to; if (i < n) to = mid - h * .5f - 120 * d; else if (on) { to = mid - h / 2; down = mid + h / 2 + 34 * d; } else { if (n < 0 && i == 0) down = mid + 20 * d; to = down - h * (1 - want) / 2; down += h * want + 20 * d; } if (ky[i] > 9e5f) ky[i] = to + 50 * d; ky[i] = near(ky[i], to, 9, dt); float al = a * (i < n ? kg[i] : on ? 1 : i == n + 1 ? .52f : i == n + 2 ? .24f : .08f), x = x0 + b.getWidth() * (1 - s) / 2; if (!on) al *= clamp((462 * d - ky[i] - h * (1 + s) / 2) / (26 * d)); if (al < .01f) continue;
      if (q.rest(i)) { long end = i + 1 < c ? q.at[i + 1] : q.at[i] + 4000; float part = clamp((pos - q.at[i]) / (float) Math.max(1, end - q.at[i] - 200)); if (!on && i != n + 1) continue; for (int m = 0; m < 3; m++) { float f = on ? clamp(part * 3 - m) : 0, r = on ? 10 + 2 * (float) Math.sin(u.time * 2.4f - m * .7f) : 5; u.box(l, 480 + (m - 1) * 44 - r, ky[i] / d + h / d / 2 - r, 2 * r, 2 * r, r, Ui.blend(-1, u.accent, f), al * (.3f + .7f * f)); } continue; }
      if (!on) { l.layout(11, b, x, ky[i], al, s); continue; } l.layout(11, b, x, ky[i], al * .40f, s); long end = i + 1 < c ? q.at[i + 1] : q.at[i] + 5000; int len = Math.max(1, b.getText().length()); float dur = Math.min(end - q.at[i] - 80, Math.max(900, len * 95 + 450)), done = clamp((pos + 60 - q.at[i]) / Math.max(300, dur)) * len;
      for (int r = 0; r < b.getLineCount(); r++) { int f = b.getLineStart(r), e = b.getLineEnd(r); float k = clamp((done - f) / Math.max(1, e - f)); if (k <= 0) break; float lx = x + b.getLineLeft(r) * s, w = b.getLineWidth(r) * s * k, ty = ky[i] + h * (1 - s) / 2 + b.getLineTop(r) * s, th = (b.getLineBottom(r) - b.getLineTop(r)) * s; l.clip(lx - 4 * d, ty, w + 4 * d, th); l.layout(11, b, x, ky[i], al, s); l.unclip(); if (k < 1) l.glow(lx + w, ty + th / 2, th * 1.3f, u.accent, al * .5f, 0); }
    }
    u.text(l, m.title + (m.artist == null ? "" : "  \u00B7  " + m.artist), 14, Type.medium, 480, 478, -1, a * .8f, Layers.CENTRE, 600); if (m.len > 0) { u.box(l, 330, 494, 300, 4, 2, 0x40FFFFFF, a); u.box(l, 330, 494, Math.max(4, 300f * pos / m.len), 4, 2, u.accent, a); }
  }
  private void bar(Layers l, float x, float y, float w, float size, long pos, float a) { if (m.len <= 0) return; u.box(l, x, y, w, 4, 2, 0x40FFFFFF, a); u.box(l, x, y, Math.max(4, w * pos / m.len), 4, 2, -1, a); u.text(l, Island.time(pos), size, Type.regular, x, y + 24, -1, a * .82f); u.text(l, m.playing ? Island.time(m.len) : "Paused", size, Type.regular, x + w, y + 24, -1, a * .82f, Layers.RIGHT, 0); }
  /** Small song details on the left, lyrics moving with the song on the right. */
  private void sing(Layers l, float a, long pos, float dt) {
    u.text(l, m.title, 20, Type.bold, 58, 371, -1, a, Layers.LEFT, 236); u.text(l, m.artist, 15, Type.regular, 58, 393, -1, a * .84f, Layers.LEFT, 236); bar(l, 58, 411, 236, 12, pos, a); Lyrics q = words; if (q == null) return; float H = Ui.H * d, mid = H * .47f; int n = q.now(pos), f = Math.max(0, n); float want = q.top[f] + q.line[f].getHeight() / 2f; if (n != q.was) { if (q.was > -2 && n >= 0 && !q.rest(n)) u.scene.wave(.6f); q.was = n; }
    for (int i = 0; i < q.line.length; i++) { // every line hangs on its own spring; the further down, the later it follows
      float to = q.top[i] - want; if (!q.set || Math.abs(q.y[i] - to) > 1500 * d / 2) { q.y[i] = to; q.v[i] = 0; } int far = i - f; float k = far <= 0 ? 95 : 95 / (1 + .16f * far), z = 1.84f * (float) Math.sqrt(k), h = dt / 2; for (int m = 0; m < 2; m++) { q.v[i] += (k * (to - q.y[i]) - z * q.v[i]) * h; q.y[i] += q.v[i] * h; } q.glow[i] += ((i == n ? 1 : 0) - q.glow[i]) * (1 - (float) Math.exp(-dt * (i == n ? 7 : 5)));
      float high = q.line[i].getHeight(), top = mid + q.y[i]; if (top + high < 0 || top > H) continue; float edge = 1 - clamp((Math.abs(top + high / 2 - mid) - 165 * d) / (100 * d)), dim = i < n ? .26f : Math.abs(far) == 1 ? .48f : .36f; if (edge < .01f) continue;
      if (q.rest(i)) { long end = i + 1 < q.at.length ? q.at[i + 1] : q.at[i] + 4000; float part = clamp((pos - q.at[i]) / (float) Math.max(1, end - q.at[i] - 300)); for (int m = 0; m < 3; m++) { float on = i == n ? clamp(part * 3 - m) : 0, r = 4.5f + (i == n ? .8f * (float) Math.sin(u.time * 2.4f - m * .7f) : 0); u.box(l, 362 + m * 17 - r, top / d + 17 - r, 2 * r, 2 * r, r, -1, a * edge * (.26f + .74f * on) * (.6f + .4f * q.glow[i])); } continue; }
      l.layout(9, q.line[i], 356 * d, top, a * edge * (dim + (1 - dim) * q.glow[i]), .9f + .1f * q.glow[i]);
    } q.set = true;
  }
  @Override void key(int k, int n) { if (n > 0) return; if (k == Ui.BACK) close(); else if (k == Ui.OK) u.hub.toggle(); else if (k == Ui.UP) { u.hub.turn(Hub.WORDS, 1); opened = SystemClock.uptimeMillis(); } else if (k == Ui.DOWN && words != null) { stage = !stage; opened = SystemClock.uptimeMillis(); u.sounds.tick(); } else if (k == Ui.LEFT) u.hub.skip(-1); else if (k == Ui.RIGHT) u.hub.skip(1); else opened = SystemClock.uptimeMillis(); }
  /** Rounded cover with its shadow, drawn once per song so every frame is a single picture. */
  static Bitmap bake(Bitmap b, float d) {
    float s = 290 * d, m = 40 * d; int n = Math.round(s + 2 * m); Bitmap o = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(o); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); q.setColor(0x10000000);
    for (int i = 5; i > 0; i--) { float g = i * 6 * d; c.drawRoundRect(m - g, m - g + 8 * d, m + s + g, m + s + g + 8 * d, 16 * d + g, 16 * d + g, q); }
    Bitmap src = "HARDWARE".equals(String.valueOf(b.getConfig())) ? b.copy(Bitmap.Config.ARGB_8888, false) : b; BitmapShader sh = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix x = new Matrix(); x.setRectToRect(new RectF(0, 0, src.getWidth(), src.getHeight()), new RectF(m, m, m + s, m + s), Matrix.ScaleToFit.FILL); sh.setLocalMatrix(x);
    q.setColor(Color.BLACK); q.setShader(sh); c.drawRoundRect(m, m, m + s, m + s, 18 * d, 18 * d, q); return o;
  }
  /** Base colour first, then five colours by how much of the cover they fill and how vivid they are. */
  static int[] palette(Bitmap b) {
    int[] out = new int[B + 1];
    Bitmap s = Bitmap.createScaledBitmap("HARDWARE".equals(String.valueOf(b.getConfig())) ? b.copy(Bitmap.Config.ARGB_8888, false) : b, 40, 40, true); int n = 28; float[][] a = new float[n][5]; float[] h = new float[3]; float ar = 0, ag = 0, ab = 0;
    for (int y = 0; y < 40; y++) for (int x = 0; x < 40; x++) {
      int c = s.getPixel(x, y); Color.colorToHSV(c, h); int k = h[1] < .16f ? 24 + Math.min(3, (int) (h[2] * 4)) : (int) (h[0] / 15) % 24; float w = h[1] < .16f ? .03f : .01f + h[1] * h[1] * h[2] * 2; // vivid colours win over the big dull areas
      a[k][0] += w; a[k][1] += w * Color.red(c); a[k][2] += w * Color.green(c); a[k][3] += w * Color.blue(c); ar += Color.red(c); ag += Color.green(c); ab += Color.blue(c);
    }
    Arrays.sort(a, (x, y) -> Float.compare(y[0], x[0])); int have = 0; while (have < B && a[have][0] > a[0][0] * .1f) have++; have = Math.max(1, have);
    for (int i = 0; i < B; i++) {
      float[] q = a[i % have]; Color.colorToHSV(Color.rgb((int) (q[1] / q[0]), (int) (q[2] / q[0]), (int) (q[3] / q[0])), h);
      if (h[1] > .16f) { h[1] = Math.min(1, Math.max(.62f, h[1] * 1.35f)); h[2] = Math.max(i == 0 ? .78f : .55f, Math.min(.95f, h[2] * 1.5f)); if (i >= have) h[2] *= .62f; } else h[2] = Math.max(.3f, Math.min(.7f, h[2]));
      out[i + 1] = Color.HSVToColor(h);
    }
    out[0] = Color.rgb((int) (Color.red(out[1]) * .2f + ar / 1600 * .12f), (int) (Color.green(out[1]) * .2f + ag / 1600 * .12f), (int) (Color.blue(out[1]) * .2f + ab / 1600 * .12f));
    return out;
  }
  static int accent(int c) { float[] h = new float[3]; Color.colorToHSV(c, h); h[2] = .98f; h[1] = Math.min(h[1], .68f); return Color.HSVToColor(h); }
}
