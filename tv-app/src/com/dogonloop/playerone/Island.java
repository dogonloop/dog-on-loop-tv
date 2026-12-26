package com.dogonloop.playerone;
import android.graphics.*;
import java.util.*;
/** The black pill at the top. It shows the weather or the song, says things, and opens into the player and the list of open apps. */
final class Island {
  private static final int[] BUTTONS = {Icons.PREV, Icons.PLAY, Icons.NEXT, Icons.FULL, Icons.COLOURS, Icons.CLOSE};
  private final Ui u; private final float d; /** How far it reaches to the right, so the buttons there can make room. */ float edge = 555; boolean open; private int row, col; private final Spring w = new Spring(150, 210, .74f), h = new Spring(34, 210, .74f), op = new Spring(0, 150, 1), cx = new Spring(480, 160, 1); private String said; private long until; private String cur = "", art = "", oldCur = "", oldArt = ""; private float swap = 1, lit, bx, by, bw, bh, shift; private final Map<String, float[]> place = new HashMap<>(); private List<String> apps = new ArrayList<>();
  Island(Ui u) { this.u = u; d = u.d; }
  boolean has() { return u.hub.song != null || !u.hub.open().isEmpty(); }
  void open() { if (!has()) return; open = true; row = u.hub.song != null ? 0 : 1; col = row == 0 ? 1 : 0; bw = 0; u.sounds.tick(); u.touch(); }
  void close() { open = false; }
  void say(String s, int ms) { said = s; until = android.os.SystemClock.elapsedRealtime() + ms; u.layers.poke(); }
  void paint(Layers l, float dt, float a) {
    if (a < .004f) return; Music m = u.hub.song; long now = android.os.SystemClock.elapsedRealtime(); if (said != null && now > until) said = null; if (open) { apps = u.hub.open(); if (m == null && apps.isEmpty()) close(); else if (row == 0 && m == null) { row = 1; col = 0; } else if (row == 1 && apps.isEmpty()) { row = 0; col = 1; } }
    boolean busy = u.page >= 0 || u.focus.open || u.sing.open || u.rest.open; float gone = busy && said == null && !open ? 0 : 1; shift = Part.near(shift, gone, 9, dt); op.to = open ? 1 : 0; op.step(dt); float o = Part.clamp(op.v), e = u.opening == null ? 1 : u.opening.enter(1);
    boolean song = said == null && m != null && m.playing, timed = said == null && u.hub.timer.on(); String t = said != null ? said : timed ? (u.hub.timer.runs() ? "Timer  " : "Paused  ") + u.hub.timer.clock() : song ? m.title : u.hub.weather, s = song && !timed && m.artist != null ? m.artist : ""; if (timed && cur.matches("(Timer|Paused)  .*") && !t.equals(cur)) { cur = t; art = s; } if (!t.equals(cur) || !s.equals(art)) { oldCur = cur; oldArt = art; cur = t; art = s; swap = 0; } swap = Math.min(1, swap + dt * 3.4f);
    float size = said != null ? 16 : 14, tw = Math.min(said != null ? 520 : 250, u.width(l, cur, size, Type.medium)), sw = art.isEmpty() ? 0 : Math.min(150, u.width(l, art, 14, Type.regular)) + 8, pw = 30 + tw + sw + (song ? 58 : 0); boolean two = m != null && !apps.isEmpty(); float full = open ? (m != null ? 164 : 0) + (apps.isEmpty() ? 0 : 122) + (m != null && apps.isEmpty() ? 26 : 0) + (m == null ? 8 : 0) : 0;
    w.to = open ? 440 : pw; h.to = open ? full : said != null ? 44 : 34; w.step(dt); h.step(dt); cx.to = u.page >= 0 && !open ? 912 - pw / 2 : 480; cx.step(dt); float x = cx.v - w.v / 2; edge = open ? 0 : x + w.v; float y = 22 - (1 - e) * 90 - (1 - shift) * 74, r = Math.min(h.v / 2, 30); a *= Part.clamp(shift * 1.4f); if (a < .004f) return;
    l.shade(x * d, (y + 6) * d, w.v * d, h.v * d, r * d, 0xFF000000, a * (.35f + .25f * o), 24 * d); u.box(l, x, y, w.v, h.v, r, 0xFF000000, a * .96f); if (u.musicOn) l.ring(x * d, y * d, w.v * d, h.v * d, r * d, u.accent, a * .22f * (1 - o));
    float pill = a * Part.clamp(1 - o * 2.4f), base = y + h.v / 2 + size * .36f; if (pill > .01f) {
      l.clip(x * d, y * d, w.v * d, h.v * d); float tx = x + 15 + (song ? 32 : 0); if (song) { cover(l, x + 7, y + h.v / 2 - 12.5f, 25, 7, pill); for (int i = 0; i < 4; i++) { float b = 4 + 10 * Math.abs((float) Math.sin(u.time * (3.1f + i * .9f) + i * 1.7f)); u.box(l, x + w.v - 30 + i * 4.6f, y + h.v / 2 - b / 2, 2.6f, b, 1.3f, u.accent, pill); } }
      float in = swap * swap * (3 - 2 * swap); line(l, cur, art, size, tx, base + (1 - in) * 16, pill * in); if (swap < 1) line(l, oldCur, oldArt, size, tx, base - in * 16, pill * (1 - in)); l.unclip();
    }
    float card = a * Part.clamp(o * 2 - 1); if (card > .01f) { l.clip(x * d, y * d, w.v * d, h.v * d); l.push((cx.v - 480) * d, 0, card); card(l, dt, m, y); l.pop(); l.unclip(); }
  }
  private void line(Layers l, String a, String b, float size, float x, float y, float al) { float w = l.text(a, size, Type.medium, x * d, y * d, -1, al, Layers.LEFT, (said != null ? 520 : 250) * d, false) / d; if (!b.isEmpty()) u.text(l, b, 14, Type.regular, x + w + 8, y, Ui.DIM, al, Layers.LEFT, 150); }
  private void cover(Layers l, float x, float y, float s, float r, float a) { Bitmap b = u.hub.cover; if (b == null) { u.box(l, x, y, s, s, r, 0xFF262C39, a); u.icon(l, Icons.WAVE, x + s / 2, y + s / 2, s * .5f, Ui.SUB, a); return; } Layers.Tex t = l.make(Layers.mix(0xC0L + (int) s, System.identityHashCode(b)), s * d, s * d, c -> c.drawBitmap("HARDWARE".equals(String.valueOf(b.getConfig())) ? b.copy(Bitmap.Config.ARGB_8888, false) : b, null, new RectF(0, 0, s * d, s * d), new Paint(Paint.FILTER_BITMAP_FLAG))); l.pic(t, x * d, y * d, s * d, s * d, r * d, -1, a); }
  static String time(long ms) { long s = Math.max(0, ms) / 1000; return s / 60 + (s % 60 < 10 ? ":0" : ":") + s % 60; }
  private void card(Layers l, float dt, Music m, float y0) {
    float x = 260, y = y0 + 18, tx, ty, tw, th; lit = 1; String hint = ""; float hy = 0; tx = ty = tw = th = 0;
    if (m != null) {
      cover(l, x + 18, y, 78, 12, 1); u.text(l, m.title, 19, Type.bold, x + 112, y + 22, -1, 1, Layers.LEFT, 308); u.text(l, m.artist, 14, Type.regular, x + 112, y + 42, Ui.SUB, 1, Layers.LEFT, 308); long p = u.sing.position(m); if (m.len > 0) { u.text(l, time(p), 11.5f, Type.regular, x + 112, y + 76, Ui.SUB, 1); u.text(l, time(m.len), 11.5f, Type.regular, x + 420, y + 76, Ui.SUB, 1, Layers.RIGHT, 0); u.box(l, x + 112, y + 56, 308, 4, 2, 0x38FFFFFF, 1); u.box(l, x + 112, y + 56, Math.max(4, 308 * Math.min(1, p / (float) m.len)), 4, 2, u.accent, 1); }
      float by0 = y + 92; for (int i = 0; i < 6; i++) { float bx0 = x + 48 + i * 60; u.box(l, bx0, by0, 44, 44, 22, 0x26FFFFFF, 1); if (row == 0 && col == i) { tx = bx0; ty = by0; tw = 44; th = 44; } } y += 146;
    }
    if (!apps.isEmpty()) {
      if (m == null) y -= 4; u.text(l, row == 1 ? col < apps.size() ? "OK closes " + name(apps.get(col)) : "OK closes everything" : "Open apps", 13, Type.medium, x + 20, y + 14, row == 1 ? -1 : Ui.SUB, 1); int n = apps.size() + (apps.size() > 1 ? 1 : 0); float room = 400, step = Math.min(96, (room - 86) / Math.max(1, n - 1f)); if (n <= 4) step = 96;
      for (int i = 0; i < n; i++) { float ax = x + 20 + i * step, ay = y + 28; if (row == 1 && col == i) { tx = ax; ty = ay; tw = 86; th = 49; } }
      float gx = bx, gw = bw; for (int i = 0; i < n; i++) if (!(row == 1 && col == i)) app(l, dt, i, x + 20 + i * step, y + 28, false); if (row == 1) app(l, dt, col, x + 20 + col * step, y + 28, true); y += 122;
    }
    if (bw == 0) { bx = tx; by = ty; bw = tw; bh = th; } bx = Part.near(bx, tx, 20, dt); by = Part.near(by, ty, 20, dt); bw = Part.near(bw, tw, 20, dt); bh = Part.near(bh, th, 20, dt);
    if (row == 0 && m != null) { l.shade(bx * d, by * d, bw * d, bh * d, 22 * d, u.accent, .5f, 18 * d); u.box(l, bx, by, bw, bh, 22, u.accent, 1); if (apps.isEmpty()) u.text(l, new String[]{"Previous song", m.playing ? "Pause" : "Play", "Next song", "Full screen and lyrics", u.hub.on(Hub.LOOK) ? "Switch to my wallpaper" : "Switch to album colours", "Close the music app"}[col], 12, Type.regular, 480, y0 + 178, Ui.SUB, 1, Layers.CENTRE, 0); } else l.ring((bx - 2) * d, (by - 2) * d, (bw + 4) * d, (bh + 4) * d, 11 * d, u.accent, 1);
    if (m != null) for (int i = 0; i < 6; i++) { float q = y0 + 18 + 92 + 22, c = x + 48 + i * 60 + 22, on = Part.clamp(1 - Math.abs(bx + bw / 2 - c) / 24) * (row == 0 ? 1 : 0); u.icon(l, i == 1 && m.playing ? Icons.PAUSE : BUTTONS[i], c, q, 20, Ui.blend(i == 4 && !u.hub.on(Hub.LOOK) ? 0x80FFFFFF : -1, Ui.DARK, on), 1); }
  }
  private String name(String pkg) { for (Ui.Art a : u.arts) if (a.app.pkg.equals(pkg)) return a.app.label; return "this app"; }
  private void app(Layers l, float dt, int i, float x, float y, boolean on) {
    String p = i < apps.size() ? apps.get(i) : "all"; float[] q = place.get(p); if (q == null) place.put(p, q = new float[]{x, 0}); q[0] = Part.near(q[0], x, 14, dt); q[1] = Part.near(q[1], on ? 1 : 0, 14, dt); x = q[0]; if (i >= apps.size()) { u.box(l, x, y, 86, 49, 9, 0xFF262C39, 1); u.text(l, "Close all", 13, Type.medium, x + 43, y + 29, -1, 1, Layers.CENTRE, 0); return; }
    Ui.Art a = null; for (Ui.Art z : u.arts) if (z.app.pkg.equals(p)) a = z; if (a != null) l.pic(l.put(Layers.id(p) + System.identityHashCode(a.pic), a.pic), x * d, y * d, 86 * d, 49 * d, 9 * d, -1, 1); else u.box(l, x, y, 86, 49, 9, 0xFF262C39, 1);
    if (q[1] > .01f) { u.box(l, x, y, 86, 49, 9, 0xFF000000, .55f * q[1]); u.icon(l, Icons.CLOSE, x + 43, y + 24.5f, 22, -1, q[1]); }
  }
  void key(int k, int n) {
    Music m = u.hub.song; int was = row * 10 + col; if (k == Ui.BACK) { close(); return; } int last = row == 0 ? 5 : apps.size() - (apps.size() > 1 ? 0 : 1);
    if (k == Ui.LEFT) col = Math.max(0, col - 1); else if (k == Ui.RIGHT) { if (col < last) col++; else if (n == 0) { close(); u.home.zone = Home.TRAY; u.home.tray = 0; u.sounds.tick(); return; } } else if (k == Ui.UP) { if (row == 1 && m != null) { row = 0; col = 1; } }
    else if (k == Ui.DOWN && n == 0) { if (row == 0 && !apps.isEmpty()) { row = 1; col = 0; } else { close(); u.home.zone = Home.DOCK; u.sounds.tick(); return; } } else if (k == Ui.OK) press(m); if (row * 10 + col != was) u.sounds.tick();
  }
  private void press(Music m) {
    u.sounds.drop(); if (row == 1) { if (col >= apps.size()) { for (String p : new ArrayList<>(apps)) u.hub.close(p); close(); u.say("Everything is closed"); } else { u.hub.close(apps.get(col)); apps = u.hub.open(); col = Math.max(0, Math.min(col, apps.size() - 1)); if (apps.isEmpty() && u.hub.song == null) { close(); u.say("Closed"); } } return; } if (m == null) return;
    if (col == 0) u.hub.skip(-1); else if (col == 1) u.hub.toggle(); else if (col == 2) u.hub.skip(1); else if (col == 3) { close(); u.sing.open(); } else if (col == 4) u.hub.turn(Hub.LOOK, 1); else { u.hub.close(m.player.getPackageName()); u.say("Music closed"); if (u.hub.open().isEmpty()) close(); }
  }
}
