package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.Context;
import android.graphics.*;
import android.view.*;
/** A slider that grows under the finger. Used for the volume and for the place in a film. */
final class Slide extends View {
  interface Moved { void on(float v, boolean done); } private final Moved told; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private float v, shown = -1, big, x0, v0; private boolean touch, still; private long calm, before; boolean on = true;
  Slide(Context c, String name, Moved m) { super(c); told = m; setContentDescription(name); setMinimumHeight(dp(44)); }
  boolean held() { return touch || android.os.SystemClock.uptimeMillis() < calm; } float value() { return v; }
  void set(float x) { if (held() || Math.abs(x - v) < .0005f) return; v = Math.max(0, Math.min(1, x)); invalidate(); }
  @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(44)); }
  @Override public boolean onTouchEvent(MotionEvent e) {
    if (!on) return false; float w = getWidth() - dp(16); switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); touch = still = true; x0 = e.getX(); v0 = v; invalidate(); return true;
      case MotionEvent.ACTION_MOVE: if (still && Math.abs(e.getX() - x0) < dp(5)) return true; still = false; v = Math.max(0, Math.min(1, v0 + (e.getX() - x0) / w)); told.on(v, false); invalidate(); return true;
      case MotionEvent.ACTION_UP: if (still) v = Math.max(0, Math.min(1, (e.getX() - dp(8)) / w)); touch = false; calm = android.os.SystemClock.uptimeMillis() + 900; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); told.on(v, true); invalidate(); return true;
      case MotionEvent.ACTION_CANCEL: touch = false; invalidate(); return true; default: return true;
    }
  }
  @Override protected void onDraw(Canvas c) {
    long t = android.os.SystemClock.uptimeMillis(); float dt = Math.min(.05f, (t - before) / 1000f); before = t; if (shown < 0) shown = v; shown = touch ? v : shown + (v - shown) * Math.min(1, dt * 16); big += ((touch ? 1 : 0) - big) * Math.min(1, dt * 18); float a = dp(8), w = getWidth() - 2 * a, y = getHeight() / 2f, h = dp(3) + dp(2.5f) * big;
    p.setColor(0x33FFFFFF); r.set(a, y - h, a + w, y + h); c.drawRoundRect(r, h, h, p); p.setColor(on ? WARM : 0x66FFFFFF); r.set(a, y - h, a + Math.max(2 * h, w * shown), y + h); c.drawRoundRect(r, h, h, p); if (on) { p.setColor(WHITE); c.drawCircle(a + w * shown, y, dp(7) + dp(3) * big, p); } if (Math.abs(shown - v) > .0008f || big > .01f && !touch || big < .99f && touch) postInvalidateOnAnimation();
  }
}
