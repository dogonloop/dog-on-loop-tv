package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
/** What plays on the TV, as a panel: place, volume and four small menus for quality, subtitles, sound and speed. */
final class Player {
  private final Main m; private TextView name, info, at, len, loud, ears; private Slide seek, volume; private ImageView play, quiet; private TextView next, skip; private LinearLayout menus, line; private String was = "";
  Player(Main x) { m = x; }
  void open() {
    LinearLayout l = m.panel("player", null, null); was = "-"; l.addView(name = text(m, "", 21, true, WHITE), wide(4)); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END); l.addView(info = one(text(m, "Starting on " + m.tv.name, 14, false, GREY)), wide(6));
    l.addView(seek = new Slide(m, "Place in the film", (v, done) -> { long n = m.tv.now.optLong("len"); at.setText(Main.clock((long) (v * n))); if (done) m.tv.tell("seek", String.valueOf((long) (v * n))); }), wide(10)); LinearLayout t = row(m); t.addView(at = text(m, "0:00", 13, false, GREY), share(8)); t.addView(len = text(m, "", 13, false, GREY)); t.setPadding(0, 0, dp(8), 0); l.addView(t);
    LinearLayout b = row(m); b.setGravity(Gravity.CENTER); b.addView(skip("Back 10 seconds", 1, "-10000")); play = icon(m, R.drawable.i_pause, "Pause or play", DARK, 72, () -> m.tv.tell("toggle", "")); play.setBackground(tap(WARM, 36)); LinearLayout.LayoutParams q = box(72, 72); q.leftMargin = q.rightMargin = dp(26); b.addView(play, q); b.addView(skip("Forward 10 seconds", -1, "10000")); l.addView(b, wide(10));
    LinearLayout v = row(m); v.addView(quiet = icon(m, R.drawable.i_louder, "Mute", WHITE, 44, m::mute)); v.addView(volume = new Slide(m, "Volume", (x, done) -> { m.loud(x, done); loud.setText(m.loudText(x)); }), share(0)); v.addView(loud = text(m, "", 14, true, WHITE), box(36, -2)); loud.getLayoutParams().height = -2; loud.setGravity(Gravity.RIGHT); l.addView(v, wide(12));
    menus = column(m); l.addView(menus, wide(10)); l.addView(skip = button(m, "Skip intro", true, m.tv::skip), wide(14)); skip.setVisibility(View.GONE); l.addView(next = button(m, "Next episode", true, () -> m.tv.tell("next", "")), wide(14)); next.setVisibility(View.GONE); l.addView(line = column(m)); l.addView(ears = button(m, "", false, m::listen), wide(14)); l.addView(button(m, "Continue on this phone", false, m.browser::here), wide(8)); l.addView(button(m, "Stop on the TV", false, () -> { m.quietEars(); m.tv.tell("stop", ""); m.sheet.close(); }), wide(8)); line(); sync(); m.sheet.open(null);
  }
  private void line() { line.removeAllViews(); if (m.browser.queue().length() == 0) return; line.addView(text(m, "Up next", 14, true, 0xFFC9D0DB), wide(18)); m.browser.lineup(line, this::line); }
  private View skip(String n, int flip, String by) { ImageView i = icon(m, R.drawable.i_replay, n, WHITE, 58, () -> m.tv.tell("by", by)); i.setScaleX(flip); return i; }
  void sync() {
    JSONObject o = m.tv.now; if (!o.optBoolean("on") || name == null) return; long n = o.optLong("len"); String t = o.optString("title"), e = o.optString("error"), s = o.optString("sharp"); name.setText(t.isEmpty() ? "Video on the TV" : t); info.setText(!e.isEmpty() ? e : (o.optBoolean("loading") ? "Loading on " : o.optBoolean("playing") ? "Playing on " : "Paused on ") + m.tv.name + (s.isEmpty() ? "" : "  ·  " + s)); info.setTextColor(e.isEmpty() ? GREY : WARM);
    if (!seek.held()) { seek.set(n > 0 ? m.tv.at() / (float) n : 0); at.setText(Main.clock(m.tv.at())); } seek.on = n > 0; len.setText(n > 0 ? Main.clock(n) : o.optBoolean("live") ? "Live" : ""); play.setImageResource(o.optBoolean("playing") ? R.drawable.i_pause : R.drawable.i_play); float x = m.loud(); if (!volume.held()) { volume.set(x); loud.setText(m.loudText(x)); } quiet.setImageResource(x <= 0 ? R.drawable.i_mute : R.drawable.i_louder);
    String sk = o.optString("skip"); skip.setVisibility(sk.isEmpty() ? View.GONE : View.VISIBLE); if (!sk.isEmpty()) skip.setText(sk);
    next.setVisibility(o.optBoolean("next") ? View.VISIBLE : View.GONE); boolean lined = m.browser.queue().length() > 0; next.setText(o.optBoolean("asking") ? lined ? "Getting the next one" : "Getting the next episode" : lined ? "Play the next one" : "Next episode"); next.setAlpha(o.optBoolean("asking") ? .6f : 1);
    String h = m.hearing(); ears.setText(h.isEmpty() ? "Listen on this phone" : h + "  ·  Tap to stop"); ears.setTextColor(h.isEmpty() ? WHITE : DARK); ears.setBackground(tap(h.isEmpty() ? SOFT : WARM, 16)); JSONArray a = o.optJSONArray("menu"); String k = String.valueOf(a); if (k.equals(was)) return; was = k; menus.removeAllViews(); Map<String, List<Integer>> g = new LinkedHashMap<>(); for (int i = 0; a != null && i < a.length(); i++) { String y = a.optJSONObject(i).optString("g"); if (!g.containsKey(y)) g.put(y, new ArrayList<>()); g.get(y).add(i); }
    LinearLayout r = null; List<Integer> late = null; int i = 0; for (Map.Entry<String, List<Integer>> z : g.entrySet()) { if (z.getValue().size() < 2) continue; if (z.getKey().equals("Subtitle timing")) { late = z.getValue(); continue; } if (i % 2 == 0) { r = row(m); menus.addView(r, wide(i == 0 ? 0 : 8)); } r.addView(menu(z.getKey(), z.getValue(), a), share(i % 2 == 0 ? 0 : 8)); i++; } if (i % 2 == 1) r.addView(new View(m), gap(8)); if (late != null && late.size() == 3) menus.addView(timing(late, a), wide(8));
  }
  /** Subtitles that come too early or too late are moved with two buttons. */
  private View timing(List<Integer> l, JSONArray a) {
    String now = a.optJSONObject(l.get(2)).optString("n"); boolean moved = now.contains(","); LinearLayout c = row(m), w = column(m); c.setPadding(dp(14), dp(8), dp(8), dp(8)); c.setBackground(tap(SOFT, 14)); w.addView(text(m, "Subtitle timing", 11.5f, false, GREY)); w.addView(one(text(m, moved ? now.substring(0, now.indexOf(',')) : "As they are", 14.5f, true, WHITE)), wide(2)); if (moved) press(w, () -> m.tv.tell("pick", String.valueOf(l.get(2)))); c.addView(w, share(0));
    for (int i = 0; i < 2; i++) { int k = l.get(i); TextView b = chip(m, a.optJSONObject(k).optString("n"), false, () -> m.tv.tell("pick", String.valueOf(k))); b.setBackground(tap(0x22FFFFFF, 13)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2); q.leftMargin = dp(6); c.addView(b, q); } return c;
  }
  /** One small menu: its name, what is chosen, and the rest when it's tapped. */
  private View menu(String n, List<Integer> l, JSONArray a) {
    String on = ""; for (int i : l) if (a.optJSONObject(i).optBoolean("on")) on = a.optJSONObject(i).optString("n"); LinearLayout c = row(m); c.setPadding(dp(14), dp(9), dp(8), dp(9)); c.setBackground(tap(SOFT, 14)); LinearLayout w = column(m); w.addView(text(m, n, 11.5f, false, GREY)); w.addView(one(text(m, on.isEmpty() ? "Off" : on, 14.5f, true, WHITE)), wide(2)); c.addView(w, share(0)); ImageView d = icon(m, R.drawable.i_down, "", 0xFFB9C0CC, 24, null); c.addView(d, box(24, 24));
    press(c, () -> { PopupMenu p = new PopupMenu(m, c, Gravity.END); for (int i : l) p.getMenu().add(1, i, i, a.optJSONObject(i).optString("n")).setCheckable(true).setChecked(a.optJSONObject(i).optBoolean("on")); p.getMenu().setGroupCheckable(1, true, true); if (n.equals("Subtitles")) p.getMenu().add(2, 9999, 9999, "Add a file from this phone"); p.setOnMenuItemClickListener(x -> { if (x.getItemId() == 9999) m.words(); else m.tv.tell("pick", String.valueOf(x.getItemId())); return true; }); p.show(); }); return c;
  }
}
