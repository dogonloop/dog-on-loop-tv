package com.dogonloop.playerone;
import android.content.*;
/** Orders from the installer. The phone that installed this home screen may use it without another question: its owner has just said yes to the TV. Only the TV's debugging service may send this, no app can. */
public class Known extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) { if (i.hasExtra("leave")) { Stay.off(c); setResultCode(1); /* the TV gets its own screen saver back before this app is removed */ return; } String hand = i.getStringExtra("hand"); if (hand != null) { Hand.given(c.getApplicationContext(), hand); setResultCode(1); return; } String k = i.getStringExtra("key"), n = i.getStringExtra("name"); if (k == null || !k.matches("[0-9a-f]{24}")) return; Phones.add(c, k, n); setResultCode(1); }
}
