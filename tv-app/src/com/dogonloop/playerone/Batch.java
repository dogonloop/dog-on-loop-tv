package com.dogonloop.playerone;
import android.opengl.GLES20;
import android.util.Log;
import java.nio.*;
import java.util.Arrays;
import static android.opengl.GLES20.*;
/**
 * Draws one frame of the menus in as few steps as possible. Text, icons, boxes, shadows and glows all read a shared white sheet,
 * so everything of that kind goes to the graphics chip together, and no pixel has to work out a rounded corner.
 * Pieces may change places in the queue as long as they don't overlap.
 */
final class Batch {
  interface Stop { /** Something that isn't a menu piece has to be drawn right here. */ void now(Layers.Frame f, int i); }
  private static final int INK = 0, PIC = 1, SHEEN = 2, GLASS = 3, RING = 4, HALO = 5, STOP = 6, KINDS = 6, VS = 9, OPS = 1900, MAXV = 30000, MAXI = 84000;
  private static final String V = "attribute vec3 p;attribute vec4 uv,c,e;uniform vec2 res;varying highp vec2 u,s;varying mediump vec4 k,x;void main(){u=uv.xy;s=uv.zw;k=c;x=e;gl_Position=vec4((p.x*res.x-1.)*p.z,(1.-p.y*res.y)*p.z,0.,p.z);}";
  private static final String M = "precision mediump float;uniform sampler2D m,a;varying highp vec2 u,s;varying mediump vec4 k,x;", SD = "precision highp float;uniform vec3 col,col2;uniform float al,r,px,x1,t;uniform vec2 hs;varying highp vec2 u;float sd(vec2 q,vec2 h,float r){vec2 e=abs(q)-h+r;return length(max(e,0.))+min(max(e.x,e.y),0.)-r;}";
  private static final String[] SRC = {
    M + "void main(){gl_FragColor=k*texture2D(m,u).a;}",
    M + "void main(){vec4 t=texture2D(a,s);gl_FragColor=vec4(t.rgb*k.rgb,t.a)*(k.a*texture2D(m,u).a);}",
    M + "void main(){vec4 t=texture2D(a,s);float g=max(0.,1.-abs(s.x-.28*s.y-x.z*2.04+.35)*4.5);gl_FragColor=vec4(t.rgb+g*g*.26,1.)*(k.a*texture2D(m,u).a);}",
    M + "void main(){gl_FragColor=vec4(mix(texture2D(a,s).rgb,k.rgb,k.a)+x.y,1.)*(x.x*texture2D(m,u).a);}",
    SD + "void main(){float s=sd(u,hs,r),e=abs(s+1.15*px)-1.15*px,l=clamp(.5-e,0.,1.),g=s>0.?exp(-s/(6.*px))*.55:0.;gl_FragColor=vec4(col*(l+g*(1.-l)),l)*al;}",
    SD + "void main(){float d=length(u)*2.;float g=smoothstep(x1*.55,x1,d)*smoothstep(1.,x1,d)+max(0.,1.-abs(d-x1)*46.)*.5;gl_FragColor=vec4(col*(g*al),0.);}"};

  private final float d; private final int[] prog = new int[KINDS]; private final int[][] un = new int[KINDS][]; private static final String[] UN = {"res", "col", "col2", "al", "r", "px", "x1", "t", "hs"}; private final int[] vbo = new int[3], ibo = new int[3]; private int turn;
  private final int[] vd = new int[MAXV * VS]; private final short[] id = new short[MAXI]; private int vn, in; private final IntBuffer vb = ByteBuffer.allocateDirect(MAXV * VS * 4).order(ByteOrder.nativeOrder()).asIntBuffer(); private final ShortBuffer ib = ByteBuffer.allocateDirect(MAXI * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
  // one entry per step: which piece, which part of it, where it is, and the next one drawn together with it
  private final int[] piece = new int[OPS], part = new int[OPS], next = new int[OPS]; private final float[] x0 = new float[OPS], y0 = new float[OPS], x1 = new float[OPS], y1 = new float[OPS]; private int no;
  // groups that go to the chip in one call
  private final long[] key = new long[OPS]; private final int[] type = new int[OPS], texA = new int[OPS], texM = new int[OPS], one = new int[OPS], last = new int[OPS], from = new int[OPS], till = new int[OPS]; private final float[] bx0 = new float[OPS], by0 = new float[OPS], bx1 = new float[OPS], by1 = new float[OPS]; private int nb, first; private int serial = -1; private boolean whole; int calls;
  private float W, H; private int soft;

  Batch(float d) { this.d = d; }
  /** A new graphics context: build the programs again. */
  /** The highlight of the current wallpaper: -1 is the simple one. */ volatile int style = -1, second = -1; private final int[] rp = new int[Rings.NAMES.length]; private final int[][] ru = new int[rp.length][]; private static final String[] RN = {"res", "c", "c2", "al", "r", "px", "t", "hs"}; private int noise;
  /** Gets a special highlight ready. False when this chip can't do it; then the simple ring is drawn. */
  private boolean special(Layers.Frame f, int i, float t) {
    int s = style; if (s < 0 || s >= rp.length || rp[s] < 0) return false;
    if (rp[s] == 0) {
      int p = glCreateProgram(); boolean good = true; for (int k = 0; k < 2; k++) { String q = k == 0 ? Rings.V : Rings.f(s); int h = glCreateShader(k == 0 ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER); glShaderSource(h, q); glCompileShader(h); int[] ok = new int[1]; glGetShaderiv(h, GL_COMPILE_STATUS, ok, 0); if (ok[0] == 0) { good = false; Log.e("Scene", "highlight " + Rings.NAMES[s] + ": " + glGetShaderInfoLog(h)); } glAttachShader(p, h); }
      glBindAttribLocation(p, 0, "p"); glBindAttribLocation(p, 1, "uv"); glLinkProgram(p); int[] ok = new int[1]; glGetProgramiv(p, GL_LINK_STATUS, ok, 0); if (!good || ok[0] == 0) { rp[s] = -1; return false; }
      rp[s] = p; ru[s] = new int[RN.length]; for (int k = 0; k < RN.length; k++) ru[s][k] = glGetUniformLocation(p, RN[k]); glUseProgram(p); glUniform1i(glGetUniformLocation(p, "a"), 2);
      if (noise == 0) { int[] x = new int[1]; glGenTextures(1, x, 0); noise = x[0]; glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, noise); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 64, 64, 0, GL_RGBA, GL_UNSIGNED_BYTE, Rings.noise()); glActiveTexture(GL_TEXTURE0); }
    }
    int o = i * Layers.F, c = f.colour[i], e = second; int[] u = ru[s]; glUseProgram(rp[s]); glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, noise); glActiveTexture(GL_TEXTURE0); glUniform2f(u[0], 2 / W, 2 / H); glUniform3f(u[1], (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f); glUniform3f(u[2], (e >> 16 & 255) / 255f, (e >> 8 & 255) / 255f, (e & 255) / 255f);
    glUniform1f(u[3], f.f[o + 4]); glUniform1f(u[4], f.f[o + 5]); glUniform1f(u[5], d); glUniform1f(u[6], t); glUniform2f(u[7], f.f[o + 2] / 2, f.f[o + 3] / 2); return true;
  }

  void made() {
    Arrays.fill(rp, 0); noise = 0;
    for (int i = 0; i < KINDS; i++) {
      int p = prog[i] = glCreateProgram(); for (int k = 0; k < 2; k++) { int s = glCreateShader(k == 0 ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER); glShaderSource(s, k == 0 ? V : SRC[i]); glCompileShader(s); int[] ok = new int[1]; glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0); if (ok[0] == 0) Log.e("Scene", glGetShaderInfoLog(s) + "\n" + (k == 0 ? V : SRC[i])); glAttachShader(p, s); }
      glBindAttribLocation(p, 0, "p"); glBindAttribLocation(p, 1, "uv"); glBindAttribLocation(p, 2, "c"); glBindAttribLocation(p, 3, "e"); glLinkProgram(p); un[i] = new int[UN.length]; for (int k = 0; k < UN.length; k++) un[i][k] = glGetUniformLocation(p, UN[k]); glUseProgram(p); glUniform1i(glGetUniformLocation(p, "m"), 0); glUniform1i(glGetUniformLocation(p, "a"), 1);
    }
    glGenBuffers(3, vbo, 0); glGenBuffers(3, ibo, 0); serial = -1;
  }

  /** softTex is the blurred background for the glass. When the frame is the same as last time, the finished points are used again. */
  void draw(Layers.Frame f, float t, int softTex, boolean ready, float w, float h, Stop stop) {
    W = w; H = h; soft = softTex; if (f.n == 0) { serial = -1; return; }
    if (serial != f.serial || !whole) {
      no = nb = first = vn = in = 0; for (int i = 0; i < f.n && no < OPS - 4; i++) collect(f, i); for (int b = 0; b < nb; b++) { from[b] = in; if (type[b] != STOP) for (int n = one[b]; n >= 0; n = next[n]) emit(f, piece[n], part[n]); till[b] = in; }
      turn = (turn + 1) % 3; glBindBuffer(GL_ARRAY_BUFFER, vbo[turn]); vb.clear(); vb.put(vd, 0, vn * VS).flip(); glBufferData(GL_ARRAY_BUFFER, vn * VS * 4, vb, GL_STREAM_DRAW); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo[turn]); ib.clear(); ib.put(id, 0, in).flip(); glBufferData(GL_ELEMENT_ARRAY_BUFFER, in * 2, ib, GL_STREAM_DRAW); serial = f.serial; whole = ready;
    }
    int now = -1, m = -1, a = -1; boolean bound = false; calls = nb;
    for (int b = 0; b < nb; b++) {
      if (type[b] == STOP) { if (bound) unbind(); bound = false; now = m = a = -1; stop.now(f, one[b]); continue; } if (till[b] <= from[b]) continue; if (!bound) { bind(); bound = true; }
      if (type[b] == RING && f.f[piece[one[b]] * Layers.F + 6] > .5f && special(f, piece[one[b]], t)) { glDrawElements(GL_TRIANGLES, till[b] - from[b], GL_UNSIGNED_SHORT, from[b] * 2); now = -1; continue; }
      if (type[b] != now) { now = type[b]; glUseProgram(prog[now]); glUniform2f(un[now][0], 2 / W, 2 / H); } if (now >= RING) one(f, piece[one[b]], un[now], t); else { if (now != INK && texA[b] != a) { a = texA[b]; glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, a); glActiveTexture(GL_TEXTURE0); } if (texM[b] != m) { m = texM[b]; glBindTexture(GL_TEXTURE_2D, m); } }
      glDrawElements(GL_TRIANGLES, till[b] - from[b], GL_UNSIGNED_SHORT, from[b] * 2);
    }
    if (bound) unbind();
  }
  private void bind() { glBindBuffer(GL_ARRAY_BUFFER, vbo[turn]); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo[turn]); for (int i = 1; i < 4; i++) glEnableVertexAttribArray(i); glVertexAttribPointer(0, 3, GL_FLOAT, false, 36, 0); glVertexAttribPointer(1, 4, GL_FLOAT, false, 36, 12); glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 36, 28); glVertexAttribPointer(3, 4, GL_UNSIGNED_BYTE, true, 36, 32); glActiveTexture(GL_TEXTURE0); }
  private void unbind() { for (int i = 1; i < 4; i++) glDisableVertexAttribArray(i); }
  private void one(Layers.Frame f, int i, int[] u, float t) { int o = i * Layers.F, c = f.colour[i]; glUniform3f(u[1], (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f); glUniform1f(u[3], f.f[o + 4]); glUniform1f(u[4], f.f[o + 5]); glUniform1f(u[5], d); glUniform1f(u[6], f.f[o + 6]); glUniform1f(u[7], t); glUniform2f(u[8], f.f[o + 2] / 2, f.f[o + 3] / 2); }

  // ---- what has to be drawn, and what can go together
  private static boolean on(Layers.Tex t) { return t != null && (t.sheet != null ? t.sheet.id != 0 && t.up == null : t.id != 0); }
  private void collect(Layers.Frame f, int i) {
    int o = i * Layers.F; float x = f.f[o], y = f.f[o + 1], w = x + f.f[o + 2], h = y + f.f[o + 3], k = f.f[o + 8]; Layers.Tex a = f.tex[i * 3], m = f.tex[i * 3 + 1], l = f.tex[i * 3 + 2];
    switch (f.kind[i]) {
      case Layers.CUT: case Layers.SPARK: key[nb] = -1; type[nb] = STOP; one[nb++] = i; first = nb; break;
      case Layers.INK: if (on(a)) op(f, INK, i, 0, 0, a.sheet.id, x, y, w, h); break;
      case Layers.BOX: case Layers.SHADE: if (on(m)) { float g = m.grow * k; op(f, INK, i, 0, 0, m.sheet.id, x - g, y - g, w + g, h + g); } break;
      case Layers.GLOW: if (f.f[o + 6] > 0) op(f, HALO, i, 0, 0, 0, x, y, w, h); else if (on(m)) op(f, INK, i, 0, 0, m.sheet.id, x, y, w, h); break;
      case Layers.GLASS: if (on(a)) { float g = a.grow * k; op(f, INK, i, 1, 0, a.sheet.id, x - g, y - g, w + g, h + g); } if (on(m)) op(f, GLASS, i, 0, soft, m.sheet.id, x - k, y - k, w + k, h + k); if (on(l)) op(f, INK, i, 2, 0, l.sheet.id, x, y, w, h); break;
      case Layers.PIC: if (on(a) && on(m)) op(f, PIC, i, 0, a.id, m.sheet.id, x - k, y - k, w + k, h + k); break;
      case Layers.CARD: float s = f.f[o + 6]; if (on(a) && on(m)) op(f, s > 0 && s < 1.15f ? SHEEN : PIC, i, 0, a.id, m.sheet.id, x - k, y - k, w + k, h + k); if (on(l)) op(f, INK, i, 2, 0, l.sheet.id, x, y, w, h); break;
      case Layers.RING: float g = 30 * d; op(f, RING, i, 0, 0, 0, x - g, y - g, w + g, h + g); break;
    }
  }
  private void op(Layers.Frame f, int kind, int i, int q, int a, int m, float l, float t, float r, float b) {
    int c = f.clip[i] * 4; if (c > 0) { l = Math.max(l, f.box[c]); t = Math.max(t, f.box[c + 1]); r = Math.min(r, f.box[c + 2]); b = Math.min(b, f.box[c + 3]); } if (l >= r || t >= b || r <= 0 || b <= 0 || l >= W || t >= H) return;
    int n = no++; piece[n] = i; part[n] = q; next[n] = -1; x0[n] = l; y0[n] = t; x1[n] = r; y1[n] = b; long z = (long) kind << 56 | (long) a << 28 | m; int at = -1;
    if (kind < RING) for (int j = nb - 1; j >= first; j--) { if (key[j] == z) at = j; if (hits(j, l, t, r, b)) break; }
    if (at < 0) { at = nb++; key[at] = z; type[at] = kind; texA[at] = a; texM[at] = m; one[at] = n; bx0[at] = l; by0[at] = t; bx1[at] = r; by1[at] = b; } else { next[last[at]] = n; bx0[at] = Math.min(bx0[at], l); by0[at] = Math.min(by0[at], t); bx1[at] = Math.max(bx1[at], r); by1[at] = Math.max(by1[at], b); } last[at] = n;
  }
  private boolean hits(int j, float l, float t, float r, float b) { if (l >= bx1[j] || r <= bx0[j] || t >= by1[j] || b <= by0[j]) return false; for (int n = one[j]; n >= 0; n = next[n]) if (l < x1[n] && r > x0[n] && t < y1[n] && b > y0[n]) return true; return false; }

  // ---- points
  private final float[] ax = new float[4], ay = new float[4], au = new float[4], av = new float[4], as = new float[4], at = new float[4]; private float cx, cy, ca = 1, sa;
  private static int pack(float r, float g, float b, float a) { return (int) (r * 255 + .5f) | (int) (g * 255 + .5f) << 8 | (int) (b * 255 + .5f) << 16 | (int) (a * 255 + .5f) << 24; }
  /** Colour times transparency, the way the chip mixes it. */
  private static int ink(int c, float a) { return pack((c >> 16 & 255) / 255f * a, (c >> 8 & 255) / 255f * a, (c & 255) / 255f * a, a); }
  private static int light(float v) { return pack(v, v, v, 0); }
  private void point(float x, float y, float u, float v, float s, float t, int c, int e) {
    float w = 1; if (sa != 0) { float q = x - cx; w = 1 + q * sa / 2200; x = cx + q * ca / w; y = cy + (y - cy) / w; }
    int i = vn++ * VS; int[] o = vd; o[i] = Float.floatToRawIntBits(x); o[i + 1] = Float.floatToRawIntBits(y); o[i + 2] = Float.floatToRawIntBits(w); o[i + 3] = Float.floatToRawIntBits(u); o[i + 4] = Float.floatToRawIntBits(v); o[i + 5] = Float.floatToRawIntBits(s); o[i + 6] = Float.floatToRawIntBits(t); o[i + 7] = c; o[i + 8] = e;
  }
  private void corners(int a, int b, int c, int e) { id[in++] = (short) a; id[in++] = (short) c; id[in++] = (short) b; id[in++] = (short) b; id[in++] = (short) c; id[in++] = (short) e; }
  /** Where the four cuts along one side are, on the screen and on the sheet. */
  private static void cuts(float[] p, float[] u, float a, float len, Layers.Tex m, float k, float org, float size) { float g = m.grow * k, n = Math.min(m.inset * k, len / 2), q = (org + (n / k + m.grow) * m.res) / size; p[0] = a - g; p[1] = a + n; p[2] = a + len - n; p[3] = a + len + g; u[0] = u[3] = org / size; u[1] = u[2] = q; }
  private static float at(float[] p, float[] u, float x) { for (int i = 0; i < 3; i++) if (x <= p[i + 1]) { float w = p[i + 1] - p[i]; return w <= 0 ? u[i + 1] : u[i] + (u[i + 1] - u[i]) * (x - p[i]) / w; } return u[3]; }
  private static void trim(float[] p, float[] u, float[] s, float lo, float hi) { if (p[0] >= lo && p[3] <= hi) return; float ul = at(p, u, lo), uh = at(p, u, hi), sl = at(p, s, lo), sh = at(p, s, hi); for (int i = 0; i < 4; i++) if (p[i] < lo) { p[i] = lo; u[i] = ul; s[i] = sl; } else if (p[i] > hi) { p[i] = hi; u[i] = uh; s[i] = sh; } }
  private void trim(Layers.Frame f, int i) { int c = f.clip[i] * 4; if (c > 0) { trim(ax, au, as, f.box[c], f.box[c + 2]); trim(ay, av, at, f.box[c + 1], f.box[c + 3]); } }
  /** Nine fields from sixteen points. A colour for each line of points, from top to bottom. */
  private void grid(boolean hollow, int c0, int c1, int c2, int c3, int e0, int e1, int e2, int e3) {
    if (vn + 16 > MAXV || in + 54 > MAXI) return; int b = vn; for (int y = 0; y < 4; y++) { int c = y == 0 ? c0 : y == 1 ? c1 : y == 2 ? c2 : c3, e = y == 0 ? e0 : y == 1 ? e1 : y == 2 ? e2 : e3; for (int x = 0; x < 4; x++) point(ax[x], ay[y], au[x], av[y], as[x], at[y], c, e); }
    for (int y = 0; y < 3; y++) if (ay[y + 1] - ay[y] > .01f) for (int x = 0; x < 3; x++) if ((!hollow || x != 1 || y != 1) && ax[x + 1] - ax[x] > .01f) { int q = b + y * 4 + x; corners(q, q + 1, q + 4, q + 5); }
  }
  private void grid(boolean hollow, int c) { grid(hollow, c, c, c, c, 0, 0, 0, 0); }
  /** One simple picture from a sheet. */
  private void quad(Layers.Frame f, int i, float x, float y, float w, float h, Layers.Tex m, int mw, int mh, int c) {
    if (vn + 4 > MAXV || in + 6 > MAXI) return; float r = x + w, b = y + h, u0 = (float) m.x / m.sheet.w, v0 = (float) m.y / m.sheet.h, u1 = (float) (m.x + mw) / m.sheet.w, v1 = (float) (m.y + mh) / m.sheet.h; int z = f.clip[i] * 4;
    if (z > 0) { float l = f.box[z], t = f.box[z + 1], rr = f.box[z + 2], bb = f.box[z + 3], du = (u1 - u0) / w, dv = (v1 - v0) / h; if (x < l) { u0 += (l - x) * du; x = l; } if (y < t) { v0 += (t - y) * dv; y = t; } if (r > rr) { u1 -= (r - rr) * du; r = rr; } if (b > bb) { v1 -= (b - bb) * dv; b = bb; } if (r <= x || b <= y) return; }
    int q = vn; point(x, y, u0, v0, 0, 0, c, 0); point(r, y, u1, v0, 0, 0, c, 0); point(x, b, u0, v1, 0, 0, c, 0); point(r, b, u1, v1, 0, 0, c, 0); corners(q, q + 1, q + 2, q + 3);
  }
  private void slice(Layers.Frame f, int i, float x, float y, float w, float h, Layers.Tex m, float k) { cuts(ax, au, x, w, m, k, m.x, m.sheet.w); cuts(ay, av, y, h, m, k, m.y, m.sheet.h); trim(f, i); }

  private void emit(Layers.Frame f, int i, int q) {
    int o = i * Layers.F, c = f.colour[i]; float x = f.f[o], y = f.f[o + 1], w = f.f[o + 2], h = f.f[o + 3], a = f.f[o + 4], p = f.f[o + 6], k = f.f[o + 8]; Layers.Tex t = f.tex[i * 3], m = f.tex[i * 3 + 1], l = f.tex[i * 3 + 2]; sa = 0;
    switch (f.kind[i]) {
      case Layers.INK: quad(f, i, x, y, w, h, t, t.w, t.h, ink(c, a)); break;
      case Layers.GLOW: if (p > 0) { frame(x, y, w, h, 0, 0, 1 / w, 1 / h); trim(f, i); grid(false, 0); } else quad(f, i, x, y, w, h, m, m.w, m.h, ink(c, a) & 0xFFFFFF); break;
      case Layers.BOX: slice(f, i, x, y, w, h, m, k); grid(false, ink(c, a)); break;
      case Layers.SHADE: slice(f, i, x, y, w, h, m, k); grid(covered(f, i, x, y, w, h), ink(c, a)); break;
      case Layers.GLASS:
        if (q == 1) { slice(f, i, x, y, w, h, t, k); grid(true, pack(0, 0, 0, .34f * a)); break; }
        if (q == 2) { slice(f, i, x, y, w, h, l, k); float in = Math.min(l.inset * k, h / 2) / h; int c0 = light(a * .40f), c1 = light(a * (.10f + .30f * (1 - in) * (1 - in))), c2 = light(a * (.10f + .30f * in * in)); grid(true, c0, c1, c2, light(a * .10f), 0, 0, 0, 0); break; }
        cuts(ax, au, x, w, m, k, m.x, m.sheet.w); cuts(ay, av, y, h, m, k, m.y, m.sheet.h); for (int n = 0; n < 4; n++) { as[n] = ax[n] / W; at[n] = ay[n] / H; } float big = Math.max(w, h), lx = .035f * w / big, ly = .035f * h / big; as[0] += lx; as[3] -= lx; at[0] += ly; at[3] -= ly; trim(f, i); // the edge bends the light like a lens
        int g = pack((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f); grid(false, g, g, g, g, pack(a, .03f, 0, 0), pack(a, .026f, 0, 0), pack(a, .004f, 0, 0), pack(a, 0, 0, 0)); break;
      case Layers.PIC: case Layers.CARD:
        float turn = f.kind[i] == Layers.CARD ? f.f[o + 7] : 0; if (turn != 0) { cx = x + w / 2; cy = y + h / 2; ca = (float) Math.cos(turn); sa = (float) Math.sin(turn); }
        if (q == 2) { slice(f, i, x, y, w, h, l, k); grid(true, light(a * .20f), light(a * .17f), light(a * .02f), 0, 0, 0, 0, 0); break; }
        cuts(ax, au, x, w, m, k, m.x, m.sheet.w); cuts(ay, av, y, h, m, k, m.y, m.sheet.h); for (int n = 0; n < 4; n++) { as[n] = (ax[n] - x) / w; at[n] = (ay[n] - y) / h; } trim(f, i); int z = pack((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, a), e = pack(0, 0, Math.max(0, Math.min(1, p / 1.2f)), 0); grid(false, z, z, z, z, e, e, e, e); break;
      case Layers.RING: frame(x, y, w, h, 30 * d, Math.min(Math.min(w, h) / 2, f.f[o + 5] + 4 * d), 1, 1); trim(f, i); grid(true, 0); break;
    }
    sa = 0;
  }
  /** Points that carry their own distance from the middle, for the pieces that still work out every pixel. */
  private void frame(float x, float y, float w, float h, float g, float n, float su, float sv) { ax[0] = x - g; ax[1] = x + n; ax[2] = x + w - n; ax[3] = x + w + g; ay[0] = y - g; ay[1] = y + n; ay[2] = y + h - n; ay[3] = y + h + g; for (int i = 0; i < 4; i++) { au[i] = (ax[i] - x - w / 2) * su; av[i] = (ay[i] - y - h / 2) * sv; as[i] = at[i] = 0; } }
  /** The middle of a shadow can't be seen when a solid picture lies on it. */
  private static boolean covered(Layers.Frame f, int i, float x, float y, float w, float h) {
    for (int j = i + 1; j < Math.min(f.n, i + 4); j++) { int k = f.kind[j], o = j * Layers.F; if (k != Layers.CARD && k != Layers.BOX || f.f[o + 4] < .99f || f.clip[j] != f.clip[i]) continue; if (k == Layers.CARD && (f.tex[j * 3].id == 0 || f.f[o + 7] != 0)) continue; float g = 10; if (f.f[o] <= x + g && f.f[o + 1] <= y + g + 8 && f.f[o] + f.f[o + 2] >= x + w - g && f.f[o + 1] + f.f[o + 3] >= y + h - g - 14) return true; } return false;
  }
}
