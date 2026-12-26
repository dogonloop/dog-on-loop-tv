package com.dogonloop.playerone;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.os.SystemClock;
import android.provider.Settings;
/** Is this TV online, and how good is its Wi-Fi? Android's own page changes the network; since Android 10 no app may do that itself. */
final class Link {
  static final int NONE = 0, LOCAL = 1, ON = 2; static int state = ON, bars = 3; static boolean cable; private static long at, since; private static boolean told, was = true;
  /** Once a second. Answers with a sentence when the owner should know something. */
  static String second(Context c, Runnable back) {
    long t = SystemClock.elapsedRealtime(); if (at != 0 && t - at < 2500) return null; at = t; int now = look(c); if (now != state || since == 0) { state = now; since = t; Live.poke(); }
    if (now == ON) { boolean again = !was; was = true; if (!again) return null; back.run(); boolean s = told; told = false; return s ? "Back online" : null; }
    if (t - since < 8000) return null; was = false; if (told) return null; told = true; return now == NONE ? "No Wi-Fi. The button is at the top right" : "The Wi-Fi works, but not the internet";
  }
  static int look(Context c) {
    try {
      ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); Network n = m.getActiveNetwork(); NetworkCapabilities k = n == null ? null : m.getNetworkCapabilities(n); if (k == null) { cable = false; return NONE; }
      cable = k.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET); if (!cable) bars = Math.max(0, Math.min(3, WifiManager.calculateSignalLevel(((WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE)).getConnectionInfo().getRssi(), 4)));
      return k.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) || SystemClock.elapsedRealtime() - Net.worked < 90_000 && Net.worked > 0 ? ON : LOCAL;
    } catch (RuntimeException e) { return ON; }
  }
  static String words() { return state == NONE ? "Not connected" : state == LOCAL ? "No internet" : cable ? "Cable" : bars > 2 ? "Strong" : bars == 2 ? "Good" : "Weak"; }
  static int icon() { return state == NONE ? Icons.NOWIFI : cable ? Icons.CABLE : bars > 2 ? Icons.WIFI : bars == 2 ? Icons.WIFI2 : Icons.WIFI1; }
  /** Android's own page for it. Some TVs only have it inside their settings, and some answer with an empty stand-in. */
  static boolean open(Context c) {
    for (String a : new String[]{Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS}) { Intent i = new Intent(a); ComponentName n = i.resolveActivity(c.getPackageManager()); if (n == null || n.getPackageName().contains("stub") || n.getClassName().contains("Stub")) continue; if (Apps.start(c, i)) return true; } return false;
  }
}
