package com.dogonloop.playerone;
import java.util.*;
/** The free episodes of one show. OK plays one in the YouTube app, which goes on to the next one by itself. */
final class Episodes extends Rows {
  private static final int ACROSS = 4; private Titles.Title t; private Free f; private Show s; private String last = ""; Episodes(Ui u) { super(u); start = 266; focusAt = 266; tail = 40; }
  void show(Titles.Title x) {
    t = x; f = x.free; last = u.titles.last(f); s = Show.of(u.act, Titles.bare(t.name), true, u.hub.changed); List<Row> l = new ArrayList<>(); int to = 0; for (int i = 0; i < f.eps.size(); i += ACROSS) { Row q = new Row("", 0, Math.min(ACROSS, f.eps.size() - i), 205.5f, 115.6f); q.grid = true; q.tag = f.eps.subList(i, i + q.n); for (int k = 0; k < q.n; k++) if (ep(q, k).id.equals(last)) { to = l.size(); q.at = k; } l.add(q); }
    rows = l; r = to; float all = tops(); y.jump(Math.max(0, Math.min(Math.max(0, all - Ui.H), rows.get(r).top - focusAt))); open(); u.sounds.drop();
  }
  @SuppressWarnings("unchecked") private static Free.Ep ep(Row q, int i) { return ((List<Free.Ep>) q.tag).get(i); }
  @Override boolean inside() { return open && u.front() == this; } @Override float radius(Row q) { return 10; } @Override float fade(float sy, Row q) { return clamp((sy - 196) / 56); }
  @Override void paint(Layers l, float dt, float a) {
    if (f == null) return; super.paint(l, dt, a); Row q = row(); if (q == null) return; Free.Ep e = ep(q, q.at); l.push((1 - clamp(vis.v)) * 40 * d, 0, a); Layers.Tex g = t.logo.isEmpty() ? null : u.pics.get(l, t.logo, (int) (240 * d), (int) (54 * d), true); if (g != null) l.pic(g, 48 * d, 92 * d - g.h, g.w, g.h, 0, -1, l.fresh(g)); else u.soft(l, t.name, 26, Type.bold, 48, 86, -1, 1, Layers.LEFT, 520);
    u.soft(l, f.eps.size() + (f.eps.size() == 1 ? " episode" : " episodes") + ", free on YouTube" + (f.by.isEmpty() ? "" : " from " + f.by), 14, Type.medium, 912, 84, Ui.SUB, 1, Layers.RIGHT, 0);
    String[] n = s == null || t.type.equals("anime") && e.season == 0 && !Titles.bare(t.name).equals(t.name) ? null : s.episode(e.part); u.soft(l, e.part + (n == null ? "" : "   " + n[0]), 22, Type.bold, 48, 134, -1, 1, Layers.LEFT, 860); String story = n == null || n[1].isEmpty() ? t.text : n[1]; l.para(story, 14.5f, Type.regular, 49 * d, 146 * d, 620 * d, 3, Ui.SUB, 1, true); l.pop();
  }
  @Override void card(Layers l, Row q, int i, float x, float y, float f, float a) {
    Free.Ep e = ep(q, i); face(l, u.pics.get(l, "https://i.ytimg.com/vi/" + e.id + "/hqdefault.jpg", (int) (q.w * d), (int) (q.h * d), false), q, x, y, f, a, 0); boolean on = e.id.equals(last); float z = 1 + .1f * f, bx = x - (q.w * z - q.w) / 2 + 9, by = y + q.h + (q.h * z - q.h) / 2 - 31, w = Math.max(30, u.width(l, e.num, 14, Type.bold) + 18); u.box(l, bx, by, w, 22, 11, on ? u.accent : 0xC0080A0F, a); u.text(l, e.num, 14, Type.bold, bx + w / 2, by + 16, on ? Ui.DARK : -1, a, Layers.CENTRE, 0);
    float tw = u.width(l, e.len, 12, Type.medium) + 14, ex = x + q.w + (q.w * z - q.w) / 2 - 9 - tw; u.box(l, ex, by, tw, 22, 11, 0xC0080A0F, a); u.text(l, e.len, 12, Type.medium, ex + tw / 2, by + 15.4f, 0xFFDCE1EA, a, Layers.CENTRE, 0);
  }
  @Override void press(Row q, int i) { Free.Ep e = ep(q, i); last = e.id; if (!u.titles.play(f, e, Titles.bare(t.name))) u.say("Couldn't open YouTube"); }
  @Override void edge(int k, int n) { if (k == Ui.RIGHT && r < rows.size() - 1) { r++; rows.get(r).at = 0; } else if (k == Ui.LEFT && r > 0) { r--; rows.get(r).at = rows.get(r).n - 1; } }
  @Override void key(int k, int n) { if (k == Ui.BACK) { close(); return; } if (k == Ui.UP && r == 0) return; super.key(k, n); }
}
