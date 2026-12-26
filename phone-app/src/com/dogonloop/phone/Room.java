package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import org.json.*;
/** The fourth tab: what is on the TV. Send things to it, open and close apps, and switch between its sockets. */
final class Room extends ScrollView {
  private final Main m; private final LinearLayout l; private LinearLayout running, sockets; private JSONArray apps = new JSONArray(); private String openWas = "", built = ""; private ProgressBar bar;
  Room(Main x) { super(x); m = x; setVerticalScrollBarEnabled(false); l = column(m); l.setPadding(0, dp(16), 0, dp(28)); addView(l); try { apps = new JSONArray(m.p.getString("apps", "[]")); } catch (JSONException e) { /* the TV sends them */ } }
  void open() { if (built.isEmpty()) build(); if (m.tv.state != Tv.READY) return; m.tv.get("/apps", s -> got("apps", s)); m.tv.get("/inputs", this::sockets); fresh(); }
  private void got(String k, String s) { if (s == null || s.length() < 5 || s.equals(m.p.getString(k, ""))) return; try { JSONArray a = new JSONArray(s); apps = a; m.p.edit().putString(k, s).apply(); build(); } catch (JSONException e) { /* keep what is there */ } }
  void build() {
    built = "yes"; int y = getScrollY(); l.removeAllViews(); openWas = ""; TextView t = text(m, m.tv.name.equals("TV") ? "Your TV" : m.tv.name, 26, true, WHITE); LinearLayout top = row(m); top.setPadding(dp(20), 0, dp(20), 0); top.addView(one(t), share(0)); top.addView(chip(m, "Change TV", false, m::tvs)); l.addView(top);
    LinearLayout r = row(m); r.setPadding(dp(20), dp(16), dp(20), 0); tile(r, R.drawable.i_link, "Paste a link", this::paste, 0); tile(r, R.drawable.i_photo, "Photos", m.album::open, 10); tile(r, R.drawable.i_words, "Write on TV", this::words, 10); l.addView(r); bar = new ProgressBar(m, null, android.R.attr.progressBarStyleHorizontal); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(WARM)); bar.setVisibility(GONE); LinearLayout.LayoutParams q = wide(10); q.leftMargin = q.rightMargin = dp(20); l.addView(bar, q);
    l.addView(running = column(m)); Map<String, List<Strip.Item>> g = new LinkedHashMap<>(); for (int i = 0; i < apps.length(); i++) { JSONObject a = apps.optJSONObject(i); List<Strip.Item> x = g.get(a.optString("group")); if (x == null) g.put(a.optString("group"), x = new ArrayList<>()); x.add(new Strip.Item(a.optString("pkg"), "/icon?p=" + a.optString("pkg"), a.optString("label"), null, a)); }
    for (Map.Entry<String, List<Strip.Item>> e : g.entrySet()) { head(e.getKey()); l.addView(new Strip(m, m.pics, 152, 86, false, i -> { m.toast("Opening " + i.name, null, null); m.tv.post("/open?p=" + i.key, s -> { if (!s.startsWith("Opening")) m.toast(s, null, null); }); }).fill(e.getValue())); }
    l.addView(sockets = column(m)); if (m.tv.state == Tv.READY) m.tv.get("/inputs", this::sockets); fresh(); post(() -> scrollTo(0, y));
  }
  private void sockets(String s) { if (s == null || sockets == null) return; try { JSONArray a = new JSONArray(s); sockets.removeAllViews(); TextView t = text(m, "Switch to", 17, true, WHITE); t.setPadding(dp(20), dp(28), dp(20), dp(11)); sockets.addView(t); Flow f = new Flow(m); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (o.optBoolean("ready")) f.addView(chip(m, o.optString("title"), false, () -> m.tv.post("/input?id=" + android.net.Uri.encode(o.optString("id")), x -> m.toast(x, null, null)))); } LinearLayout.LayoutParams z = wide(0); z.leftMargin = z.rightMargin = dp(20); sockets.addView(f, z); } catch (JSONException e) { /* no list then */ } }
  private void tile(LinearLayout r, int id, String s, Runnable go, int left) { LinearLayout c = column(m); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setPadding(dp(6), dp(14), dp(6), dp(13)); c.setBackground(tap(0x8C1B212C, 18)); c.addView(icon(m, id, s, WARM, 34, null), box(34, 34)); TextView t = text(m, s, 13, true, WHITE); t.setGravity(Gravity.CENTER); c.addView(t, wide(6)); press(c, go); r.addView(c, share(left)); }
  private void head(String s) { TextView t = text(m, s, 16, true, WHITE); t.setPadding(dp(20), dp(28), dp(20), dp(11)); l.addView(t); }
  void fresh() {
    if (built.isEmpty()) return; JSONObject h = m.tv.hub;
    JSONArray o = h.optJSONArray("open"); String k = String.valueOf(o); if (!k.equals(openWas)) { openWas = k; running.removeAllViews(); if (o != null && o.length() > 0) { TextView t = text(m, "Open now", 16, true, WHITE); t.setPadding(dp(20), dp(24), dp(20), dp(4)); running.addView(t); for (int i = 0; i < o.length(); i++) { JSONObject a = o.optJSONObject(i); LinearLayout r = row(m); r.setPadding(dp(20), dp(6), dp(20), dp(6)); r.addView(m.image("/icon?p=" + a.optString("pkg"), 71, 40, 9), box(71, 40)); r.addView(one(text(m, a.optString("label"), 16, true, WHITE)), share(14)); r.addView(chip(m, "Close", false, () -> m.tv.post("/close?p=" + a.optString("pkg"), s -> { }))); running.addView(r); } } }
  }
  /** Any link: a video, a page with a video, or YouTube and the like in their own app. */
  void paste() {
    LinearLayout b = m.panel("link", "Play a link on the TV", "YouTube, Netflix, a page with a video, or the video itself"); EditText e = field(m, "Paste or type a link"); e.setBackground(round(SOFT, 16)); e.setPadding(dp(16), dp(14), dp(16), dp(14)); e.setImeOptions(EditorInfo.IME_ACTION_GO); b.addView(e, wide(16)); Runnable go = () -> { String s = e.getText().toString().trim(); if (s.isEmpty()) return; m.sheet.close(); m.keys(null); m.toast("Looking for the video", null, null); m.tv.open(s, a -> m.toast(a, null, null)); }; e.setOnEditorActionListener((v, i, k) -> { go.run(); return true; });
    ClipboardManager c = (ClipboardManager) m.getSystemService(Context.CLIPBOARD_SERVICE); if (c.hasPrimaryClip() && c.getPrimaryClipDescription() != null && c.getPrimaryClipDescription().hasMimeType("text/*")) b.addView(button(m, "Paste what you copied", false, () -> { ClipData d = c.getPrimaryClip(); if (d != null && d.getItemCount() > 0) { e.setText(String.valueOf(d.getItemAt(0).coerceToText(m)).trim()); e.setSelection(e.length()); } }), wide(10)); b.addView(button(m, "Play on the TV", true, go), wide(10)); m.sheet.open(null);
  }
  void words() { LinearLayout b = m.panel("words", "Write on the TV", "Your words fill the whole screen"); EditText e = field(m, "Hello from the sofa"); e.setBackground(round(SOFT, 16)); e.setPadding(dp(16), dp(14), dp(16), dp(14)); b.addView(e, wide(16)); b.addView(button(m, "Show it", true, () -> { String s = e.getText().toString().trim(); if (s.isEmpty()) return; m.keys(null); m.sheet.close(); m.tv.command("say " + s, a -> m.toast(a, null, null)); }), wide(10)); m.sheet.open(null); m.keys(e); }
  void sending(int percent) { if (bar == null) return; bar.setVisibility(percent >= 0 && percent < 100 ? VISIBLE : GONE); bar.setProgress(Math.max(0, percent)); }
}
