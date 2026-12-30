package com.dogonloop.playerone;
import android.graphics.*;
import java.util.*;
/** Clock, coding stats, the dog, quick icons and the dock of apps that grows under the highlight. */
final class Home {
  static final int TRAY = 0, DOCK = 1, BAR = 2, GOON = 3; private static final float TW = 150, TH = 84.4f, GAP = 14, CY = 396; private static final int[] TRAYS = {Icons.PHONE, Icons.HDMI, Icons.WIFI, Icons.PANEL, -1}; private static final String[] NAMES = {"Phone and cast", "HDMI and inputs", "Wi-Fi", "Quick panel", "My page"};
  static final Set<String> FILMS = new HashSet<>(Arrays.asList("com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "in.startv.hotstar", "com.crunchyroll.crunchyroid", "com.sonyliv", "com.graymatrix.did", "com.plexapp.android", "org.xbmc.kodi", "org.videolan.vlc", "com.google.android.videos", "com.apple.atve.androidtv.appletv"));
  private final Ui u; private final float d; int zone = DOCK, at, tray = 3; private final Spring fx = new Spring(0, 240, .92f), scroll = new Spring(0, 130, 1); private final float[] tl = new float[5]; private float lit, shine, movie, turn, trayName; private String wall = ""; private float wallFor; private final Dog dog;
  Home(Ui u) { this.u = u; d = u.d; dog = new Dog(u); }
  private List<Ui.Art> films, from; private boolean filmsOn;
  List<Ui.Art> apps() { if (!u.hub.movie) return u.arts; if (films == null || from != u.arts) { from = u.arts; films = new ArrayList<>(); for (Ui.Art a : u.arts) if (FILMS.contains(a.app.pkg)) films.add(a); } return films; }

  void paint(Layers l, float dt, float a) {
    po = Part.near(po, poster() ? 1 : 0, 6, dt); low = Part.near(low, zone == BAR ? 0 : 58, 11, dt); float pv = u.pv.v; Opening o = u.opening; aside = Part.near(aside, u.island.open ? 1 : 0, 10, dt); float whole = a;  a *= 1 - .82f * aside; movie = Part.near(movie, u.hub.movie ? 1 : 0, 6, dt); float rest = a * (1 - movie); l.push(0, -46 * pv * d, 1); left(l, dt, a, rest, o); right(l, dt, whole * (1 - .55f * aside), o); goon(l, dt, a, o); l.pop(); l.push(0, (70 * pv + low * po) * d, 1); dock(l, dt, whole * (1 - .45f * aside), o); l.pop(); if (u.hub.on(Hub.DOG)) dog.paint(l, dt, rest * (o == null ? 1 : Part.clamp(o.enter(8))), o == null ? 0 : 1 - o.enter(8));
  }
  private float aside, po, low = 58, big = 1; private final Spring side = new Spring(.5f, 60, 1); /** The big clock behind the character and little else, instead of everything at once. */ boolean poster() { return u.hub.on(Hub.STYLE); }
  private void left(Layers l, float dt, float a, float rest, Opening o) {
    float e0 = o == null ? 1 : o.enter(0), e1 = o == null ? 1 : o.enter(2), e2 = o == null ? 1 : o.enter(4); if (u.hub.on(Hub.PRIVATE) && o == null) { u.icon(l, Icons.MASK, 58, 44, 20, u.accent, a); u.soft(l, "Incognito. Nothing is saved", 18, Type.medium, 76, 50, -1, a, Layers.LEFT, 0); } else if (o == null || o.named()) { u.soft(l, u.greet, 18, Type.medium, 48, 50, -1, a * Part.clamp(e0), Layers.LEFT, 0); if (o == null) u.soft(l, Owner.name, 18, Type.medium, 48 + u.width(l, u.greet, 18, Type.medium), 50, -1, a, Layers.LEFT, 0); }
    l.push((1 - e1) * -240 * d, 0, .75f + .25f * e1, 48 * d, 130 * d, Part.clamp(e1) * (1 - po)); u.soft(l, o == null ? u.clock : o.clock(u.clock), 104, Type.light, 42, 150, -1, a, Layers.LEFT, 0); u.soft(l, u.date, 17, Type.regular, 49, 180, 0xFFE8ECF2, a, Layers.LEFT, 0); l.pop();
    if (po > .01f) time(l, dt, a * po * Part.clamp(e1), (1 - e1) * -90); rest *= 1 - po; GitView.Stats g = u.hub.git; if (g == null || rest < .004f) return; l.push((1 - e2) * -330 * d, 0, rest * Part.clamp(e2)); stats(l, g, 48, 204);
    l.pop();
  }
  private List<Seen.Spot> next = new ArrayList<>(); private int nat; private final float[] nl = new float[3]; private float nv;
  /** What was started in the last weeks and isn't finished: up to three cards between the clock and the apps. */
  private List<Seen.Spot> next() { List<Seen.Spot> l = new ArrayList<>(); if (poster() || !u.hub.on(Hub.GOON)) return l; int max = u.hub.git == null || u.hub.movie ? 3 : 2; long old = System.currentTimeMillis() - 21 * 86_400_000L; for (Seen.Spot s : Seen.get(u.act).list) if (l.size() < max && s.when > old) l.add(s); return l; }
  private void goon(Layers l, float dt, float a, Opening o) {
    List<Seen.Spot> now = next(); if (!now.isEmpty()) next = now; else if (zone == GOON) zone = DOCK; nv = Part.near(nv, now.isEmpty() ? 0 : 1, 7, dt); a *= nv * (o == null ? 1 : Part.clamp(o.enter(5))); if (a < .004f || next.isEmpty()) return; nat = Math.min(nat, next.size() - 1); float x0 = u.hub.git == null || u.hub.movie ? 48 : 334, y = 254, w = 224, h = 54;
    for (int i = 0; i < next.size(); i++) { Seen.Spot s = next.get(i); boolean f = zone == GOON && nat == i && !u.island.open && u.front() == null; nl[i] = Part.near(nl[i], f ? 1 : 0, 15, dt); float k = nl[i], x = x0 + i * (w + 12); l.push(0, 0, 1 + .05f * k, (x + w / 2) * d, (y + h / 2) * d, a); u.glass(l, x, y, w, h, 14, 0x8C101318, 1); if (k > .01f) { l.shade(x * d, y * d, w * d, h * d, 14 * d, u.accent, k * .5f, 20 * d); u.box(l, x, y, w, h, 14, u.accent, k); }
      Layers.Tex t = u.pics.get(l, s.face(), (int) (76 * d), (int) (43 * d), false); if (t != null) l.pic(t, (x + 6) * d, (y + 5.5f) * d, 76 * d, 43 * d, 9 * d, -1, 1); else u.icon(l, Icons.PLAY, x + 44, y + h / 2, 18, Ui.blend(-1, Ui.DARK, k), 1); if (s.len > 0) { u.box(l, x + 12, y + 41, 64, 3, 1.5f, 0x73000000, 1); u.box(l, x + 12, y + 41, Math.max(3, 64 * s.done()), 3, 1.5f, -1, 1); }
      int c = Ui.blend(-1, Ui.DARK, k), c2 = Ui.blend(Ui.SUB, 0xFF23262E, k); String left = s.left(), sub = s.part.isEmpty() ? s.in().isEmpty() ? left : left.isEmpty() ? s.in() : left + ", " + s.in() : s.part; u.text(l, s.show, 13.5f, Type.medium, x + 92, y + 24, c, 1, Layers.LEFT, w - 102); u.text(l, sub, 11.5f, Type.regular, x + 92, y + 41, c2, 1, Layers.LEFT, w - 102); l.pop(); }
  }
  /** GitHub as a game: 100 contributions are one level. */
  void stats(Layers l, GitView.Stats g, float x0, float y0) {
    u.glass(l, x0, y0, 272, 104, 20, 0x59101318, 1); u.text(l, "Level " + (g.total / 100 + 1), 17, Type.bold, x0 + 18, y0 + 30, -1, 1); u.text(l, g.streak > 1 ? g.streak + "-day streak" : String.format(Locale.US, "%,d", g.total) + " contributions", 12, Type.regular, x0 + 254, y0 + 29, Ui.SUB, 1, Layers.RIGHT, 0);
    u.box(l, x0 + 18, y0 + 39, 236, 3.5f, 2, 0x30FFFFFF, 1); u.box(l, x0 + 18, y0 + 39, Math.max(4, 236 * (g.total % 100) / 100f), 3.5f, 2, u.accent, 1);
    int cols = Math.min(26, g.levels.length / 7), off = g.levels.length - cols * 7; float cw = 236f / cols; Layers.Tex t = l.ink(0x617L * 31 + System.identityHashCode(g), 236 * d, 40 * d, c -> { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(-1); for (int i = 0; i < cols * 7; i++) { p.setAlpha(g.levels[off + i] == 0 ? 26 : 55 + 50 * g.levels[off + i]); float x = i / 7 * cw * d, y = i % 7 * 5.7f * d; c.drawRoundRect(x, y, x + (cw - 1.9f) * d, y + 4.3f * d, 1.4f * d, 1.4f * d, p); } }); if (t != null) l.pic(t, (x0 + 18) * d, (y0 + 51) * d, t.w, t.h, 0, u.accent, 1);
  }
  /** The hour as part of the picture: the character stands in front of it. */
  private void time(Layers l, float dt, float a, float dy) {
    Walls.Item i = u.walls.shown(); boolean cut = i != null && i.cut && !u.musicOn && u.hub.val(Hub.DEPTH) > 0; side.to = u.musicOn ? 0 : i == null ? .5f : i.clock; side.step(dt); big = Part.near(big, cut ? 1 : 0, 4, dt); float w = u.width(l, u.clock, 200, Type.bold), x = 48 + (Ui.W - 96 - w) * side.v, y = 226; l.push(0, dy * d, a);
    u.soft(l, u.clock, 200, Type.bold, x, y, -1, .96f, Layers.LEFT, 0); if (big > .01f) l.cut((x - 8) * d, 68 * d, (w + 16) * d, 164 * d, big * a); u.soft(l, u.date, 19, Type.medium, x + w / 2, y + 34, -1, 1, Layers.CENTRE, 0); l.pop();
  }
  private void right(Layers l, float dt, float a, Opening o) {
    trayName = Part.near(trayName, zone == TRAY && !u.island.open ? 1 : 0, 14, dt);
    for (int i = 0; i < 5; i++) {
      boolean f = zone == TRAY && tray == i && !u.island.open && u.front() == null; tl[i] = Part.near(tl[i], f ? 1 : 0, 15, dt); float e = o == null ? 1 : o.enter(3 + i * .7f), cx = 960 - 48 - 18 - (4 - i) * 46, cy = 40 - (1 - e) * 90; l.push(0, 0, 1 + .16f * tl[i], cx * d, cy * d, a * Part.clamp(e) * Part.clamp((cx - 20 - u.island.edge) / 10));
      u.glass(l, cx - 18, cy - 18, 36, 36, 18, Ui.PANE, 1); if (tl[i] > .01f) { l.shade((cx - 18) * d, (cy - 18) * d, 36 * d, 36 * d, 18 * d, u.accent, tl[i] * .6f, 20 * d); u.box(l, cx - 18, cy - 18, 36, 36, 18, u.accent, tl[i]); } if (TRAYS[i] >= 0) u.icon(l, TRAYS[i] == Icons.WIFI ? Link.icon() : TRAYS[i], cx, cy, 19, Ui.blend(TRAYS[i] == Icons.WIFI && Link.state != Link.ON ? u.accent : -1, Ui.DARK, tl[i]), 1); else Me.face(u, l, cx, cy, 31, 1); if (TRAYS[i] == Icons.PANEL && !Update.waiting().isEmpty()) { u.box(l, cx + 7, cy - 19, 13, 13, 6.5f, 0xFF0B0D12, 1); u.box(l, cx + 9, cy - 17, 9, 9, 4.5f, tl[i] > .5f ? -1 : u.accent, 1); } l.pop();
    }
    day(l, a, o);
    // the name of a wallpaper, for a few seconds after it changes
    Walls.Item w = u.walls.shown(); String s = w == null ? "" : w.title; if (!s.equals(wall)) { wall = s; wallFor = 8; } wallFor -= dt; float n = Part.clamp(wallFor) * (1 - trayName) * (u.musicOn ? 0 : 1); if (o == null && n > 0) u.soft(l, wall, 14, Type.medium, 912, 84, 0xFFE8ECF2, a * n, Layers.RIGHT, 0); if (trayName > .01f) u.soft(l, TRAYS[tray] == Icons.WIFI ? Link.cable && Link.state == Link.ON ? "Network cable" : Link.state == Link.ON ? "Wi-Fi: " + Link.words().toLowerCase(Locale.ROOT) : Link.words() : TRAYS[tray] == Icons.PANEL && !Update.waiting().isEmpty() ? "Quick panel: update ready" : NAMES[tray], 14, Type.medium, 912, 84, -1, a * trayName, Layers.RIGHT, 0);
  }
  private List<Day.Item> plan = new ArrayList<>(); private final String[] head = {""}; private long planAt; private float dv;
  /** What the calendar on the phone still has for today. */
  private void day(Layers l, float a, Opening o) {
    long t = android.os.SystemClock.elapsedRealtime(); if (planAt == 0 || t - planAt > 15_000) { planAt = t; plan = Day.next(u.act, head); } dv = Part.near(dv, plan.isEmpty() || u.musicOn || u.hub.movie || poster() ? 0 : 1, 6, .016f); float e = o == null ? 1 : o.enter(5); a *= dv * Part.clamp(e); if (a < .01f || plan.isEmpty()) return; int n = Math.min(3, plan.size()); float h = 40 + n * 38, x = 690 + (1 - e) * 260, y = 104; l.push(0, 0, a); u.glass(l, x, y, 222, h, 20, 0x8C101318, 1); u.text(l, head[0], 15, Type.bold, x + 18, y + 27, -1, 1); if (plan.size() > 3) u.text(l, "+" + (plan.size() - 3), 12, Type.regular, x + 204, y + 26, Ui.SUB, 1, Layers.RIGHT, 0);
    for (int i = 0; i < n; i++) { Day.Item q = plan.get(i); float yy = y + 40 + i * 38; u.box(l, x + 18, yy + 2, 3, 27, 1.5f, q.color, 1); u.text(l, q.name, 14, Type.medium, x + 30, yy + 13, -1, 1, Layers.LEFT, 176); u.text(l, Day.time(q), 12, Type.regular, x + 30, yy + 28, Ui.SUB, 1, Layers.LEFT, 176); } l.pop();
  }
  /** Size of a tile by its distance from the highlight, like the dock on a Mac. */
  private float size(float i) { float q = i - fx.v; return 1 + lit * .26f * (float) Math.exp(-q * q * 1.15f); }
  private void dock(Layers l, float dt, float a, Opening o) {
    List<Ui.Art> x = apps(); if (x.isEmpty()) return; if (at >= x.size()) at = x.size() - 1; boolean f = zone == DOCK && !u.island.open && u.front() == null && u.page < 0; lit = Part.near(lit, f ? 1 : 0, 12, dt); fx.to = at; fx.step(dt); turn = Part.near(turn, Math.max(-.22f, Math.min(.22f, fx.s * .035f)), 14, dt); shine += dt * 1.15f;
    float all = x.size() * (TW + GAP) - GAP, view = Ui.W - 96; float mid = at * (TW + GAP) + TW / 2; scroll.to = all <= view ? 0 : Math.max(0, Math.min(all - view, mid - view / 2)); scroll.step(dt); u.scene.pan(x.size() < 2 ? 0 : at / (x.size() - 1f) * 2 - 1, zone == TRAY || u.island.open ? -.8f : zone == BAR ? .7f : .15f); List<String> open = u.hub.open(); if (u.page < 0 && u.front() == null) { float lx = 48 + at * (TW + GAP) + TW / 2 - scroll.v; u.scene.light(zone == TRAY ? .9f : zone == BAR || u.island.open ? .5f : lx / 960, zone == TRAY || u.island.open ? .08f : zone == BAR ? .9f : .72f, .95f); }
    // neighbours make room, spreading out from the middle of the highlight
    int n = x.size(); float[] px = new float[n], sz = new float[n]; float sum = 48 - scroll.v, extra = 0; for (int i = 0; i < n; i++) { sz[i] = size(i); float w = TW * sz[i]; px[i] = sum + w / 2; sum += w + GAP; extra += w - TW; } float shift = extra * Math.min(1, (fx.v + .5f) / Math.max(1, n)) ; if (all > view) shift = extra * .5f; for (int i = 0; i < n; i++) px[i] -= n == 1 ? 0 : shift * lit;
    if (at == 0) { float over = 48 + TW * .13f * lit - (px[0] - TW * sz[0] / 2); if (over > 0) for (int i = 0; i < n; i++) px[i] += over; }
    for (int pass = 0; pass < 2; pass++) for (int i = 0; i < n; i++) {
      boolean hot = i == Math.round(fx.v); if (hot != (pass == 1)) continue; float s = sz[i], w = TW * s, h = TH * s; if (px[i] + w < -40 || px[i] - w > Ui.W + 40) continue; float e = o == null ? 1 : o.enter(5 + Math.min(i, 6) * .55f), y = CY - (s - 1) * 26 + (1 - e) * 210, g = (s - 1) / .26f, fly = o == null ? 0 : 1 - e; Ui.Art t = x.get(i); l.push(fly * (px[i] - 480) * .5f * d, 0, 1 + .55f * fly, px[i] * d, y * d, Part.clamp(e) * a);
      l.shade((px[i] - w / 2) * d, (y - h / 2 + 7) * d, w * d, h * d, 13 * d, 0xFF000000, .34f + .16f * g, (16 + 12 * g) * d); if (hot && lit > .01f) l.shade((px[i] - w / 2) * d, (y - h / 2) * d, w * d, h * d, 13 * d, t.glow, g * .7f, 46 * d);
      l.card(l.put(Layers.id(t.app.pkg) + System.identityHashCode(t.pic), t.pic), (px[i] - w / 2) * d, (y - h / 2) * d, w * d, h * d, 12 * s * d, 1, hot && lit > .5f ? shine : 0, (hot ? turn : 0) + fly * (i % 2 == 0 ? .9f : -.9f)); if (hot && lit > .01f) l.aura((px[i] - w / 2 - 3) * d, (y - h / 2 - 3) * d, (w + 6) * d, (h + 6) * d, 15 * s * d, u.accent, lit);
      if (open.contains(t.app.pkg)) u.box(l, px[i] - 2.5f, y + h / 2 + 7, 5, 5, 2.5f, u.accent, 1); if (hot && g > .4f) u.soft(l, t.app.label, 13, Type.medium, px[i], y - h / 2 - 12, -1, (g - .4f) / .6f, Layers.CENTRE, 220); l.pop();
    }
  }
  boolean holds() { return zone == DOCK || zone == GOON; } void hold() { if (zone == GOON) { if (nat < next.size()) { Seen.Spot s = next.get(nat); u.menu.show(s.show, Arrays.asList("Go on watching", "Remove it from here"), Arrays.asList(() -> go(s), () -> { Seen.get(u.act).drop(s); u.hub.changed.run(); })); } return; } if (zone == DOCK && at < apps().size()) u.options(apps().get(at)); }
  private void up() { if (u.island.has()) u.island.open(); else { zone = TRAY; tray = 3; } }
  private void go(Seen.Spot s) { u.sounds.drop(); String a = Seen.go(u.act, s); if (!a.equals("ok")) u.say(a); }
  void key(int k, int n) {
    int was = zone * 100 + (zone == DOCK ? at : zone == TRAY ? tray : zone == GOON ? nat : 0); List<Ui.Art> x = apps(); if (k == Ui.BACK) { zone = DOCK; at = 0; }
    else if (zone == DOCK) { if (k == Ui.LEFT) at = Math.max(0, at - 1); else if (k == Ui.RIGHT) at = Math.min(Math.max(0, x.size() - 1), at + 1); else if (k == Ui.DOWN && n == 0) zone = BAR; else if (k == Ui.UP && n == 0) { if (!next().isEmpty()) { zone = GOON; nat = 0; } else up(); } else if (k == Ui.OK && at < x.size()) u.run(x.get(at)); }
    else if (zone == GOON) { if (k == Ui.LEFT) nat = Math.max(0, nat - 1); else if (k == Ui.RIGHT) nat = Math.min(next.size() - 1, nat + 1); else if (k == Ui.DOWN && n == 0) zone = DOCK; else if (k == Ui.UP && n == 0) up(); else if (k == Ui.OK && nat < next.size()) go(next.get(nat)); }
    else if (zone == TRAY) { if (k == Ui.LEFT) { if (tray > 0) tray--; else if (u.island.has()) { zone = DOCK; u.island.open(); } } else if (k == Ui.RIGHT) tray = Math.min(4, tray + 1); else if (k == Ui.DOWN) zone = DOCK; else if (k == Ui.OK) { u.sounds.drop(); if (tray == 0) u.phone.open(); else if (tray == 1) u.sockets.open(); else if (tray == 2) u.act.wifi(); else if (tray == 3) u.quick.open(); else u.me.open(); } }
    else if (k == Ui.UP) zone = DOCK; else { u.bar.key(k, n); return; }
    int now = zone * 100 + (zone == DOCK ? at : zone == TRAY ? tray : zone == GOON ? nat : 0); if (now != was) { u.sounds.tick(); shine = 0; }
  }
}
