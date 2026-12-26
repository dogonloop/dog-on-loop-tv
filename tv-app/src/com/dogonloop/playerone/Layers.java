package com.dogonloop.playerone;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.nio.ByteBuffer;
import java.util.*;
/**
 * The pencil: collects everything the interface wants to show this frame and hands it to Scene.
 * Text, icons, rounded corners and soft shadows are drawn once in white onto shared sheets and then only stretched and coloured,
 * so a full screen of menus costs the graphics chip almost nothing.
 */
final class Layers implements Choreographer.FrameCallback {
  static final int PIC = 0, INK = 1, BOX = 2, RING = 3, GLASS = 4, SHADE = 5, CARD = 6, GLOW = 7, CUT = 8, SPARK = 9, MAX = 560, F = 9, SIDE = 1024;
  interface Painter { /** Returns true while anything moves. */ boolean paint(Layers l, float dt); }
  interface Draw { void on(Canvas c); }
  /** A picture on the graphics chip, or a white shape on a shared sheet. */
  static final class Tex { volatile int id; volatile Bitmap up; int w, h, x, y; long used, born; boolean own; Sheet sheet; float base, grow, inset, res = 1; }
  /** A big texture shared by many small white shapes. */
  static final class Sheet {
    volatile int id; final int w, h; final boolean solo; long used; private int rows, top; private final int[] rx = new int[128], ry = new int[128], rh = new int[128]; Sheet(int w, int h, boolean solo) { this.w = w; this.h = h; this.solo = solo; }
    /** Finds a free place, on a shelf of about the right height. */
    boolean take(Tex t, int tw, int th) {
      int best = -1; for (int i = 0; i < rows; i++) if (rh[i] >= th && rh[i] <= th + th / 3 + 6 && rx[i] + tw <= w && (best < 0 || rh[i] < rh[best])) best = i;
      if (best < 0) { int q = th + 7 & ~7; if (top + q > h || rows == rx.length) return false; best = rows++; ry[best] = top; rh[best] = q; top += q; } t.x = rx[best] + 1; t.y = ry[best] + 1; t.sheet = this; rx[best] += tw; return true;
    }
  }
  static final class Frame { int n, clips, serial; final Tex[] tex = new Tex[MAX * 3]; final int[] kind = new int[MAX], colour = new int[MAX], clip = new int[MAX]; final float[] f = new float[MAX * F], box = new float[96 * 4]; }

  private final Scene scene; private final Painter painter; final float d; private final Map64 all = new Map64(); private Frame out = new Frame(); private boolean on; private int quiet, beat, serial, clip; private long now, spent, before, last; float W = 1920, H = 1080;
  private final TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); private final Paint.FontMetricsInt fm = new Paint.FontMetricsInt(); private final List<Sheet> sheets = new ArrayList<>(), dying = new ArrayList<>(); private Sheet sheet;
  // where the current group is, how big and how visible
  private final float[] sx = new float[24], sy = new float[24], ss = new float[24], sa = new float[24]; private int depth; private float gx, gy, gs = 1, ga = 1;

  Layers(Scene s, Painter p, float d) { scene = s; painter = p; this.d = d; }
  void run(boolean b) { if (b && !on) Choreographer.getInstance().postFrameCallback(this); on = b; quiet = 0; last = 0; }
  /** Something happened, so draw at full speed again. */
  void poke() { quiet = 0; }
  @Override public void doFrame(long t) {
    if (!on) return; Choreographer.getInstance().postFrameCallback(this); beat++; if (quiet > 30 && beat % 6 != 0) return; // nothing is moving: look less often
    float dt = last == 0 ? .0167f : Math.min(.05f, (t - last) / 1e9f); last = t; now = t; spent = 0; Frame o = out; o.n = 0; o.clips = 1; clip = 0; depth = 0; gx = gy = 0; gs = ga = 1; boolean moving = painter.paint(this, dt);
    long sum = o.n; for (int i = 0; i < o.n; i++) { Tex x = o.tex[i * 3]; sum = sum * 31 + (x == null ? 0 : System.identityHashCode(x)) + o.colour[i]; for (int k = i * F, e = k + F; k < e; k++) sum = sum * 31 + Float.floatToRawIntBits(o.f[k]); }
    if (sum != before || moving || spent > 0) quiet = 0; else quiet++; before = sum; o.serial = ++serial; out = scene.submit(o); if (beat % 240 == 0) tidy();
  }
  private void tidy() {
    for (Sheet s : dying) scene.drop(s); dying.clear(); all.clean(t -> { if (t.sheet == null ? now - t.used < 40_000_000_000L : t.sheet.solo ? now - t.used < 25_000_000_000L : sheets.contains(t.sheet)) return true; if (t.sheet == null) scene.drop(t); else if (t.sheet.solo) dying.add(t.sheet); return false; });
    for (int i = sheets.size() - 1; i >= 0; i--) if (sheets.get(i) != sheet && now - sheets.get(i).used > 40_000_000_000L) retire(sheets.get(i));
  }
  /** Its shapes are drawn again on the newest sheet when they are needed. The old one stays a moment, because a frame may still use it. */
  private void retire(Sheet s) { sheets.remove(s); dying.add(s); all.clean(t -> t.sheet != s); }
  /** The graphics chip lost everything, so draw it all again. */
  void forget() { all.clear(); sheets.clear(); dying.clear(); sheet = null; poke(); }

  // ---- groups
  void push(float dx, float dy, float s, float px, float py, float a) { sx[depth] = gx; sy[depth] = gy; ss[depth] = gs; sa[depth++] = ga; gx += (px * (1 - s) + dx) * gs; gy += (py * (1 - s) + dy) * gs; gs *= s; ga *= Math.max(0, Math.min(1, a)); }
  void push(float dx, float dy, float a) { push(dx, dy, 1, 0, 0, a); }
  void pop() { gx = sx[--depth]; gy = sy[depth]; gs = ss[depth]; ga = sa[depth]; }
  float alpha() { return ga; }

  // ---- shapes; sizes in real pixels
  private void add(int kind, Tex t, Tex m, Tex l, float x, float y, float w, float h, float a, float r, int c, float p, float q, float k, float over) {
    a *= ga; Frame o = out; if (a < .004f || o.n >= MAX) return; x = gx + x * gs; y = gy + y * gs; w *= gs; h *= gs; over *= gs; if (kind < CUT) { if (x > W + over || y > H + over || x + w < -over || y + h < -over) return; if (clip > 0) { int z = clip * 4; if (x - over >= o.box[z + 2] || y - over >= o.box[z + 3] || x + w + over <= o.box[z] || y + h + over <= o.box[z + 1]) return; } }
    int i = o.n++; o.kind[i] = kind; o.tex[i * 3] = t; o.tex[i * 3 + 1] = m; o.tex[i * 3 + 2] = l; o.colour[i] = c; o.clip[i] = clip; float[] f = o.f; i *= F; f[i] = x; f[i + 1] = y; f[i + 2] = w; f[i + 3] = h; f[i + 4] = Math.min(1, a); f[i + 5] = r * gs; f[i + 6] = p; f[i + 7] = q; f[i + 8] = gs * k;
  }
  void box(float x, float y, float w, float h, float r, int c, float a) { if (w > 0 && h > 0) add(BOX, null, mask(CORNER, Math.min(r, Math.min(w, h) / 2), 0), null, x, y, w, h, a * Color.alpha(c) / 255f, r, c, 0, 0, 1, 1); }
  /** The highlight around what is selected, in the style of the wallpaper. */
  void aura(float x, float y, float w, float h, float r, int c, float a) { add(RING, null, null, null, x, y, w, h, a, r, c, 1, 0, 1, 30 * d); }
  void ring(float x, float y, float w, float h, float r, int c, float a) { add(RING, null, null, null, x, y, w, h, a, r, c, 0, 0, 1, 30 * d); }
  /** Frosted glass. The colour's own alpha says how much it covers the blurred background. */
  void glass(float x, float y, float w, float h, float r, int c, float a) { if (w > 1 && h > 1) { r = Math.min(r, Math.min(w, h) / 2); add(GLASS, mask(HALO, r, 0), mask(CORNER, r, 0), mask(LINE, r, 0), x, y, w, h, a, r, c, 0, 0, 1, 20 * d); } }
  void shade(float x, float y, float w, float h, float r, int c, float a, float soft) { r = Math.min(r, Math.min(w, h) / 2); float s = Math.max(4, Math.round(soft / 4) * 4); add(SHADE, null, mask(SOFT, r, s), null, x, y, w, h, a, r, c, soft, 0, soft / s, soft); }
  /** Additive light: a soft ball, or a ring when hollow is above 0. */
  void glow(float cx, float cy, float size, int c, float a, float hollow) { add(GLOW, null, hollow > 0 ? null : mask(BALL, 0, 0), null, cx - size / 2, cy - size / 2, size, size, a, 0, c, hollow, 0, 1, 0); }
  void card(Tex t, float x, float y, float w, float h, float r, float a, float shine, float turn) { if (t != null) add(CARD, t, mask(CORNER, r, 0), mask(LINE, r, 0), x, y, w, h, a, r, -1, shine, turn, 1, 4); }
  void pic(Tex t, float x, float y, float w, float h, float r, int c, float a) { if (t == null) return; if (t.sheet != null) add(INK, t, null, null, x, y, w, h, a, 0, c, 0, 0, 1, 0); else add(PIC, t, mask(CORNER, r, 0), null, x, y, w, h, a, r, c, 0, 0, 1, 1); }
  /** Everything until unclip stays inside this box. It moves along with the current group. */
  void clip(float x, float y, float w, float h) { Frame o = out; if (o.clips * 4 >= o.box.length) return; clip = o.clips++; int i = clip * 4; o.box[i] = gx + x * gs; o.box[i + 1] = gy + y * gs; o.box[i + 2] = gx + (x + w) * gs; o.box[i + 3] = gy + (y + h) * gs; } void unclip() { clip = 0; }
  /** Everything drawn before this, inside the box, ends up behind the character in the wallpaper. */
  void cut(float x, float y, float w, float h, float a) { add(CUT, null, null, null, x, y, w, h, a, 0, 0, 0, 0, 1, 0); } void sparks() { add(SPARK, null, null, null, 0, 0, 1, 1, 1, 0, 0, 0, 0, 1, 0); }

  // ---- textures
  static long mix(long a, long b) { return (a ^ b) * 1099511628211L + (a >>> 29); }
  static long id(String s) { long h = 1469598103934665603L; for (int i = 0, n = s.length(); i < n; i++) h = (h ^ s.charAt(i)) * 1099511628211L; return h; }
  private Tex use(Tex t) { t.used = now; if (t.sheet != null) t.sheet.used = now; return t; }
  Tex have(long key) { Tex t = all.get(key); return t == null ? null : use(t); }
  private boolean tired() { if (spent > 7_000_000L) { spent++; return true; } return false; }
  /** A picture in colour. Null while this frame has no time left; it will be there a frame or two later. */
  Tex make(long key, float w, float h, Draw draw) {
    Tex t = all.get(key); if (t != null) return use(t); if (tired()) return null; long z = System.nanoTime(); t = new Tex(); t.w = Math.max(1, (int) Math.ceil(w)); t.h = Math.max(1, (int) Math.ceil(h)); Bitmap b = Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ARGB_8888); draw.on(new Canvas(b)); t.up = b; t.own = true; t.born = now; all.put(key, t); spent += Math.max(1, System.nanoTime() - z); return use(t);
  }
  Tex put(long key, Bitmap b) { Tex t = all.get(key); if (t == null) { t = new Tex(); t.w = b.getWidth(); t.h = b.getHeight(); t.up = b; t.born = now; all.put(key, t); spent++; } return use(t); }
  /** A white shape: only its transparency counts, the colour comes later. */
  Tex ink(long key, float w, float h, Draw draw) {
    Tex t = all.get(key); if (t != null) return use(t); if (tired()) return null; long z = System.nanoTime(); t = new Tex(); Bitmap b = sheet(t, (int) Math.ceil(w), (int) Math.ceil(h)); Canvas c = new Canvas(b); c.translate(1, 1); draw.on(c); t.up = b; all.put(key, t); spent += Math.max(1, System.nanoTime() - z); return use(t);
  }
  /** Finds a place on a sheet and returns the bitmap to draw on, with one empty pixel around it. */
  private Bitmap sheet(Tex t, int w, int h) {
    t.w = Math.max(1, w); t.h = Math.max(1, h); t.own = true; t.born = now; int bw = t.w + 5 & ~3, bh = t.h + 2;
    if (bw > SIDE || bh > 264) { t.sheet = new Sheet(bw, bh, true); t.x = t.y = 1; } else if (sheet == null || !sheet.take(t, bw, bh)) { sheet = new Sheet(SIDE, SIDE, false); sheet.used = now; sheets.add(sheet); sheet.take(t, bw, bh); if (sheets.size() > 5) { Sheet old = null; for (Sheet s : sheets) if (s != sheet && (old == null || s.used < old.used)) old = s; retire(old); } }
    return Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8);
  }
  /** 0 to 1 while a picture that just arrived fades in. */
  float fresh(Tex t) { return t == null ? 0 : Math.min(1, (now - t.born) / 260e6f); }
  void drop(long key) { Tex t = all.remove(key); if (t != null && t.sheet == null) scene.drop(t); }

  // ---- corners and shadows: one quarter is enough, it is mirrored and stretched to any size
  private static final int CORNER = 1, LINE = 2, SOFT = 3, HALO = 4, BALL = 5;
  private Tex mask(int type, float r, float soft) {
    int a = Math.round(r * 2); long key = mix(0x3A5CL + type, a * 65536L + (long) soft); Tex t = all.get(key); if (t != null) return use(t); float R = a / 2f; t = new Tex(); int n;
    if (type == BALL) { n = 96; t.grow = t.inset = 0; } else { t.res = type >= SOFT ? soft > 0 && soft < 20 ? .5f : .25f : 1; t.grow = type == SOFT ? .65f * soft + 1 / t.res : type == HALO ? 20 * d + 4 : 1; t.inset = type == SOFT ? Math.max(R, .35f * soft) + 1 / t.res : type == HALO ? R + 4 : (float) Math.ceil(R) + (type == LINE ? 2 * d : .5f); n = (int) Math.ceil((t.grow + t.inset) * t.res) + 1; }
    Bitmap b = sheet(t, n, n); int bw = b.getWidth(); byte[] p = new byte[b.getRowBytes() * b.getHeight()]; int row = b.getRowBytes();
    for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
      float v; if (type == BALL) { float q = Math.max(0, 1 - (float) Math.hypot(x + .5f - n / 2f, y + .5f - n / 2f) / (n / 2f)); v = (float) Math.pow(q, 2.2f); }
      else { float ex = R - ((x + .5f) / t.res - t.grow), ey = R - ((y + .5f) / t.res - t.grow), s = (ex > 0 && ey > 0 ? (float) Math.hypot(ex, ey) : Math.max(ex, ey)) - R; v = type == CORNER ? .5f - s : type == LINE ? 1 - Math.abs(s + .8f * d) / (.9f * d) : type == SOFT ? 1 - (s + .35f * soft) / soft : s <= 0 ? 1 : 1 - s / (20 * d); v = Math.max(0, Math.min(1, v)); if (type >= SOFT) v *= v; }
      p[(y + 1) * row + x + 1] = (byte) Math.round(v * 255);
    }
    b.copyPixelsFromBuffer(ByteBuffer.wrap(p)); t.up = b; all.put(key, t); return use(t);
  }

  // ---- text; y is the baseline
  static final int LEFT = 0, CENTRE = 1, RIGHT = 2; private static final int PAD = 3, SPREAD = 26, SMALL = 4;
  private void pen(float size, Typeface f) { pen.setTextSize(size * d); pen.setTypeface(f); pen.setColor(Color.WHITE); }
  private Tex line(long k, String s, float size, Typeface f, float max) {
    Tex t = all.get(k); if (t != null) return use(t); if (tired()) return null; pen(size, f); pen.getFontMetricsInt(fm); String q = max > 0 ? TextUtils.ellipsize(s, pen, max, TextUtils.TruncateAt.END).toString() : s; float w = pen.measureText(q), up = -fm.ascent + PAD; t = ink(k, w + 2 * PAD, up + fm.descent + PAD, c -> c.drawText(q, PAD, up, pen)); if (t != null) t.base = up; return t;
  }
  /** The soft dark cloud behind text that lies straight on a picture. Small and blurred, so it costs next to nothing. */
  private Tex cloud(long key, Tex of, Draw draw) {
    long k = mix(key, 0xC10DL); Tex t = all.get(k); if (t != null) return use(t); if (tired()) return null; long z = System.nanoTime(); int w = (of.w + 2 * SPREAD) / SMALL + 1, h = (of.h + 2 * SPREAD) / SMALL + 1; t = new Tex(); Bitmap b = sheet(t, w, h); Canvas c = new Canvas(b); c.translate(1, 1); c.scale(1f / SMALL, 1f / SMALL); c.translate(SPREAD, SPREAD); draw.on(c);
    int row = b.getRowBytes(), n = b.getHeight(); byte[] p = new byte[row * n], q = new byte[row * n]; b.copyPixelsToBuffer(ByteBuffer.wrap(p)); for (int i = 0; i < 3; i++) { blur(p, q, row, n, 1, row); blur(q, p, n, row, row, 1); } for (int i = 0; i < p.length; i++) p[i] = (byte) Math.min(255, (p[i] & 255) * 5 / 4);
    for (int x = 0; x < row; x++) p[x] = p[(n - 1) * row + x] = 0; for (int y = 0; y < n; y++) p[y * row] = p[y * row + w + 1] = 0; b.copyPixelsFromBuffer(ByteBuffer.wrap(p)); t.up = b; all.put(k, t); spent += System.nanoTime() - z; return use(t);
  }
  private static void blur(byte[] a, byte[] o, int n, int lines, int step, int next) { for (int j = 0; j < lines; j++) { int i0 = j * next, sum = 0; for (int i = 0; i < 2 && i < n; i++) sum += a[i0 + i * step] & 255; for (int i = 0; i < n; i++) { if (i + 2 < n) sum += a[i0 + (i + 2) * step] & 255; o[i0 + i * step] = (byte) (sum / 5); if (i >= 2) sum -= a[i0 + (i - 2) * step] & 255; } } }
  private void cloud(long key, Tex t, float x, float y, float a, Draw draw) { Tex s = cloud(key, t, draw); if (s != null) add(INK, s, null, null, x - SPREAD, y - SPREAD + 1.2f * d, s.w * SMALL, s.h * SMALL, a * .69f, 0, 0xFF000000, 0, 0, 1, 0); }
  /** One line. Returns its width. soft adds a shadow for text that lies straight on a picture. */
  float text(String s, float size, Typeface f, float x, float y, int c, float a, int align, float max, boolean soft) {
    if (s == null || s.isEmpty()) return 0; long k = mix(mix(mix(id(s), Float.floatToIntBits(size)), System.identityHashCode(f)), (long) max * 2); Tex t = line(k, s, size, f, max); if (t == null) return 0; float w = t.w - 2 * PAD, up = t.base;
    x = (align == LEFT ? x : align == RIGHT ? x - w : x - w / 2) - PAD; y -= up; if (gs == 1) { x = Math.round(gx + x) - gx; y = Math.round(gy + y) - gy; } a *= Color.alpha(c) / 255f; if (soft && a * ga > .004f) cloud(k, t, x, y, a, z -> { pen(size, f); z.drawText(max > 0 ? TextUtils.ellipsize(s, pen, max, TextUtils.TruncateAt.END).toString() : s, PAD, up, pen); }); add(INK, t, null, null, x, y, t.w, t.h, a, 0, c, 0, 0, 1, 0); return w;
  }
  float text(String s, float size, Typeface f, float x, float y, int c, float a) { return text(s, size, f, x, y, c, a, LEFT, 0, false); }
  private final Map<String, Float> widths = new HashMap<>();
  float width(String s, float size, Typeface f) { String k = s + size + System.identityHashCode(f); Float w = widths.get(k); if (w == null) { if (widths.size() > 400) widths.clear(); pen(size, f); widths.put(k, w = pen.measureText(s)); } return w; }
  /** Several lines, cut off with dots. y is the top. Returns the height. */
  float para(String s, float size, Typeface f, float x, float y, float width, int lines, int c, float a, boolean soft) {
    if (s == null || s.isEmpty()) return 0; long k = mix(mix(mix(id(s), Float.floatToIntBits(size) + 7), System.identityHashCode(f)), (long) width * 64 + lines * 2); Tex t = all.get(k); StaticLayout l = null;
    if (t == null) { if (tired()) return 0; StaticLayout m = l = lay(s, size, f, width, lines); t = ink(k, width + 2 * PAD, m.getHeight() + 2 * PAD, z -> { z.translate(PAD, PAD); m.draw(z); }); if (t == null) return 0; } else use(t);
    a *= Color.alpha(c) / 255f; if (gs == 1) { x = Math.round(gx + x) - gx; y = Math.round(gy + y) - gy; } if (soft && a * ga > .004f) { StaticLayout m = l; cloud(k, t, x - PAD, y - PAD, a, z -> { z.translate(PAD, PAD); (m == null ? lay(s, size, f, width, lines) : m).draw(z); }); } add(INK, t, null, null, x - PAD, y - PAD, t.w, t.h, a, 0, c, 0, 0, 1, 0); return t.h - 2 * PAD;
  }
  private StaticLayout lay(String s, float size, Typeface f, float width, int lines) { pen(size, f); return StaticLayout.Builder.obtain(s, 0, s.length(), new TextPaint(pen), (int) width).setLineSpacing(0, 1.12f).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build(); }
  /** Text blocks prepared by Lyrics. Scale grows from the left edge. */
  void layout(long id, StaticLayout l, float x, float y, float a, float s) {
    if (a < .01f || y > H || y + l.getHeight() < 0) return; Tex t = ink(mix(id, System.identityHashCode(l)), l.getWidth(), l.getHeight(), c -> { l.getPaint().setAlpha(255); l.draw(c); }); if (t != null) add(INK, t, null, null, x, y + t.h * (1 - s) / 2, t.w * s, t.h * s, a, 0, -1, 0, 0, 1, 0);
  }

  /** Finds a texture by its number without making garbage every frame. */
  private static final class Map64 {
    interface Keep { boolean keep(Tex t); } private long[] k = new long[1024]; private Tex[] v = new Tex[1024]; private int n;
    private int slot(long x) { int m = k.length - 1, i = (int) (x ^ x >>> 32) * 0x9E3779B1 >>> 8 & m; while (v[i] != null && k[i] != x) i = i + 1 & m; return i; }
    Tex get(long x) { return v[slot(x)]; }
    void put(long x, Tex t) { int i = slot(x); if (v[i] == null) n++; k[i] = x; v[i] = t; if (n * 2 > k.length) fill(k.length * 2, null); }
    void clean(Keep keep) { fill(k.length, keep); } void clear() { k = new long[1024]; v = new Tex[1024]; n = 0; }
    Tex remove(long x) { Tex t = get(x); if (t != null) clean(q -> q != t); return t; }
    private void fill(int size, Keep keep) { long[] a = k; Tex[] b = v; k = new long[size]; v = new Tex[size]; n = 0; for (int i = 0; i < a.length; i++) if (b[i] != null && (keep == null || keep.keep(b[i]))) { int j = slot(a[i]); k[j] = a[i]; v[j] = b[i]; n++; } }
  }
}
