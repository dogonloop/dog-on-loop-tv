package com.dogonloop.playerone;
import java.util.*;
/** Every app, sorted by what it does, and below them good ones that are still missing. Holding OK shows more choices. */
final class AppsPage extends Rows {
  private List<Ui.Art> from; private int won = -1; AppsPage(Ui u) { super(u); focusAt = 190; start = 80; }
  private void fill() {
    if (from == u.arts && won == u.hub.won.count()) return; from = u.arts; won = u.hub.won.count(); List<Row> l = new ArrayList<>(); for (int g = 0; g < Apps.GROUPS.length; g++) { List<Ui.Art> x = new ArrayList<>(); for (Ui.Art a : u.arts) if (Apps.group(a.app) == g) x.add(a); for (int i = 0; i < x.size(); i += 5) { List<Ui.Art> s = x.subList(i, Math.min(x.size(), i + 5)); Row q = new Row(i == 0 ? Apps.GROUPS[g] : "", 0, s.size(), 161.6f, 91); q.grid = true; q.tag = s; l.add(q); } }
    for (int g = 0; g < Shop.GROUPS.length; g++) { List<Shop.Offer> x = Shop.missing(u.act, g); for (int i = 0; i < x.size(); i += 4) { List<Shop.Offer> s = x.subList(i, Math.min(x.size(), i + 4)); Row q = new Row(i == 0 ? Shop.GROUPS[g] : "", 2, s.size(), 205.5f, 62); q.grid = true; q.tag = s; l.add(q); } }
    Row t = new Row("Trophies, " + won + " of " + Trophies.ALL.length, 1, Trophies.ALL.length, 210, 66); l.add(t); set(l);
  }
  @Override void open() { fill(); super.open(); }
  @Override void paint(Layers l, float dt, float a) { fill(); super.paint(l, dt, a); float hint = r == 0 && inside() ? 1 : 0; tip = near(tip, hint, 6, dt); if (tip > .01f) u.soft(l, "Hold OK for more", 12.5f, Type.regular, 912, rows.isEmpty() ? 100 : rows.get(0).top - y.v - 12, Ui.SUB, a * tip, Layers.RIGHT, 0); } private float tip;
  @SuppressWarnings("unchecked") private Ui.Art art(Row q, int i) { return ((List<Ui.Art>) q.tag).get(i); }
  @Override void card(Layers l, Row q, int i, float x, float y, float f, float a) {
    if (q.kind == 0) { Ui.Art t = art(q, i); face(l, l.put(Layers.id(t.app.pkg) + System.identityHashCode(t.pic), t.pic), q, x, y, f, a, t.glow); if (u.hub.open().contains(t.app.pkg)) { u.box(l, x + q.w - 13, y + 7, 7, 7, 3.5f, 0xFF000000, a * .6f); u.box(l, x + q.w - 12, y + 8, 5, 5, 2.5f, u.accent, a); } return; }
    if (q.kind == 2) { Shop.Offer o = offer(q, i); if (f > .02f) l.shade(x * d, y * d, q.w * d, q.h * d, 14 * d, o.tint, a * .45f * f, 30 * d); u.glass(l, x, y, q.w, q.h, 14, Ui.PANE, a); u.box(l, x + 14, y + 15, 32, 32, 16, o.tint, a * (.75f + .25f * f)); u.icon(l, Icons.PLUS, x + 30, y + 31, 15, 0xFF0B0D12, a); u.text(l, o.name, 15, Type.medium, x + 57, y + 28, -1, a, Layers.LEFT, 140); u.text(l, o.what, 12, Type.regular, x + 57, y + 45, Ui.SUB, a, Layers.LEFT, 140); return; }
    String[] t = Trophies.ALL[i]; boolean got = u.hub.won.has(t[0]); u.glass(l, x, y, q.w, q.h, 14, Ui.PANE, a); u.box(l, x + 14, y + 17, 32, 32, 16, got ? u.accent : 0x26FFFFFF, a); u.icon(l, got ? Icons.CHECK : Icons.PAD, x + 30, y + 33, 17, got ? Ui.DARK : 0x80FFFFFF, a); u.text(l, t[1], 14.5f, Type.medium, x + 58, y + 30, got ? -1 : Ui.DIM, a); u.text(l, t[2], 12, Type.regular, x + 58, y + 47, Ui.DIM, a, Layers.LEFT, 142);
  }
  @Override boolean holds() { Row q = row(); return q != null && q.kind == 0; } @Override void hold() { Row q = row(); u.options(art(q, q.at)); } @Override void press(Row q, int i) { if (q.kind == 0) u.run(art(q, i)); else if (q.kind == 2 && !Shop.open(u.act, offer(q, i).pkg)) u.say("This TV has no Play Store"); }
  @SuppressWarnings("unchecked") private Shop.Offer offer(Row q, int i) { return ((List<Shop.Offer>) q.tag).get(i); }
}
