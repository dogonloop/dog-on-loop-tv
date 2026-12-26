package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
/** The round pad of the remote: four directions around a big OK. Holding a direction keeps going, holding OK shows more choices, and swiping across it works too. */
final class Pad extends View {
  interface Keys { void press(String k); } private final Keys keys; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF o = new RectF(); private final Path way = new Path(); private final Handler h = new Handler(Looper.getMainLooper()); private static final String[] N = {"Up", "Right", "Down", "Left"};
  private float x0, y0, lx, ly; private int steps; private boolean down, moved, held; private String part = "", last = ""; private long flash; private VelocityTracker v;
  Pad(Context c, Keys k) { super(c); keys = k; setContentDescription("Direction pad"); setFocusable(true); }
  private float size() { return Math.min(getWidth(), getHeight()) / 2f - dp(2); }
  private void send(String k) { keys.press(k); last = k; flash = SystemClock.uptimeMillis(); performHapticFeedback(k.equals("OK") ? HapticFeedbackConstants.VIRTUAL_KEY : HapticFeedbackConstants.CLOCK_TICK); invalidate(); }
  private void hold() { keys.press("Hold"); last = "OK"; flash = SystemClock.uptimeMillis(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate(); }
  private final Runnable again = new Runnable() { @Override public void run() { if (!down || moved) return; if (part.equals("OK")) { if (!held) { held = true; hold(); } return; } if (part.isEmpty()) return; held = true; send(part); h.postDelayed(this, 115); } };
  private String part(float x, float y) { float dx = x - getWidth() / 2f, dy = y - getHeight() / 2f, d = (float) Math.hypot(dx, dy) / size(); if (d < .44f) return "OK"; if (d > 1.12f) return ""; return Math.abs(dx) > Math.abs(dy) ? dx > 0 ? "Right" : "Left" : dy > 0 ? "Down" : "Up"; }
  @Override public boolean onTouchEvent(MotionEvent e) {
    float x = e.getX(), y = e.getY(); if (v == null) v = VelocityTracker.obtain(); v.addMovement(e); switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); down = true; moved = held = false; steps = 0; x0 = lx = x; y0 = ly = y; part = part(x, y); h.postDelayed(again, part.equals("OK") ? 520 : 360); invalidate(); return true;
      case MotionEvent.ACTION_MOVE: { if (held) return true; float dx = x - lx, dy = y - ly, need = dp(steps == 0 ? 30 : 38); if (Math.max(Math.abs(dx), Math.abs(dy)) < need) return true; moved = true; boolean side = Math.abs(dx) > Math.abs(dy); send(side ? dx > 0 ? "Right" : "Left" : dy > 0 ? "Down" : "Up"); steps++; if (side) { lx += Math.signum(dx) * need; ly = y; } else { ly += Math.signum(dy) * need; lx = x; } return true; }
      case MotionEvent.ACTION_UP: if (!moved && !held && !part.isEmpty()) send(part); else if (moved) { v.computeCurrentVelocity(1000, dp(6000)); float a = v.getXVelocity(), b = v.getYVelocity(), s = Math.max(Math.abs(a), Math.abs(b)) / dp(1); int n = s > 3400 ? 3 : s > 2300 ? 2 : s > 1500 ? 1 : 0; String k = Math.abs(a) > Math.abs(b) ? a > 0 ? "Right" : "Left" : b > 0 ? "Down" : "Up"; if (k.equals(last)) for (int i = 1; i <= n; i++) h.postDelayed(() -> { if (!down) send(k); }, i * 70); }
      case MotionEvent.ACTION_CANCEL: down = false; h.removeCallbacks(again); v.recycle(); v = null; invalidate(); return true; default: return true;
    }
  }
  @Override protected void onDraw(Canvas c) {
    float cx = getWidth() / 2f, cy = getHeight() / 2f, r = size(); float f = Math.max(0, 1 - (SystemClock.uptimeMillis() - flash) / 240f); p.setStyle(Paint.Style.FILL); p.setColor(0xB81E2430); c.drawCircle(cx, cy, r, p); String hot = down && !moved ? part : f > 0 ? last : ""; float k = down && !moved ? 1 : f;
    for (int i = 0; i < 4; i++) if (N[i].equals(hot)) { o.set(cx - r, cy - r, cx + r, cy + r); p.setColor(WARM & 0xFFFFFF | (int) (90 * k) << 24); c.drawArc(o, i * 90 - 135, 90, true, p); }
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(0x2EFFFFFF); c.drawCircle(cx, cy, r, p); p.setStrokeWidth(dp(3.2f)); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); float s = dp(9), d = r * .73f; for (int i = 0; i < 4; i++) { c.save(); c.rotate(i * 90, cx, cy); c.translate(cx, cy - d); way.rewind(); way.moveTo(-s, s * .5f); way.lineTo(0, -s * .5f); way.lineTo(s, s * .5f); p.setColor(WHITE); c.drawPath(way, p); c.restore(); }
    boolean ok = hot.equals("OK"); p.setStyle(Paint.Style.FILL); p.setColor(mix(0xFF303848, WARM, ok ? k : 0)); c.drawCircle(cx, cy, r * .42f, p); p.setColor(ok && k > .5f ? DARK : WHITE); p.setTypeface(strong()); p.setTextSize(sp(20)); p.setTextAlign(Paint.Align.CENTER); c.drawText("OK", cx, cy + sp(7), p); if (f > 0) postInvalidateOnAnimation();
  }
}
