package com.dogonloop.phone;
import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
/** The pieces every screen of the app is made of. */
final class Look {
  static final int BACK = 0xFF0B0D12, CARD = 0xFF171B24, SOFT = 0xFF232936, DARK = 0xFF1A1205, WHITE = 0xFFFFFFFF, GREY = 0xFF9AA3B2, GOOD = 0xFF6FDC9A; /** The colour of the moment. It follows the TV. */ static int WARM = 0xFFF2B45A; private static Typeface mid, thin; private static float d = 3;
  static void start(Activity a) { d = a.getResources().getDisplayMetrics().density; scaled = a.getResources().getDisplayMetrics().scaledDensity; mid = Typeface.createFromAsset(a.getAssets(), "fonts/outfit500.ttf"); thin = Typeface.createFromAsset(a.getAssets(), "fonts/outfit400.ttf"); }
  static int dp(float x) { return Math.round(x * d); } static float sp(float x) { return x * scaled; } private static float scaled = 3; static Typeface strong() { return mid; } static Typeface plain() { return thin; }
  static int mix(int a, int b, float k) { return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k)); }
  static GradientDrawable round(int col, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(col); g.setCornerRadius(dp(r)); return g; }
  static Drawable tap(int col, float r) { return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), round(col, r), round(WHITE, r)); }
  static TextView text(Context c, String s, float size, boolean strong, int col) { TextView t = new TextView(c); t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size); t.setTypeface(strong ? mid : thin); t.setTextColor(col); t.setIncludeFontPadding(false); t.setLineSpacing(dp(3), 1); return t; }
  static TextView one(TextView t) { t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); return t; }
  static TextView button(Context c, String s, boolean main, Runnable r) { TextView t = text(c, s, 16, true, main ? DARK : WHITE); t.setGravity(Gravity.CENTER); t.setPadding(dp(20), dp(15), dp(20), dp(15)); t.setBackground(tap(main ? WARM : SOFT, 16)); press(t, r); return t; }
  static TextView chip(Context c, String s, boolean on, Runnable r) { TextView t = text(c, s, 14, true, on ? DARK : WHITE); t.setGravity(Gravity.CENTER); t.setPadding(dp(15), dp(10), dp(15), dp(10)); t.setMinHeight(dp(40)); t.setBackground(tap(on ? WARM : SOFT, 13)); press(t, r); return t; }
  static ImageView icon(Context c, int id, String name, int col, int size, Runnable r) { ImageView i = new ImageView(c); i.setImageResource(id); i.setColorFilter(col); int p = dp((size - 24) / 2f); i.setPadding(p, p, p, p); i.setContentDescription(name); i.setMinimumWidth(dp(size)); i.setMinimumHeight(dp(size)); if (r != null) { i.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, round(WHITE, size / 2f))); press(i, r); } return i; }
  static void press(View v, Runnable r) { v.setClickable(true); v.setFocusable(true); v.setOnClickListener(x -> { x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); r.run(); }); }
  static EditText field(Context c, String hint) { EditText e = new EditText(c); e.setBackground(null); e.setPadding(dp(4), 0, 0, 0); e.setHint(hint); e.setHintTextColor(0xFF9AA3B2); e.setTextColor(WHITE); e.setTextSize(16); e.setTypeface(thin); e.setSingleLine(); return e; }
  static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
  static LinearLayout column(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
  static LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); return l; }
  static LinearLayout.LayoutParams share(int left) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1); l.leftMargin = dp(left); return l; }
  /** Empty space that takes what is left of a row. */ static LinearLayout.LayoutParams gap(int left) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, 1, 1); l.leftMargin = dp(left); return l; }
  static LinearLayout.LayoutParams box(int w, int h) { return new LinearLayout.LayoutParams(dp(w), dp(h)); }

  /** Chips that move on to the next line when a line is full. */
  static final class Flow extends ViewGroup {
    Flow(Context c) { super(c); }
    @Override protected void onMeasure(int w, int h) { int W = MeasureSpec.getSize(w); setMeasuredDimension(W, place(W, false)); }
    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { place(r - l, true); }
    private int place(int W, boolean set) { int x = 0, y = 0, tall = 0, g = dp(8); for (int i = 0; i < getChildCount(); i++) { View v = getChildAt(i); if (!set) v.measure(MeasureSpec.makeMeasureSpec(W, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED); int w = v.getMeasuredWidth(), h = v.getMeasuredHeight(); if (x > 0 && x + w > W) { x = 0; y += tall + g; tall = 0; } if (set) v.layout(x, y, x + w, y + h); x += w + g; tall = Math.max(tall, h); } return y + tall; }
  }

  /** A panel that slides up from the bottom. Drag it down, tap beside it or go back to close it. */
  static final class Sheet extends FrameLayout {
    final LinearLayout body; private final LinearLayout card; private final ScrollView scroll; private boolean open; private Runnable gone; private float from, start; private boolean drag;
    Sheet(Context c) {
      super(c); setVisibility(GONE); setBackgroundColor(0x00000000); setOnClickListener(v -> close()); card = column(c); GradientDrawable g = new GradientDrawable(); g.setColor(CARD); float r = dp(26); g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0}); card.setBackground(g); card.setClickable(true);
      View bar = new View(c); bar.setBackground(round(0x40FFFFFF, 2)); LinearLayout.LayoutParams l = box(38, 4); l.gravity = Gravity.CENTER_HORIZONTAL; l.topMargin = dp(10); l.bottomMargin = dp(6); card.addView(bar, l); body = column(c); body.setPadding(dp(20), dp(8), dp(20), dp(24)); scroll = new ScrollView(c) { @Override protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec((int) (Sheet.this.getHeight() * .8f) > 0 ? (int) (Sheet.this.getHeight() * .8f) : MeasureSpec.getSize(h), MeasureSpec.AT_MOST)); } }; scroll.setVerticalScrollBarEnabled(false); scroll.addView(body); card.addView(scroll, new LinearLayout.LayoutParams(-1, -2)); LayoutParams p = new LayoutParams(-1, -2, Gravity.BOTTOM); addView(card, p);
    }
    boolean isOpen() { return open; } /** Room for the phone's own bar or the keyboard. */ void foot(int px) { body.setPadding(dp(20), dp(8), dp(20), dp(24) + px); }
    void open(Runnable whenGone) { gone = whenGone; if (open) return; open = true; setVisibility(VISIBLE); setAlpha(1); card.setTranslationY(getRootView().getHeight() * .5f); card.setAlpha(0); setBackgroundColor(0xA6000000); card.animate().translationY(0).alpha(1).setDuration(300).setInterpolator(new DecelerateInterpolator(2.4f)).start(); scroll.scrollTo(0, 0); }
    void close() { if (!open) return; open = false; card.animate().translationY(card.getHeight()).setDuration(200).setInterpolator(new AccelerateInterpolator(1.4f)).withEndAction(() -> { if (!open) { setVisibility(GONE); body.removeAllViews(); } }).start(); setBackgroundColor(0); if (gone != null) gone.run(); }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { if (e.getAction() == MotionEvent.ACTION_DOWN) { from = e.getRawY(); start = e.getRawX(); drag = false; } else if (e.getAction() == MotionEvent.ACTION_MOVE && open && scroll.getScrollY() == 0 && e.getRawY() - from > dp(14) && e.getRawY() - from > Math.abs(e.getRawX() - start) * 1.6f) { drag = true; return true; } return false; }
    @Override public boolean onTouchEvent(MotionEvent e) { if (!drag) return super.onTouchEvent(e); float y = Math.max(0, e.getRawY() - from); if (e.getAction() == MotionEvent.ACTION_MOVE) card.setTranslationY(y); else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) { drag = false; if (y > dp(90)) close(); else card.animate().translationY(0).setDuration(180).start(); } return true; }
  }
}
