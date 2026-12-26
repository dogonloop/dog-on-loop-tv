package com.dogonloop.playerone;
import android.graphics.*;
import java.util.*;
/**
 * Switching the TV on, about six and a half seconds, all drawn live: a point of light opens into a turning galaxy, its sparks write the name letter by letter,
 * light runs over it, and with a shock wave the wallpaper opens while every letter and every piece of the home screen flies to its own place.
 */
final class Opening {
  private final String name = Owner.name; private final float big; private static final float WRITE = 1.35f, LOCK = 3.25f, SWEEP = 3.45f, GO = 4.55f, END = 6.75f, MID = 262; private final Ui u; private final float d; private float t = -1, waited; private boolean skipped; private final float[] at = new float[name.length() + 1]; private float width; private volatile float[] path; private volatile boolean ready;
  Opening(Ui u) { this.u = u; d = u.d; Paint m = new Paint(); m.setTypeface(Type.bold); m.setTextSize(126); big = Math.min(126, 126 * 800 / Math.max(1, m.measureText(name))); /* long names are written smaller */ u.scene.open(0, true); u.scene.sparks(-1, 0, 0); u.home.zone = Home.DOCK; u.home.at = 0; u.sounds.openingSoon(); new Thread(this::points).start(); }
  /** Where the sparks have to land: along the edges of the letters, in the order a pen would write them. */
  private void points() {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(Type.bold); p.setTextSize(big); int n = name.length(); float all = p.measureText(name), x = 480 - all / 2; List<float[]> o = new ArrayList<>(); Random r = new Random(5); float[] q = new float[2];
    for (int i = 0; i < n; i++) { String c = name.substring(i, i + 1); Path g = new Path(); p.getTextPath(c, 0, 1, x, MID + 41, g); PathMeasure m = new PathMeasure(g, false); float len = 0; do len += m.getLength(); while (m.nextContour()); m = new PathMeasure(g, false); float done = 0; do { float l = m.getLength(); for (float s = 0; s < l; s += 1.75f) { m.getPosTan(s, q, null); o.add(new float[]{q[0], q[1], (i + (done + s) / Math.max(1, len)) / n}); } done += l; } while (m.nextContour()); x += p.measureText(c); }
    int k = o.size(), dust = 1100; float[] f = new float[(k + dust) * 5], w = new float[k * 2]; for (int i = k; i < k + dust; i++) { f[i * 5 + 2] = r.nextInt(9) == 0 ? 1.7f : r.nextFloat() * .6f; f[i * 5 + 3] = 9; f[i * 5 + 4] = r.nextFloat(); } for (int i = 0; i < k; i++) { float[] z = o.get(i); f[i * 5] = (z[0] + (r.nextFloat() - .5f) * 1.6f) / 480f - 1; f[i * 5 + 1] = (z[1] + (r.nextFloat() - .5f) * 1.6f) / 270f - 1; f[i * 5 + 2] = r.nextInt(11) == 0 ? 1.9f : r.nextFloat() * .7f; f[i * 5 + 3] = z[2]; f[i * 5 + 4] = r.nextFloat(); w[i * 2] = z[0]; w[i * 2 + 1] = z[1]; } u.scene.sparks(f); path = w; ready = true;
  }
  boolean named() { return t > GO + .8f; }
  /** The home screen starts to exist when the pieces take off. */
  float shown() { return t < GO - .05f ? 0 : 1; }
  /** How far a piece has flown, with a little overshoot before it settles. Pieces leave one after another. */
  float enter(float order) { float k = Part.clamp((t - GO - .05f - order * .105f) / .92f), c = 1.25f, q = k - 1; return 1 + (c + 1) * q * q * q + c * q * q; }
  /** The clock runs up to the right time. */
  String clock(String now) { float k = Part.clamp((t - GO - .2f) / 1.25f); if (k >= 1) return now; String[] x = now.split(":"); if (x.length != 2) return now; int m = Integer.parseInt(x[0]) * 60 + Integer.parseInt(x[1]); k = 1 - (1 - k) * (1 - k) * (1 - k); m = Math.round(m * k); return m / 60 + (m % 60 < 10 ? ":0" : ":") + m % 60; }
  /** A button skips it, but not in the first moment: the TV's own wake-up signal arrives as a button too. */
  void skip() { if (t > .45f && t < GO) { skipped = true; t = GO; u.scene.open(1, false); u.sounds.openingOver(); } }
  private static float ease(float k) { k = Part.clamp(k); return k * k * (3 - 2 * k); }
  private float pen() { float k = Part.clamp((t - WRITE) / (LOCK - WRITE)); return k * (.55f + .45f * k) ; }
  void step(Layers l, float dt) {
    if (t < 0) { waited += dt; if (!ready || (u.scene.pace > 21 || u.arts.isEmpty()) && waited < 5) return; t = 0; u.sounds.opening(); for (int i = 0; i <= name.length(); i++) at[i] = l.width(name.substring(0, i), big, Type.bold) / d; width = at[name.length()]; return; }
    float was = t; t += Math.min(dt, .034f); u.scene.sparks(Part.clamp(t / 1.15f), pen(), skipped ? 1 : Part.clamp((t - GO + .12f) / 1.1f)); if (was < LOCK && t >= LOCK) u.scene.pop(); if (was < GO - .12f && t >= GO - .12f) u.scene.open(1, false); if (was < GO && t >= GO) { u.scene.pop(); u.scene.flash(); } if (t > END) { u.scene.sparks(-1, 0, 0); u.scene.open(1, false); u.opening = null; u.touch(); }
  }
  void over(Layers l) {
    if (t < 0) return; l.poke(); float a = u.time; float air = ease(t / 1.4f) * (1 - Part.clamp((t - GO) / .5f)); // soft clouds behind it all
    if (air > .01f && !skipped) { l.glow((480 + 210 * (float) Math.sin(a * .5f)) * d, (250 + 60 * (float) Math.cos(a * .41f)) * d, 820 * d, u.accent, .17f * air, 0); l.glow((480 - 250 * (float) Math.cos(a * .37f)) * d, (300 + 70 * (float) Math.sin(a * .53f)) * d, 700 * d, u.walls.accent2, .15f * air, 0); }
    float born = 1 - Part.clamp(t / .95f); if (born > 0) { float k = 1 - born; l.glow(480 * d, 270 * d, (30 + 620 * ease(k)) * d, u.accent, born * .9f, 0); l.glow(480 * d, 270 * d, (16 + 90 * k) * d, -1, born, 0); float w = 940 * (1 - born * born * born); u.box(l, 480 - w / 2, 269.2f, w, 1.6f, .8f, -1, born * born * .9f); }
    float core = ease(t / .9f) * (1 - Part.clamp((pen() - .55f) / .4f)); if (core > .01f && !skipped) { l.glow(480 * d, 268 * d, 420 * d, u.accent, .46f * core, 0); l.glow(480 * d, 268 * d, 150 * d, -1, .42f * core, 0); }
    l.sparks(); float[] w = path; if (w != null && t > WRITE && t < LOCK + .1f && !skipped) { int i = Math.min(w.length / 2 - 1, (int) (Part.clamp(pen() * 1.06f) * (w.length / 2))); float f = Part.clamp((t - WRITE) / .15f) * Part.clamp((LOCK + .1f - t) / .15f); l.glow(w[i * 2] * d, w[i * 2 + 1] * d, 120 * d, u.accent, .8f * f, 0); l.glow(w[i * 2] * d, w[i * 2 + 1] * d, 30 * d, -1, f, 0); }
    float hit = Part.clamp((t - LOCK) / .8f); if (t > LOCK && hit < 1 && !skipped) l.glow(480 * d, MID * d, (420 + 700 * hit) * d, u.accent, (1 - hit) * .38f, 0); float go = Part.clamp((t - GO) / .95f); if (t > GO && go < 1) { l.glow(480 * d, MID * d, (160 + 1500 * ease(go)) * d, u.accent, (1 - go) * .75f, .84f); if (go < .5f) l.glow(480 * d, MID * d, 760 * d, u.accent, (1 - go * 2) * .6f, 0); }
    float gx = 48 + u.width(l, u.greet, 18, Type.medium), small = 18 / big, cam = skipped ? 1 : 1 + .055f * ease((t - LOCK) / (GO - LOCK)), left = 480 - width / 2, sweep = Part.mix(left - 170, left + width + 170, Part.clamp((t - SWEEP) / .85f)); int n = name.length(); float written = pen() * 1.16f * n;
    if (t > SWEEP && t < SWEEP + .85f && !skipped) { float k = (t - SWEEP) / .85f, s = (float) Math.sin(k * Math.PI); l.glow(sweep * d, (MID - 6) * d, 300 * d, u.accent, .42f * s, 0); l.glow(sweep * d, (MID - 6) * d, 80 * d, -1, .5f * s, 0); u.box(l, sweep - 260, MID - 6.8f, 520, 1.4f, .7f, -1, .55f * s); }
    for (int i = 0; i < n; i++) {
      float in = skipped ? 1 : ease((written - i - .92f) / .8f); if (in <= 0) continue; float k = Part.clamp((t - GO - .02f - i * .048f) / .9f), e = k * k * (3 - 2 * k), bx = 480 + (left + at[i] - 480) * cam, by = MID + 41 * cam, lift = (float) Math.sin(e * Math.PI) * (34 + i * 4), x = Part.mix(bx, gx + at[i] * small, e), y = Part.mix(by, 50, e) - lift, s = Part.mix(cam * (1 + .05f * (1 - in)), small, e), near = skipped ? 0 : Math.max(0, 1 - Math.abs(sweep - (left + at[i] + (at[i + 1] - at[i]) / 2)) / 90);
      if (k > 0 && k < 1) for (int q = 1; q < 5; q++) { float kk = Part.clamp(k - q * .032f), ee = kk * kk * (3 - 2 * kk); letter(l, i, Part.mix(bx, gx + at[i] * small, ee), Part.mix(by, 50, ee) - (float) Math.sin(ee * Math.PI) * (34 + i * 4), Part.mix(cam, small, ee), in * .17f / q, u.accent); }
      letter(l, i, x, y, s, in * (t < SWEEP || k > 0 || skipped ? 1 : .86f + .14f * near), Ui.blend(-1, u.accent, Part.clamp(.75f * (1 - in) + (t < SWEEP && !skipped ? .22f : 0) + (t > SWEEP && t < SWEEP + .85f && sweep < left + at[i] ? .22f : 0))));
    }
  }
  private void letter(Layers l, int i, float x, float y, float s, float a, int c) { l.push(0, 0, s, x * d, y * d, a); u.text(l, name.substring(i, i + 1), big, Type.bold, x, y, c, 1); l.pop(); }
}
