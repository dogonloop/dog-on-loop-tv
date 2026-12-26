package com.dogonloop.playerone;
/** One screen or panel. It fades and moves in and out by its own spring, and gets the remote's buttons while it is in front. */
abstract class Part {
  final Ui u; final float d; final Spring vis = new Spring(0, 190, 1); boolean open;
  Part(Ui u) { this.u = u; d = u.d; }
  void open() { open = true; vis.to = 1; u.touch(); } void close() { open = false; vis.to = 0; u.touch(); }
  /** a goes from 0, gone, to 1, fully there. */
  abstract void paint(Layers l, float dt, float a);
  /** A pressed button. repeat counts up while it is held. */
  void key(int k, int repeat) { }
  /** True when holding OK does something different here, so OK waits until it is let go. */
  boolean holds() { return false; } void hold() { }
  final void frame(Layers l, float dt, float a) { vis.step(dt); if (vis.v > .004f || open) paint(l, dt, a * clamp(vis.v)); }
  static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; } static float mix(float a, float b, float k) { return a + (b - a) * k; } static float near(float a, float b, float speed, float dt) { float r = a + (b - a) * (1 - (float) Math.exp(-dt * speed)); return Math.abs(b - r) < .002f ? b : r; }
}
