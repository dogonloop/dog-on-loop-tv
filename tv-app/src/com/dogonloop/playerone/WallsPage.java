package com.dogonloop.playerone;
import java.util.*;
/** The wallpaper collection. The one under the highlight fills the screen; OK keeps it. */
final class WallsPage extends Rows {
  private int count = -1; private long at; private Walls.Item last; WallsPage(Ui u) { super(u); focusAt = 372; start = 372 - 34; tail = 60; }
  private void fill() { if (!rows.isEmpty() && count == u.walls.all.size()) return; count = u.walls.all.size(); List<Row> l = new ArrayList<>(); String[] n = {"Anime", "Games", "Calm", "Harry Potter", "Marvel", "My photos"}; for (int z = 0; z < n.length; z++) { int s = z == 0 ? 6 : z; List<Walls.Item> x = new ArrayList<>(); for (Walls.Item i : u.walls.all) if (i.set == s) x.add(i); if (x.isEmpty()) continue; Row q = new Row(n[s - 1], s, x.size(), 170, 95.6f); q.tag = x; if (u.walls.now != null && x.contains(u.walls.now)) { q.at = x.indexOf(u.walls.now); r = l.size(); } l.add(q); } int s0 = stay; stay = -1; set(l); if (s0 >= 0 && !rows.isEmpty() && rows.get(0).kind == 6) { r = 0; rows.get(0).at = Math.min(s0, rows.get(0).n - 1); } } private int stay = -1;
  @SuppressWarnings("unchecked") private Walls.Item item(Row q, int i) { return ((List<Walls.Item>) q.tag).get(i); }
  @Override void open() { fill(); for (int i = 0; i < rows.size(); i++) if (u.walls.now != null && rows.get(i).kind == u.walls.now.set) { r = i; Row q = rows.get(i); for (int k = 0; k < q.n; k++) if (item(q, k) == u.walls.now) { q.at = k; q.x.jump(Math.max(0, k * (q.w + GAP) - 400)); } } super.open(); }
  @Override void close() { super.close(); u.walls.show(); }
  @Override void paint(Layers l, float dt, float a) {
    fill(); Row q = row(); Walls.Item i = q == null ? null : item(q, q.at); long t = android.os.SystemClock.elapsedRealtime(); if (i != last) { last = i; at = t; name = 0; } if (i != null && open && inside() && t - at > 280 && u.walls.shown() != i) u.walls.show(i); name = near(name, 1, 9, dt);
    super.paint(l, dt, a); if (i != null) { u.soft(l, i.title, 34, Type.bold, 48, 290, -1, a * name, Layers.LEFT, 0); u.soft(l, i == u.walls.now ? "This is your wallpaper" : i.set == 6 ? "OK makes it your wallpaper     Hold OK  remove it" : "OK makes it your wallpaper", 14, Type.regular, 49, 314, Ui.SUB, a * name, Layers.LEFT, 0); } int[] w = u.walls.count(); if (w[1] > w[0]) u.soft(l, Link.state == Link.ON ? w[1] - w[0] + " more are on their way" : w[1] - w[0] + " more come as soon as the TV is online", 14, Type.medium, 912, 314, u.accent, a, Layers.RIGHT, 0);
  } private float name;
  @Override float fade(float sy, Row q) { return clamp((sy - 300) / 60); }
  @Override void card(Layers l, Row q, int i, float x, float y, float f, float a) { Walls.Item w = item(q, i); face(l, u.pics.get(l, u.walls.small(w), (int) (q.w * d), (int) (q.h * d), false), q, x, y, f, a, 0); if (w == u.walls.now) { u.box(l, x + q.w - 27, y + 7, 20, 20, 10, u.accent, a); u.icon(l, Icons.CHECK, x + q.w - 17, y + 17, 12, Ui.DARK, a); } }
  @Override boolean holds() { Row q = row(); return q != null && q.kind == 6; } @Override void hold() { Row q = row(); Walls.Item i = item(q, q.at); u.menu.show("Remove this photo?", Arrays.asList("Keep it", "Remove it"), Arrays.asList(() -> { }, () -> { stay = q.at; u.walls.drop(i.name); })); }
  @Override void press(Row q, int i) { u.walls.pick(item(q, i)); }
}
