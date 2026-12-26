package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.Typeface;
/** The Outfit typeface in four weights. */
final class Type {
  static Typeface light, regular, medium, bold;
  static void load(Context c) {
    if (light != null) return;
    light = get(c, 300); regular = get(c, 400); medium = get(c, 500); bold = get(c, 700);
  }
  private static Typeface get(Context c, int w) { return Typeface.createFromAsset(c.getAssets(), "fonts/outfit" + w + ".ttf"); }
}
