package com.dogonloop.playerone;
/** A number that moves like something real: it speeds up, slows down and can overshoot a little. */
final class Spring {
  float v, to, s; private final float k, z;
  /** k is how strong it pulls, z below 1 lets it bounce. */
  Spring(float at, float k, float z) { v = to = at; this.k = k; this.z = z; }
  boolean step(float dt) {
    if (v == to && s == 0) return false; float w = (float) Math.sqrt(k); int n = dt > .02f ? 3 : 2; float h = dt / n;
    for (int i = 0; i < n; i++) { s += (k * (to - v) - 2 * z * w * s) * h; v += s * h; }
    if (Math.abs(to - v) < .0009f && Math.abs(s) < .02f) { v = to; s = 0; } return true;
  }
  /** For sizes in pixels, where a tenth of a pixel is close enough. */
  boolean stepPx(float dt) { boolean b = step(dt); if (Math.abs(to - v) < .12f && Math.abs(s) < 4) { v = to; s = 0; } return b; }
  void jump(float x) { v = to = x; s = 0; }
}
