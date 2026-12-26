package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
/** A message from the phone: one small line at the top right for a few seconds. During a video it waits, and only the number is said afterwards. */
final class Note {
  private static int missed; private static String who = "";
  static String show(Context c, String app, String from, String text) {
    Hub h = Hub.get(c); if (!h.awake()) return "ok"; h.ui.post(() -> {
      String front = HomeActivity.showing ? null : Hub.front; Ui u = HomeActivity.ui(); boolean film = Cinema.showing() || Mirror.showing() || front != null && MusicListener.film(front) != null || HomeActivity.showing && u != null && (u.gallery.open || u.focus.open || u.opening != null); if (film) { missed++; who = from.isEmpty() ? app : from; return; } line(c, app, from, text);
    }); return "ok";
  }
  /** Back on the home screen after a video. */
  static String missed() { if (missed == 0) return null; String s = missed == 1 ? "A message from " + who : missed + " messages while you watched"; missed = 0; return s; }
  @SuppressWarnings("deprecation") private static void line(Context c, String app, String from, String text) {
    float d = c.getResources().getDisplayMetrics().density; LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding((int) (14 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d)); GradientDrawable g = new GradientDrawable(); g.setColor(0xF20B0D12); g.setCornerRadius(17 * d); l.setBackground(g); View dot = new View(c); GradientDrawable o = new GradientDrawable(); o.setShape(GradientDrawable.OVAL); o.setColor(Ui.live | 0xFF000000); dot.setBackground(o); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams((int) (7 * d), (int) (7 * d)); p.rightMargin = (int) (9 * d); l.addView(dot, p);
    TextView t = new TextView(c); t.setTypeface(Type.medium); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 13.5f * d); t.setTextColor(-1); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setMaxWidth((int) (268 * d)); android.text.SpannableString s = new android.text.SpannableString((from.isEmpty() ? app : from) + (text.isEmpty() ? from.isEmpty() ? "" : "  \u00B7  " + app : "   " + text)); int cut = (from.isEmpty() ? app : from).length(); s.setSpan(new android.text.style.ForegroundColorSpan(0xFFC9D0DB), cut, s.length(), 0); t.setText(s); l.addView(t); Toast x = new Toast(c); x.setView(l); x.setGravity(Gravity.TOP | Gravity.RIGHT, (int) (40 * d), (int) (22 * d)); x.setDuration(Toast.LENGTH_LONG); x.show();
  }
}
