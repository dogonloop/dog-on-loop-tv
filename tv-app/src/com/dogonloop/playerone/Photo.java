package com.dogonloop.playerone;
import android.graphics.*;
/** Turns a photo from the phone into a full screen picture, the right way up. */
final class Photo {
  static Bitmap load(String path) {
    BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(path, o); o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth / 1920, o.outHeight / 1080)))); o.inJustDecodeBounds = false; Bitmap b; try { b = BitmapFactory.decodeFile(path, o); } catch (OutOfMemoryError e) { return null; } if (b == null) return null;
    int turn = 0; try { int e = new android.media.ExifInterface(path).getAttributeInt("Orientation", 1); turn = e == 6 ? 90 : e == 3 ? 180 : e == 8 ? 270 : 0; } catch (Exception e) { /* upright then */ }
    Bitmap out = Bitmap.createBitmap(1920, 1080, Bitmap.Config.RGB_565); Canvas c = new Canvas(out); boolean side = turn % 180 != 0; float w = side ? b.getHeight() : b.getWidth(), h = side ? b.getWidth() : b.getHeight(), k = Math.min(1920 / w, 1080 / h) * .92f; Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); Matrix m = new Matrix();
    Bitmap tiny = Bitmap.createScaledBitmap(b, 24, 14, true); p.setAlpha(110); c.drawBitmap(tiny, null, new Rect(0, 0, 1920, 1080), p); p.setAlpha(255); m.postTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f); m.postRotate(turn); m.postScale(k, k); m.postTranslate(960, 540); c.drawBitmap(b, m, p); return out;
  }
}
