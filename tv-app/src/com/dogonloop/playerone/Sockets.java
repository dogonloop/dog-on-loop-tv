package com.dogonloop.playerone;
import java.util.*;
/** "Switch to": one card per socket, in the middle of the screen. */
final class Sockets extends Part {
  private static final float W = 112, H = 146, GAP = 12; private List<Inputs.Socket> l0 = new ArrayList<>(); private int at; private final Spring fx = new Spring(0, 240, .9f); private float[] lift = new float[0];
  Sockets(Ui u) { super(u); }
  @Override void open() { l0 = Inputs.all(u.act); lift = new float[l0.size()]; at = 0; String last = u.act.getSharedPreferences("inputs", 0).getString("last", ""); for (int i = 0; i < l0.size(); i++) if (l0.get(i).id.equals(last)) at = i; fx.jump(at); super.open(); u.sounds.drop(); }
  @Override void paint(Layers l, float dt, float a) {
    int n = l0.size(); u.soft(l, "Switch to", 30, Type.bold, 480, 132 - (1 - vis.v) * 20, -1, a, Layers.CENTRE, 0); if (n == 0) { u.soft(l, "This TV doesn't tell apps about its sockets", 16, Type.regular, 480, 270, Ui.SUB, a, Layers.CENTRE, 0); return; }
    fx.to = at; fx.step(dt); float all = n * (W + GAP) - GAP, x0 = all <= 880 ? 480 - all / 2 : 480 - W / 2 - fx.v * (W + GAP), y = 186; String last = u.act.getSharedPreferences("inputs", 0).getString("last", "");
    for (int pass = 0; pass < 2; pass++) for (int i = 0; i < n; i++) {
      if ((i == at) != (pass == 1)) continue; Inputs.Socket s = l0.get(i); lift[i] = near(lift[i], i == at ? 1 : 0, 15, dt); float f = lift[i], in = clamp(vis.v * 1.6f - i * .09f), x = x0 + i * (W + GAP), k = 1 + .1f * f; l.push(0, (1 - in) * 60 * d, k, (x + W / 2) * d, (y + H / 2) * d, a * in);
      if (f > .02f) { l.shade(x * d, (y + 10) * d, W * d, H * d, 24 * d, 0xFF000000, .5f * f, 30 * d); l.shade(x * d, y * d, W * d, H * d, 24 * d, u.accent, .55f * f, 40 * d); } u.glass(l, x, y, W, H, 24, 0x80141821, 1); if (f > .02f) u.box(l, x, y, W, H, 24, u.accent, f); int c = Ui.blend(-1, Ui.DARK, f), c2 = Ui.blend(Ui.SUB, 0xFF23262E, f);
      u.icon(l, s.icon, x + W / 2, y + 54, 46, c, s.ready ? 1 : .45f); u.text(l, s.title(), 15, Type.bold, x + W / 2, y + 108, c, 1, Layers.CENTRE, W - 16); String sub = !s.device.isEmpty() ? s.name : s.id.equals(last) ? "Last used" : s.ready ? "" : "Nothing plugged in"; if (!sub.isEmpty()) u.text(l, sub, 11, Type.regular, x + W / 2, y + 126, c2, 1, Layers.CENTRE, W - 12); l.pop();
    }
    u.soft(l, "OK switches. Hold OK to give it a name. The Home button brings you back.", 13.5f, Type.regular, 480, 400, Ui.SUB, a, Layers.CENTRE, 0);
  }
  @Override boolean holds() { return true; } @Override void hold() { if (at >= l0.size()) return; Inputs.Socket s = l0.get(at); List<String> n = new ArrayList<>(); List<Runnable> r = new ArrayList<>(); for (String x : Inputs.NAMES) { n.add(x); r.add(() -> Inputs.name(u.act, s, x)); } if (!s.device.isEmpty()) { n.add("No name"); r.add(() -> Inputs.name(u.act, s, null)); } u.menu.show("What is on " + s.name + "?", n, r); }
  @Override void key(int k, int n) {
    if (k == Ui.BACK) { close(); return; } if (k == Ui.LEFT && at > 0) { at--; u.sounds.tick(); } else if (k == Ui.RIGHT && at < l0.size() - 1) { at++; u.sounds.tick(); } else if (k == Ui.OK && at < l0.size()) { u.sounds.drop(); Inputs.Socket s = l0.get(at); if (!Inputs.go(u.act, s)) u.say("This TV didn't let me switch to " + s.title()); }
  }
}
