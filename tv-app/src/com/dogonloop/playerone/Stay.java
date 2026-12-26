package com.dogonloop.playerone;
import android.content.*;
import android.provider.Settings;
/** This home screen stays on the TV: Android's own screen saver is off while it is installed. What was set before is remembered and put back when it leaves. */
final class Stay {
  private static final int NEVER = Integer.MAX_VALUE;
  /** Both need a permission that only the installer can give. Without it the screen saver still never comes while this app is in front. */
  static void on(Context c) {
    ContentResolver r = c.getContentResolver(); SharedPreferences p = c.getSharedPreferences("p1", 0); int saver = Settings.Secure.getInt(r, "screensaver_enabled", 1), wait = Settings.System.getInt(r, "screen_off_timeout", 1_800_000); if (!p.contains("saverWas")) p.edit().putInt("saverWas", wait == NEVER ? 1 : saver).putInt("waitWas", wait == NEVER ? 1_800_000 : wait).apply(); put(c, 0, NEVER, saver, wait);
  }
  static void off(Context c) { SharedPreferences p = c.getSharedPreferences("p1", 0); put(c, p.getInt("saverWas", 1), p.getInt("waitWas", 1_800_000), -1, -1); }
  private static void put(Context c, int saver, int wait, int nowSaver, int nowWait) {
    try { if (saver != nowSaver) Settings.Secure.putInt(c.getContentResolver(), "screensaver_enabled", saver); } catch (SecurityException e) { /* installed without the installer */ } try { if (wait != nowWait && Settings.System.canWrite(c)) Settings.System.putInt(c.getContentResolver(), "screen_off_timeout", wait); } catch (RuntimeException e) { /* this TV keeps its own time */ }
  }
}
