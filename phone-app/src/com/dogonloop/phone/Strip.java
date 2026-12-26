package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.OverScroller;
import java.util.*;
/** A row of pictures to swipe through: posters, apps, wallpapers. One view draws the whole row, fetches only the pictures in sight, and asks for more when the end comes near. */
final class Strip extends View {
  static final class Item { String key, pic, name, sub; Object tag; boolean on; float done = -1; Item(String k, String p, String n, String s, Object t) { key = k; pic = p; name = n; sub = s; tag = t; } }
  interface Picked { void on(Item i); } private final Pics pics; private final Picked told; private Picked held; private final int w, h, gap; private final boolean words, ranks; private List<Item> l = new ArrayList<>(); private final Map<String, Long> came = new HashMap<>();
  private final OverScroller fling; private final TextPaint a = new TextPaint(Paint.ANTI_ALIAS_FLAG), b = new TextPaint(Paint.ANTI_ALIAS_FLAG), big = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Rect seen = new Rect(); private final Matrix m = new Matrix(); private float at, x0, y0, last; private int press = -1, asked; private boolean drag, asleep; private VelocityTracker v; private Runnable more; private final Runnable again = this::invalidate;
  Strip(Context c, Pics q, int wide, int high, boolean names, Picked t) { this(c, q, wide, high, names, false, t); }
  Strip(Context c, Pics q, int wide, int high, boolean names, boolean numbers, Picked t) { super(c); pics = q; told = t; w = dp(wide); h = dp(high); words = names; ranks = numbers; gap = numbers ? dp(52) : dp(9); fling = new OverScroller(c); a.setTypeface(strong()); a.setTextSize(sp(13.5f)); a.setColor(WHITE); b.setTypeface(plain()); b.setTextSize(sp(12)); b.setColor(0xFFB9C0CC); big.setTypeface(strong()); big.setTextSize(h * .78f); big.setLetterSpacing(-.08f); }
  Strip fill(List<Item> x) { l = x; invalidate(); return this; } List<Item> items() { return l; } void add(List<Item> x) { l.addAll(x); invalidate(); }
  Strip hold(Picked t) { held = t; return this; } /** Called once each time the end comes into view. */ Strip more(Runnable go) { more = go; return this; }
  void show(int i) { if (getWidth() == 0) { post(() -> { if (getWidth() > 0) show(i); }); return; } at = Math.max(0, Math.min(end(), i * step() - (getWidth() - w) / 2f)); invalidate(); }
  /** The page was moved: fetch the pictures now if this row has come into view. */ void wake() { if (asleep && getLocalVisibleRect(seen)) invalidate(); }
  /** It notices by itself when any page around it is scrolled. */ private final ViewTreeObserver.OnScrollChangedListener moved = this::wake; @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); getViewTreeObserver().addOnScrollChangedListener(moved); } @Override protected void onDetachedFromWindow() { getViewTreeObserver().removeOnScrollChangedListener(moved); super.onDetachedFromWindow(); }
  private float step() { return w + gap; } private float lead() { return dp(20) + (ranks ? dp(38) : 0); } private float end() { return Math.max(0, l.size() * step() - gap + lead() + dp(20) - getWidth()); }
  @Override protected void onMeasure(int x, int y) { setMeasuredDimension(MeasureSpec.getSize(x), h + dp(4) + (words ? dp(42) : 0)); }
  private final Runnable longer = () -> { if (press >= 0 && press < l.size() && held != null) { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); Item i = l.get(press); press = -1; drag = true; invalidate(); held.on(i); } };
  @Override public boolean onTouchEvent(MotionEvent e) {
    if (v == null) v = VelocityTracker.obtain(); v.addMovement(e); float x = e.getX(); switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: drag = !fling.isFinished(); fling.abortAnimation(); x0 = last = x; y0 = e.getY(); int i = (int) Math.floor((x + at - lead()) / step()); press = !drag && i >= 0 && i < l.size() ? i : -1; if (press >= 0) postDelayed(longer, 480); invalidate(); return true;
      case MotionEvent.ACTION_MOVE: if (!drag && Math.abs(x - x0) > dp(8) && Math.abs(x - x0) > Math.abs(e.getY() - y0)) { drag = true; press = -1; removeCallbacks(longer); getParent().requestDisallowInterceptTouchEvent(true); } if (drag) { at = Math.max(0, Math.min(end(), at + last - x)); invalidate(); } last = x; return true;
      case MotionEvent.ACTION_UP: removeCallbacks(longer); if (!drag && press >= 0 && press < l.size()) { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); told.on(l.get(press)); } else if (drag) { v.computeCurrentVelocity(1000); fling.fling((int) at, 0, (int) -v.getXVelocity(), 0, 0, (int) end(), 0, 0); }
      case MotionEvent.ACTION_CANCEL: removeCallbacks(longer); press = -1; drag = false; v.recycle(); v = null; invalidate(); return true; default: return true;
    }
  }
  @Override public void computeScroll() { if (fling.computeScrollOffset()) { at = fling.getCurrX(); postInvalidateOnAnimation(); } }
  @Override protected void onDraw(Canvas c) {
    asleep = !getLocalVisibleRect(seen); if (asleep) return; long t = android.os.SystemClock.uptimeMillis(); boolean moving = false; float rad = dp(w > h ? 12 : 10); int from = Math.max(0, (int) ((at - lead()) / step())); for (int i = from; i < l.size(); i++) {
      float x = lead() + i * step() - at; if (x - (ranks ? dp(46) : 0) > getWidth()) break; Item q = l.get(i); c.save(); if (i == press) c.scale(.96f, .96f, x + w / 2f, h / 2f);
      if (ranks) { String n = String.valueOf(i + 1); float nx = x - (i < 9 ? dp(36) : dp(46)), ny = h * .93f; big.setStyle(Paint.Style.STROKE); big.setStrokeWidth(dp(2.6f)); big.setColor(0xFF8F98A8); c.drawText(n, nx, ny, big); big.setStyle(Paint.Style.FILL); big.setColor(0xFF10131A); c.drawText(n, nx, ny, big); }
      r.set(x, dp(2), x + w, dp(2) + h); p.setShader(null); p.setColor(0xFF232936); p.setAlpha(150); c.drawRoundRect(r, rad, rad, p); Bitmap z = pics.get(q.pic, w, again);
      if (z != null) { Long s = came.get(q.key); if (s == null) came.put(q.key, s = t); float f = Math.min(1, (t - s) / 160f); if (f < 1) moving = true; float k = Math.max(w / (float) z.getWidth(), h / (float) z.getHeight()); m.setScale(k, k); m.postTranslate(x + (w - z.getWidth() * k) / 2, dp(2) + (h - z.getHeight() * k) / 2); BitmapShader g = new BitmapShader(z, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); g.setLocalMatrix(m); p.setShader(g); p.setAlpha((int) (255 * f)); c.drawRoundRect(r, rad, rad, p); p.setShader(null); p.setAlpha(255); }
      else if (!words || q.pic == null || q.pic.isEmpty()) { a.setTextAlign(Paint.Align.CENTER); c.drawText(TextUtils.ellipsize(q.name, a, w - dp(12), TextUtils.TruncateAt.END).toString(), x + w / 2f, h / 2f + dp(6), a); a.setTextAlign(Paint.Align.LEFT); }
      if (q.done >= 0) { float y = dp(2) + h - dp(12), e = w - dp(20); p.setColor(0x80000000); r.set(x + dp(8), y - dp(3), x + w - dp(8), y + dp(7)); c.drawRoundRect(r, dp(5), dp(5), p); p.setColor(0x66FFFFFF); r.set(x + dp(10), y, x + dp(10) + e, y + dp(4)); c.drawRoundRect(r, dp(2), dp(2), p); p.setColor(WARM); r.right = x + dp(10) + Math.max(dp(4), e * q.done); c.drawRoundRect(r, dp(2), dp(2), p); }
      if (q.on) { r.set(x, dp(2), x + w, dp(2) + h); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.5f)); p.setColor(WARM); c.drawRoundRect(r, rad, rad, p); p.setStyle(Paint.Style.FILL); } if (words) { c.drawText(TextUtils.ellipsize(q.name, a, w, TextUtils.TruncateAt.END).toString(), x + dp(2), h + dp(21), a); if (q.sub != null) c.drawText(TextUtils.ellipsize(q.sub, b, w, TextUtils.TruncateAt.END).toString(), x + dp(2), h + dp(38), b); } c.restore();
    } if (moving) postInvalidateOnAnimation(); if (more != null && asked != l.size() && at + getWidth() > (l.size() - 3) * step()) { asked = l.size(); post(more); }
  }
}
