package com.dogonloop.playerone;
import java.util.*;
/** A short list of choices in the middle of the screen. */
final class Menu extends Part {
  private String title = ""; private List<String> names = new ArrayList<>(); private List<Runnable> runs = new ArrayList<>(); private int at; private float y; Menu(Ui u) { super(u); }
  void show(String t, List<String> n, List<Runnable> r) { title = t; names = n; runs = r; at = 0; y = 0; open(); u.sounds.drop(); }
  @Override void paint(Layers l, float dt, float a) {
    float w = 300, h = 66 + names.size() * 44, x = (Ui.W - w) / 2, top = (Ui.H - h) / 2; l.box(0, 0, l.W, l.H, 0, 0xFF000000, a * .45f); l.push(0, 0, .92f + .08f * a, 480 * d, 270 * d, a); u.glass(l, x, top, w, h, 26, 0xB80E1118, 1); u.text(l, title, 18, Type.bold, x + 24, top + 36, -1, 1, Layers.LEFT, 252); y = Part.near(y, at, 20, dt); u.box(l, x + 12, top + 54 + y * 44, w - 24, 40, 14, u.accent, 1);
    for (int i = 0; i < names.size(); i++) u.text(l, names.get(i), 15, Type.medium, x + 26, top + 79.5f + i * 44, Ui.blend(-1, Ui.DARK, clamp(1 - Math.abs(y - i))), 1); l.pop();
  }
  @Override void key(int k, int n) { if (k == Ui.BACK) close(); else if (k == Ui.UP && at > 0) { at--; u.sounds.tick(); } else if (k == Ui.DOWN && at < names.size() - 1) { at++; u.sounds.tick(); } else if (k == Ui.OK) { close(); runs.get(at).run(); } }
}
