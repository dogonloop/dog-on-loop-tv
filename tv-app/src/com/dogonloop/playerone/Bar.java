package com.dogonloop.playerone;
/** The glass bar with the main places. It sits under the apps at home and glides to the top when a page opens. */
final class Bar {
  static final String[] NAMES = {"Search", "Apps", "Discover", "Wallpapers", "Music", "Focus"}; private static final int[] ICONS = {Icons.SEARCH, Icons.PAD, Icons.FILM, Icons.PICTURE, Icons.WAVE, Icons.MOON};
  private final Ui u; private final float d; int at = 2; private final float[] x = new float[NAMES.length], w = new float[NAMES.length]; private float total, hx, hw, lit; private final Spring y = new Spring(492, 130, .82f); private final float[] on = new float[NAMES.length];
  Bar(Ui u) { this.u = u; d = u.d; }
  boolean focused() { return u.page >= 0 ? u.onBar : u.home.zone == Home.BAR && !u.island.open; }
  void paint(Layers l, float dt, float a) {
    if (total == 0) { float p = 5; for (int i = 0; i < NAMES.length; i++) { x[i] = p; w[i] = 52 + u.width(l, NAMES[i], 14, Type.medium); p += w[i]; } total = p + 5; hx = x[at]; hw = w[at]; }
    y.to = u.page >= 0 ? 44 : u.home.poster() && u.home.zone != Home.BAR ? 566 : 492; y.step(dt); float in = u.opening == null ? 1 : u.opening.enter(6), left = (Ui.W - total) / 2, top = y.v - 20 + (1 - in) * 90; boolean f = focused(); a *= Part.clamp(in); if (a < .004f) return; lit = Part.near(lit, f ? 1 : 0, 14, dt); hx = Part.near(hx, x[at], 17, dt); hw = Part.near(hw, w[at], 17, dt);
    u.glass(l, left, top, total, 40, 20, Ui.PANE, a); float pv = Part.clamp(u.pv.v), show = Math.max(lit, pv); if (show > .01f) { l.shade((left + hx) * d, (top + 5) * d, hw * d, 30 * d, 15 * d, u.accent, a * lit * .55f, 22 * d); u.box(l, left + hx, top + 5, hw, 30, 15, Ui.blend(0x30FFFFFF, u.accent, lit), a * show); }
    for (int i = 0; i < NAMES.length; i++) { on[i] = Part.near(on[i], i == at && show > .3f ? lit : 0, 16, dt); int c = Ui.blend(-1, Ui.DARK, on[i]); u.icon(l, ICONS[i], left + x[i] + 22, top + 20, 16, c, a * .95f); u.text(l, NAMES[i], 14, Type.medium, left + x[i] + 36, top + 25, c, a); }
  }
  void key(int k, int n) {
    if (k == Ui.LEFT || k == Ui.RIGHT) { int to = at + (k == Ui.LEFT ? -1 : 1); if (to < 0 || to >= NAMES.length) return; at = to; u.sounds.tick(); if (u.page >= 0 && to <= Ui.WALLS) { u.show(to); u.onBar = true; } }
    else if (k == Ui.OK) { u.sounds.drop(); u.press(at); } else if (u.page >= 0) { if (k == Ui.BACK) u.show(-1); else if (k == Ui.UP) { if (n == 0) { u.sounds.tick(); u.home.zone = Home.DOCK; u.show(-1); } } else if (k == Ui.DOWN) { u.sounds.tick(); u.onBar = false; bar(); } }
    else if (k == Ui.DOWN) { u.sounds.tick(); u.show(at <= Ui.WALLS ? at : Ui.APPS); }
  }
  private void bar() { if (u.page >= 0) at = u.page; }
}
