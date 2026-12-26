package com.dogonloop.playerone;
/** The screen when nobody is using the TV: a full screen 3D picture with the time standing behind the character. */
final class Rest extends Part {
  private String[] thought; private float line, since; private String url; private final Spring side = new Spring(.5f, 60, 1); private float big = 1; Rest(Ui u) { super(u); }
  @Override void open() { super.open(); thought = u.thought(); since = 0; line = 0; url = PhoneService.url(u.act); u.walls.since = android.os.SystemClock.elapsedRealtime(); } @Override void close() { super.close(); u.walls.show(); }
  @Override void paint(Layers l, float dt, float a) {
    Walls.Item i = u.walls.shown(); boolean cut = i != null && i.cut && u.hub.val(Hub.DEPTH) > 0; side.to = i == null ? .5f : i.clock; side.step(dt); big = near(big, cut ? 1 : 0, 3, dt); since += dt; if (since > 34) { line = near(line, 0, 3, dt); if (line == 0) { since = 0; thought = u.thought(); } } else if (since > 1.5f) line = near(line, 1, 1.6f, dt);
    u.scene.light(.5f + .62f * (float) Math.sin(u.time * .31f), .38f + .34f * (float) Math.cos(u.time * .23f), 1.25f); float sx = (float) Math.sin(u.time * .045f) * 6, sy = (float) Math.cos(u.time * .037f) * 4, w = u.width(l, u.clock, 200, Type.bold), x = mix(56, Ui.W - 56 - w, side.v), y = 214; l.push(sx * d, sy * d, a);
    if (big > .01f) { u.text(l, u.clock, 200, Type.bold, x, y, -1, big * .94f); l.cut((x - 20) * d, 20 * d, (w + 40) * d, 204 * d, big * a); u.soft(l, u.date, 19, Type.medium, x + w / 2, y + 34, -1, big, Layers.CENTRE, 0); } if (big < .99f) { u.soft(l, u.clock, 104, Type.light, 50, 438, -1, 1 - big, Layers.LEFT, 0); u.soft(l, u.date, 17, Type.regular, 56, 466, -1, 1 - big, Layers.LEFT, 0); }
    if (thought != null && line > .01f) { float ty = big > .5f ? 452 : 340; ty = big > .5f ? 462 : 66; l.para(thought[0], 17, Type.medium, 56 * d, (ty - 20 + (1 - line) * 8) * d, 520 * d, 2, -1, line, true); if (thought.length > 1) { float n = l.width(thought[0], 17, Type.medium) > 520 * d ? 2 : 1; u.soft(l, thought[1], 13.5f, Type.regular, 56, ty + n * 23, Ui.SUB, line, Layers.LEFT, 0); } }
    if (url != null) { u.soft(l, "Lost the remote?", 12.5f, Type.medium, 846, 490, -1, .85f, Layers.RIGHT, 0); u.soft(l, "Scan to use your phone", 12.5f, Type.regular, 846, 507, Ui.SUB, .85f, Layers.RIGHT, 0); u.box(l, 858, 458, 62, 62, 8, -1, .88f); l.pic(u.qr(l, url), 860 * d, 460 * d, 58 * d, 58 * d, 0, -1, .92f); } l.pop();
  }
}
