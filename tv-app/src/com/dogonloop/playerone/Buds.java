package com.dogonloop.playerone;
import android.content.*;
import android.media.*;
import android.os.Build;
import android.provider.Settings;
import java.util.*;
/** Bluetooth headphones on the TV itself. Many TVs use Bluetooth only for their remote and can't send sound with it; the maker has switched that part off. This finds out which kind it is, without needing a permission. */
final class Buds {
  private static Boolean can;
  static boolean can(Context c) {
    if (can != null) return can; boolean yes = false; if (c.getPackageManager().hasSystemFeature("android.hardware.bluetooth")) { String p = prop("bluetooth.profile.a2dp.source.enabled"); yes = p.equals("true") || p.isEmpty() && !c.getPackageManager().queryIntentServices(new Intent("android.bluetooth.IBluetoothA2dp"), 0).isEmpty(); } return can = yes;
  }
  private static String prop(String n) { if (Build.VERSION.SDK_INT < 33) return ""; try { Process p = new ProcessBuilder("getprop", n).start(); try (java.io.InputStream i = p.getInputStream()) { return new String(Net.all(i), "UTF-8").trim(); } } catch (java.io.IOException e) { return ""; } }
  /** What is connected right now, or an empty text. */
  static String name(Context c) { if (!can(c)) return ""; for (AudioDeviceInfo d : ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || d.getType() == 26 || d.getType() == 27) { String s = String.valueOf(d.getProductName()); return s.isEmpty() ? "Connected" : s; } return ""; }
  static String words(Context c) { String s = name(c); return !can(c) ? "Not on this TV" : s.isEmpty() ? "Connect" : s; }
  static void open(Ui u) {
    if (!can(u.act)) { u.menu.show("No Bluetooth sound here", Arrays.asList("Use my phone instead", "OK"), Arrays.asList(u.phone::open, () -> { })); u.say("This TV can't send its sound to Bluetooth"); return; }
    for (Intent i : new Intent[]{new Intent("com.google.android.intent.action.CONNECT_INPUT"), new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), new Intent(Settings.ACTION_SETTINGS)}) { ComponentName n = i.resolveActivity(u.act.getPackageManager()); if (n == null || (n.getPackageName() + n.getClassName()).toLowerCase(Locale.ROOT).contains("stub")) continue; if (Apps.start(u.act, i)) { android.widget.Toast.makeText(u.act, "Hold the button on your headphones until they blink, then choose them here", android.widget.Toast.LENGTH_LONG).show(); return; } } u.say("You find Bluetooth in your TV's settings");
  }
}
