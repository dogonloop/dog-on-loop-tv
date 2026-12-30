package com.dogonloop.playerone;
import java.util.*;
/** The wallpapers on this TV, and below them the library. The one under the highlight fills the screen; OK uses it, and gets it first if it isn't here yet. */
final class WallsPage extends Rows {
  private static final int FIND = 90, HERE = 91, MINE = 6; private int count = -1, stay = -1; private long at; private Library.Entry last; private float name; private boolean shown;
  WallsPage(Ui u) { super(u); focusAt = 372; start = 372 - 34; tail = 60; }
  private void row(List<Row> l, String t, int kind, List<Library.Entry> x) { if (x.isEmpty()) return; Row q = new Row(t, kind, x.size(), 170, 95.6f); q.tag = x; l.add(q); }
  private void fill() {
    if (!rows.isEmpty() && count == u.walls.all.size()) return; count = u.walls.all.size(); List<Row> l = new ArrayList<>(); List<Library.Entry> mine = new ArrayList<>(); for (Walls.Item i : u.walls.all) if (i.set == MINE) { Library.Entry e = new Library.Entry(i.name, i.title, MINE); e.item = i; mine.add(e); }
    row(l, "On this TV", HERE, Library.here(u.walls)); row(l, "My photos", MINE, mine); Row f = new Row("Find any film, series or character", FIND, 1, 170, 60); l.add(f); for (int s : Library.ORDER) row(l, Library.name(s), s, Library.shelf(u.act, u.walls, s));
    int s0 = stay; stay = -1; set(l); if (s0 >= 0 && r < rows.size()) rows.get(r).at = Math.max(0, Math.min(s0, rows.get(r).n - 1));
  }
  @SuppressWarnings("unchecked") private Library.Entry entry(Row q, int i) { return q == null || q.kind == FIND || q.n == 0 ? null : ((List<Library.Entry>) q.tag).get(Math.min(i, q.n - 1)); }
  private Walls.Item item(Library.Entry e) { if (e.item != null) return e.item; for (Walls.Item i : u.walls.all) if (i.name.equals(e.id)) return i; return null; }
  private boolean used(Library.Entry e) { return u.walls.now != null && u.walls.now.name.equals(e.id); }
  @Override void open() { fill(); r = 0; for (int i = 0; i < Math.min(2, rows.size()); i++) { Row q = rows.get(i); if (q.kind == HERE || q.kind == MINE) for (int k = 0; k < q.n; k++) if (used(entry(q, k))) { r = i; q.at = k; q.x.jump(Math.max(0, k * (q.w + GAP) - 400)); } } super.open(); }
  @Override void close() { super.close(); last = null; u.walls.show(); }
  /** What is under the highlight fills the screen, as soon as the highlight rests on it. */
  private void preview(Library.Entry e) { Walls.Item i = item(e); if (i != null) { if (u.walls.shown() != i) u.walls.show(i); return; } u.pics.full(e.big, b -> { if (b != null && open && last == e && !u.walls.has(e.id)) u.walls.show(e.id, b); }); }
  @Override void paint(Layers l, float dt, float a) {
    fill(); Row q = row(); Library.Entry e = q == null ? null : entry(q, q.at); long t = android.os.SystemClock.elapsedRealtime(); if (e != last) { last = e; at = t; name = 0; shown = false; } if (e != null && !shown && open && inside() && t - at > 280) { shown = true; preview(e); } name = near(name, 1, 9, dt); super.paint(l, dt, a); if (e == null) return;
    boolean has = u.walls.has(e.id), busy = u.walls.busy(e.id); u.soft(l, e.title, 34, Type.bold, 48, 290, -1, a * name, Layers.LEFT, 0); u.soft(l, busy ? "Getting it" : used(e) ? "This is your wallpaper" : has ? "OK makes it your wallpaper     Hold OK  remove it" : "OK puts it on your TV", 14, Type.regular, 49, 314, busy ? u.accent : Ui.SUB, a * name * (busy ? .7f + .3f * (float) Math.sin(u.time * 5) : 1), Layers.LEFT, 0); if (busy) l.poke(); if (Link.state != Link.ON && !has) u.soft(l, "New ones need the internet", 14, Type.medium, 912, 314, u.accent, a, Layers.RIGHT, 0);
  }
  @Override float fade(float sy, Row q) { return clamp((sy - 300) / 60); }
  @Override void card(Layers l, Row q, int i, float x, float y, float f, float a) {
    if (q.kind == FIND) { u.glass(l, x, y, q.w, q.h, 16, Ui.PANE, a); u.icon(l, Icons.SEARCH, x + 34, y + 30, 20, -1, a); u.text(l, "Search", 17, Type.medium, x + 58, y + 36, -1, a); return; }
    Library.Entry e = entry(q, i); boolean has = q.kind == HERE || q.kind == MINE || u.walls.has(e.id); Layers.Tex p = u.pics.get(l, e.item != null ? u.walls.small(e.item) : e.small, (int) (q.w * d), (int) (q.h * d), false); face(l, p, q, x, y, f, a, 0); if (p == null) l.para(e.title, 12.5f, Type.medium, (x + 12) * d, (y + 14) * d, (q.w - 24) * d, 3, Ui.SUB, a, false);
    if (used(e)) { u.box(l, x + q.w - 27, y + 7, 20, 20, 10, u.accent, a); u.icon(l, Icons.CHECK, x + q.w - 17, y + 17, 12, Ui.DARK, a); } else if (u.walls.busy(e.id)) { u.box(l, x + q.w - 27, y + 7, 20, 20, 10, 0xC0000000, a); u.icon(l, Icons.CLOCK, x + q.w - 17, y + 17, 13, u.accent, a); } else if (has && q.kind != HERE && q.kind != MINE) { u.box(l, x + q.w - 27, y + 7, 20, 20, 10, 0x99000000, a); u.icon(l, Icons.CHECK, x + q.w - 17, y + 17, 12, -1, a); }
  }
  @Override boolean holds() { Row q = row(); Library.Entry e = q == null ? null : entry(q, q.at); return e != null && u.walls.has(e.id); }
  @Override void hold() { Row q = row(); Library.Entry e = entry(q, q.at); if (e == null) return; u.menu.show(q.kind == MINE ? "Remove this photo?" : "Remove this wallpaper?", Arrays.asList("Keep it", "Remove it"), Arrays.asList(() -> { }, () -> { stay = q.at; last = null; String s = u.walls.drop(e.id); if (!s.equals("ok")) u.say(s); })); }
  @Override void press(Row q, int i) { if (q.kind == FIND) { u.show(Ui.SEARCH); return; } Library.Entry e = entry(q, i); if (!u.walls.busy(e.id)) u.wall(e); }
}
