package com.dogonloop.playerone;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;
import java.io.OutputStream;
/** A row with one large card on the TV's own home screen, for as long as that one is in use: the way back here. New apps are otherwise hidden behind its Apps button. */
final class Door {
  static void show(Context x, boolean on) {
    if (Build.VERSION.SDK_INT < 26) return; Context c = x.getApplicationContext(); new Thread(() -> { SharedPreferences p = c.getSharedPreferences("p1", 0); ContentResolver r = c.getContentResolver(); long id = p.getLong("door", 0); try {
      if (id > 0) { r.delete(TvContract.buildChannelUri(id), null, null); p.edit().remove("door").apply(); } if (!on) return;
      String go = new Intent(c, HomeActivity.class).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).toUri(Intent.URI_INTENT_SCHEME), res = "android.resource://" + c.getPackageName() + "/drawable/";
      ContentValues v = new ContentValues(); v.put(TvContract.Channels.COLUMN_TYPE, TvContract.Channels.TYPE_PREVIEW); v.put(TvContract.Channels.COLUMN_DISPLAY_NAME, "Dog on Loop TV"); v.put(TvContract.Channels.COLUMN_APP_LINK_INTENT_URI, go); v.put(TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID, "door"); Uri u = r.insert(TvContract.Channels.CONTENT_URI, v); if (u == null) return; id = ContentUris.parseId(u); p.edit().putLong("door", id).commit();
      Bitmap b = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888); Drawable d = c.getPackageManager().getApplicationIcon(c.getPackageName()); d.setBounds(0, 0, 160, 160); d.draw(new Canvas(b)); try (OutputStream o = r.openOutputStream(TvContract.buildChannelLogoUri(id))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
      ContentValues q = new ContentValues(); q.put(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID, id); q.put(TvContract.PreviewPrograms.COLUMN_TYPE, TvContract.PreviewPrograms.TYPE_CLIP); q.put(TvContract.PreviewPrograms.COLUMN_TITLE, "Back to Dog on Loop"); q.put(TvContract.PreviewPrograms.COLUMN_SHORT_DESCRIPTION, "Everything is as you left it"); q.put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI, res + "banner"); q.put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, TvContract.PreviewPrograms.ASPECT_RATIO_16_9); q.put(TvContract.PreviewPrograms.COLUMN_INTENT_URI, go); q.put(TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID, "door"); r.insert(TvContract.PreviewPrograms.CONTENT_URI, q); TvContract.requestChannelBrowsable(c, id);
    } catch (Exception e) { android.util.Log.i("Door", "not on this TV: " + e); } }, "Door").start();
  }
}
