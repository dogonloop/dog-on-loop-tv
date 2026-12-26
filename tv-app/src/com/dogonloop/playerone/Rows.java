package com.dogonloop.playerone;
import java.util.*;
/** A page made of rows. The highlight glides between cards, rows keep their place, and everything scrolls by springs. */
abstract class Rows extends Part {
  static final class Row { final String title; final int n, kind; final float w, h; Object tag; int at; float top, up; boolean grid; final Spring x = new Spring(0, 140, 1); final float[] lift; Row(String t, int kind, int n, float w, float h) { title = t; this.kind = kind; this.n = n; this.w = w; this.h = h; lift = new float[n]; } }
  static final float GAP = 14; List<Row> rows = new ArrayList<>(); int r; final Spring y = new Spring(0, 140, 1); float left = 48, right = 48, start = 96, focusAt = 200, tail = 40; float shine = 1; private float hx, hy, hw, hh, ha, turn; private long lastV; private Row was;
  Rows(Ui u) { super(u); }
  abstract void card(Layers l, Row q, int i, float x, float y, float f, float a); abstract void press(Row q, int i); void moved() { } boolean covers() { return false; } boolean inside() { return u.page >= 0 && u.pages[u.page] == this && !u.onBar && !u.detail.open; } float radius(Row q) { return 12; }
  /** New contents, keeping the place where the highlight was. */
  void set(List<Row> n) { Map<String, Row> old = new HashMap<>(); int k = 0; for (Row q : rows) old.put(q.title + q.kind + (q.grid ? k++ : 0), q); String mine = r < rows.size() ? rows.get(r).title + rows.get(r).tag : ""; k = 0; int to = Math.min(r, Math.max(0, n.size() - 1)); for (int i = 0; i < n.size(); i++) { Row q = n.get(i), o = old.get(q.title + q.kind + (q.grid ? k++ : 0)); if (o != null) { q.at = Math.max(0, Math.min(o.at, q.n - 1)); q.x.jump(o.x.v); } if (!mine.isEmpty() && (q.title + q.tag).equals(mine)) to = i; } rows = n; r = to; was = null; }
  Row row() { return r < rows.size() ? rows.get(r) : null; }
  float tops() { float t = start; for (Row q : rows) { if (!q.title.isEmpty()) t += 34; q.top = t; t += q.h + (q.grid ? 14 : 20); } return t + tail; }
  @Override void open() { super.open(); shine = 0; ha = 0; }
  @Override void paint(Layers l, float dt, float a) {
    float all = tops(); Row f = row(); y.to = f == null ? 0 : Math.max(0, Math.min(Math.max(0, all - Ui.H), f.top - focusAt)); y.step(dt); boolean in = inside(); shine += dt * 1.2f; turn = near(turn, 0, 7, dt); float slide = (1 - clamp(vis.v)) * 60; l.push(0, slide * d, a);
    float cx = 0, cy = 0; for (Row q : rows) {
      float sy = q.top - y.v; float span = Ui.W - left - right, wide = q.n * (q.w + GAP) - GAP; q.x.to = wide <= span ? 0 : Math.max(0, Math.min(wide - span, q.at * (q.w + GAP) + q.w / 2 - span / 2)); q.x.step(dt); if (sy > Ui.H + 30 || sy + q.h < -30) continue; float fade = fade(sy, q); q.up = near(q.up, q == f && in ? 1 : 0, 14, dt); if (!q.title.isEmpty()) u.soft(l, q.title, 17, q == f ? Type.bold : Type.medium, left, sy - 12 - (q.h * .05f + 5) * q.up, q == f && in ? -1 : 0xFFDCE1EA, fade, Layers.LEFT, 0);
      int from = Math.max(0, (int) ((q.x.v - left - 40) / (q.w + GAP))), to = Math.min(q.n - 1, (int) ((q.x.v + Ui.W + 20) / (q.w + GAP))); for (int i = from; i <= to; i++) { boolean on = in && q == f && i == q.at; q.lift[i] = near(q.lift[i], on ? 1 : 0, 14, dt); if (!on) card(l, q, i, left + i * (q.w + GAP) - q.x.v, sy, q.lift[i], fade); }
    }
    if (f != null && f.n > 0) {
      cx = left + f.at * (f.w + GAP); cy = f.top; if (was != null && was != f) hx += f.x.v - was.x.v; if (ha < .02f || was == null) { hx = cx; hy = cy; hw = f.w; hh = f.h; } was = f; ha = near(ha, in ? 1 : 0, 14, dt); hx = near(hx, cx, 21, dt); hy = near(hy, cy, 21, dt); hw = near(hw, f.w, 21, dt); hh = near(hh, f.h, 21, dt);
      if (in) card(l, f, f.at, left + f.at * (f.w + GAP) - f.x.v, f.top - y.v, f.lift[f.at], 1); if (ha > .01f) { float g = .05f; l.aura((hx - f.x.v - hw * g - 3) * d, (hy - y.v - hh * g - 3) * d, (hw * (1 + 2 * g) + 6) * d, (hh * (1 + 2 * g) + 6) * d, (radius(f) + 3) * d, u.accent, ha); }
    } l.pop();
  }
  float fade(float sy, Row q) { return clamp((sy - 22) / 50); }
  /** Lifted picture with shadow and a sweep of light. */
  void face(Layers l, Layers.Tex t, Row q, float x, float y, float f, float a, int glow) { float s = 1 + .1f * f, w = q.w * s, h = q.h * s; x -= (w - q.w) / 2; y -= (h - q.h) / 2; if (f > .02f) { l.shade(x * d, (y + 8) * d, w * d, h * d, radius(q) * d, 0xFF000000, a * .5f * f, 28 * d); if (glow != 0) l.shade(x * d, y * d, w * d, h * d, radius(q) * d, glow, a * .6f * f, 44 * d); } if (t == null) u.box(l, x, y, w, h, radius(q), 0xFF1B2029, a * .8f); else { float n = l.fresh(t); if (n < 1) u.box(l, x, y, w, h, radius(q), 0xFF1B2029, a * .8f * (1 - n)); l.card(t, x * d, y * d, w * d, h * d, radius(q) * s * d, a * n, f > .5f ? shine : 0, turn * f); } }
  @Override void key(int k, int n) {
    if (k == Ui.BACK) { u.show(-1); return; } Row q = row(); if (q == null) { if (k == Ui.UP) u.onBar = true; return; } int at = q.at, rr = r; long t = android.os.SystemClock.uptimeMillis();
    if (k == Ui.LEFT) { if (q.at > 0) { q.at--; turn = -.2f; } else edge(k, n); } else if (k == Ui.RIGHT) { if (q.at < q.n - 1) { q.at++; turn = .2f; } else edge(k, n); } else if (k == Ui.OK) { if (q.n > 0) { u.sounds.drop(); press(q, q.at); } return; }
    else if (k == Ui.UP) { if (n > 0 && t - lastV < 110) return; lastV = t; if (r > 0) r--; else if (n == 0) { u.onBar = true; u.sounds.tick(); return; } } else if (k == Ui.DOWN) { if (n > 0 && t - lastV < 110) return; lastV = t; if (r < rows.size() - 1) r++; }
    Row z = row(); if (rr != r && z.grid && q.grid && (k == Ui.UP || k == Ui.DOWN)) z.at = Math.min(q.at, z.n - 1); if (rr != r || at != q.at) { u.sounds.tick(); shine = 0; moved(); }
  }
  void edge(int k, int n) { }
}
