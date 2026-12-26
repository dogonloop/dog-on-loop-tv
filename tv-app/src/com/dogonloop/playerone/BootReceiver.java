package com.dogonloop.playerone;
import android.content.*;
/** The TV has started, or this app has been updated. While the owner is using the TV's own home screen, only the line to the phone starts, so it can bring this one back. */
public class BootReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()) || HomeActivity.showing) return;
    if (!Leave.gone(c)) { c.startActivity(new Intent(c, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
    Door.show(c, true); Intent s = new Intent(c, PhoneService.class); try { if (android.os.Build.VERSION.SDK_INT >= 26) c.startForegroundService(s); else c.startService(s); } catch (RuntimeException e) { android.util.Log.i("BootReceiver", "later: " + e); }
  }
}
