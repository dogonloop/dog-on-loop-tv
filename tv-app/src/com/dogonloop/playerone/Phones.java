package com.dogonloop.playerone;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.nsd.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.security.SecureRandom;
import java.util.*;
import org.json.*;
/** Phones with the Dog on Loop app: the TV shows itself on the home Wi-Fi, and asks once before a phone may use it. */
final class Phones {
  static final String KIND = "_dogonloop._tcp."; private static NsdManager.RegistrationListener told;
  static String name() { String m = Build.MODEL == null ? "TV" : Build.MODEL, b = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER; return m.toLowerCase(Locale.ROOT).startsWith(b.toLowerCase(Locale.ROOT)) ? m : b.toUpperCase(Locale.ROOT).equals("SONY") ? "Sony TV" : b + " TV"; }
  static void show(Context c) { if (told != null) return; try { NsdServiceInfo i = new NsdServiceInfo(); i.setServiceName("Dog on Loop " + name()); i.setServiceType(KIND); i.setPort(PhoneService.PORT); told = new NsdManager.RegistrationListener() { public void onServiceRegistered(NsdServiceInfo x) { } public void onRegistrationFailed(NsdServiceInfo x, int e) { told = null; } public void onServiceUnregistered(NsdServiceInfo x) { } public void onUnregistrationFailed(NsdServiceInfo x, int e) { } }; ((NsdManager) c.getSystemService(Context.NSD_SERVICE)).registerService(i, NsdManager.PROTOCOL_DNS_SD, told); } catch (Exception e) { told = null; } }
  static void hide(Context c) { if (told != null) try { ((NsdManager) c.getSystemService(Context.NSD_SERVICE)).unregisterService(told); } catch (Exception e) { /* it was gone already */ } told = null; }

  private static SharedPreferences book(Context c) { return c.getSharedPreferences("phones", 0); }
  static boolean knows(Context c, String k) { return k != null && k.length() == 24 && book(c).contains(k); }
  /** Key and name of every phone that may use this TV. */
  static List<String[]> all(Context c) { List<String[]> l = new ArrayList<>(); for (Map.Entry<String, ?> e : book(c).getAll().entrySet()) if (e.getKey().length() == 24) l.add(new String[]{e.getKey(), String.valueOf(e.getValue())}); Collections.sort(l, (a, b) -> a[1].compareToIgnoreCase(b[1])); return l; }
  static void add(Context c, String k, String n) { n = n == null ? "" : n.replaceAll("[^\\p{L}\\p{N} .'()-]", "").trim(); book(c).edit().putString(k, n.isEmpty() ? "A phone" : n.length() > 28 ? n.substring(0, 28).trim() : n).apply(); Live.poke(); }
  static void forget(Context c, String k) { book(c).edit().remove(k).apply(); Live.poke(); }
  private static final Map<String, Long> seen = new HashMap<>();
  /** Greets a phone that comes back after a while. */
  static void hi(Context c, String k) { String n = k == null ? null : book(c).getString(k, null); if (n == null) return; long t = SystemClock.elapsedRealtime(); Long was; synchronized (seen) { was = seen.put(k, t); } if (was == null || t - was > 1_200_000) HomeActivity.note(n + " is connected"); }
  private static final Object door = new Object(); private static String waiting; private static Boolean answer; private static long quiet;
  /** Asks on the TV and waits for the answer. Returns a key of its own for this phone, or nothing. */
  static String join(Context c, String phone) throws InterruptedException {
    String n = phone.replaceAll("[^\\p{L}\\p{N} .'()-]", "").trim(); if (n.length() > 28) n = n.substring(0, 28).trim(); if (n.isEmpty()) n = "A phone";
    synchronized (door) {
      if (waiting != null || SystemClock.elapsedRealtime() < quiet) return ""; waiting = n; answer = null;
      try { c.startActivity(new Intent(c, Ask.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)); long end = SystemClock.elapsedRealtime() + 45_000; while (answer == null && SystemClock.elapsedRealtime() < end) door.wait(1000); } catch (RuntimeException e) { return ""; }
      finally { waiting = null; if (answer == null || !answer) quiet = SystemClock.elapsedRealtime() + 8_000; }
      if (answer == null || !answer) return "";
    }
    byte[] r = new byte[12]; new SecureRandom().nextBytes(r); StringBuilder b = new StringBuilder(); for (byte x : r) b.append(String.format("%02x", x)); book(c).edit().putString(b.toString(), n).apply(); return b.toString();
  }
  private static void say(boolean yes) { synchronized (door) { if (answer == null) answer = yes; door.notifyAll(); } }

  /** The question, on top of whatever is on the screen. */
  public static class Ask extends Activity {
    private boolean said; private long since; private final Handler h = new Handler(Looper.getMainLooper());
    @Override protected void onCreate(Bundle s) {
      super.onCreate(s); String n = waiting; if (n == null) { finish(); return; } since = SystemClock.uptimeMillis(); float d = getResources().getDisplayMetrics().widthPixels / 960f; Typeface m = Typeface.createFromAsset(getAssets(), "fonts/outfit500.ttf"), r = Typeface.createFromAsset(getAssets(), "fonts/outfit400.ttf");
      LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding((int) (36 * d), (int) (30 * d), (int) (36 * d), (int) (28 * d)); GradientDrawable g = new GradientDrawable(); g.setColor(0xF5161A22); g.setCornerRadius(26 * d); g.setStroke((int) d, 0x33FFFFFF); box.setBackground(g);
      box.addView(line(n + " wants to use this TV", 25, m, -1, d)); TextView t = line("It can then play videos here and work as a remote.\nOnly allow it if this is your phone.", 16, r, 0xB3FFFFFF, d); t.setPadding(0, (int) (8 * d), 0, (int) (24 * d)); box.addView(t); LinearLayout row = new LinearLayout(this); row.addView(button("Allow", true, m, d)); row.addView(button("Not now", false, m, d)); box.addView(row);
      FrameLayout f = new FrameLayout(this); f.setBackgroundColor(0x99000000); f.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); setContentView(f); box.setAlpha(0); box.setTranslationY(24 * d); box.animate().alpha(1).translationY(0).setDuration(260).start(); row.getChildAt(0).requestFocus(); h.postDelayed(this::finish, 44_000);
    }
    private TextView line(String s, float size, Typeface f, int col, float d) { TextView t = new TextView(this); t.setText(s); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * d); t.setTypeface(f); t.setTextColor(col); t.setLineSpacing(3 * d, 1); return t; }
    private TextView button(String s, boolean yes, Typeface f, float d) { TextView t = line(s, 18, f, -1, d); t.setPadding((int) (28 * d), (int) (12 * d), (int) (28 * d), (int) (13 * d)); t.setFocusable(true); t.setFocusableInTouchMode(true); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2); l.rightMargin = (int) (12 * d); t.setLayoutParams(l); GradientDrawable on = new GradientDrawable(), off = new GradientDrawable(); on.setColor(0xFFF2B45A); off.setColor(0x24FFFFFF); on.setCornerRadius(18 * d); off.setCornerRadius(18 * d); StateListDrawable b = new StateListDrawable(); b.addState(new int[]{android.R.attr.state_focused}, on); b.addState(new int[0], off); t.setBackground(b); t.setOnFocusChangeListener((v, x) -> t.setTextColor(x ? 0xFF1A1205 : -1)); t.setOnClickListener(v -> { if (SystemClock.uptimeMillis() - since < 700) return; /* a button that was already being pressed */ said = true; say(yes); finish(); }); return t; }
    @Override public void onDestroy() { h.removeCallbacksAndMessages(null); if (!said) say(false); super.onDestroy(); }
  }
}
