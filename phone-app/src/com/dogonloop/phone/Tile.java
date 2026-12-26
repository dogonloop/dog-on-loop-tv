package com.dogonloop.phone;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.*;
/** The remote as a button in the phone's quick settings, one swipe away from anywhere. */
public class Tile extends TileService {
  @Override public void onStartListening() { android.service.quicksettings.Tile t = getQsTile(); if (t != null) { t.setState(android.service.quicksettings.Tile.STATE_ACTIVE); t.updateTile(); } }
  @Override public void onClick() { Intent i = new Intent(this, Main.class).putExtra("tab", 0).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 3, i, android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT)); else startActivityAndCollapse(i); }
}
