package com.dogonloop.phone;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.TelephonyManager;
/** The TV pauses while this phone rings. Off until somebody turns it on, and only then Android is asked for the permission. It only learns that there is a call, never from whom. */
public class Ring extends BroadcastReceiver {
  static boolean may(Context c) { return c.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED; }
  static boolean on(Context c) { return c.getSharedPreferences("app", 0).getBoolean("ring", false) && may(c); }
  /** While it's off, Android doesn't even wake this app for a call. */
  static void set(Context c, boolean on) { c.getSharedPreferences("app", 0).edit().putBoolean("ring", on).apply(); c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, Ring.class), on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP); }
  @Override public void onReceive(Context c, Intent i) {
    if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(i.getAction()) || !TelephonyManager.EXTRA_STATE_RINGING.equals(i.getStringExtra(TelephonyManager.EXTRA_STATE)) || !on(c)) return;
    PendingResult r = goAsync(); String name = android.provider.Settings.Global.getString(c.getContentResolver(), "device_name"); String who = name == null || name.trim().isEmpty() ? Build.MODEL : name.trim(); new Thread(() -> { try { Tv.quick(c, "/do", ("ring " + who.replace('\n', ' ')).getBytes("UTF-8")); } catch (Exception e) { /* not at home, or the TV is off */ } finally { r.finish(); } }).start();
  }
}
