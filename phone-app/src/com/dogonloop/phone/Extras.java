package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.*;
import android.graphics.*;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
/** The panels behind the buttons on the Tools page. */
final class Extras {
  private final Main m; Extras(Main x) { m = x; }
  private boolean there() { if (m.tv.state == Tv.READY) return true; m.toast("The TV isn't there right now", "Look again", m.tv::look); return false; } private void later(Runnable r) { new Thread(r, "Extras").start(); }

  // ---- this phone's screen
  void screen() { if (Screen.on) { Screen.stop(m); m.fresh(); return; } if (!there()) return; if (Build.VERSION.SDK_INT >= 29 && m.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED && !m.p.getBoolean("askedSound", false)) { m.p.edit().putBoolean("askedSound", true).apply(); m.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 10); return; } screenNow(); }
  void screenNow() { try { MediaProjectionManager g = (MediaProjectionManager) m.getSystemService(Context.MEDIA_PROJECTION_SERVICE); m.startActivityForResult(Build.VERSION.SDK_INT >= 34 ? g.createScreenCaptureIntent(MediaProjectionConfig()) : g.createScreenCaptureIntent(), 11); } catch (RuntimeException e) { m.toast("This phone can't show its screen", null, null); } }
  /** The whole screen, not one app: then switching apps just works. */ private static android.media.projection.MediaProjectionConfig MediaProjectionConfig() { return android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay(); }
  void screenYes(int ok, Intent d) { Screen.changed = m::fresh; Screen.start(m, m.tv, ok, d); m.toast("Your screen is on the TV", null, null); m.fresh(); }

  // ---- a picture of the TV
  void shot() { if (!there()) return; m.toast("Taking a picture of the TV", null, null); later(() -> { String e = null; Uri u = null; try { byte[] b = m.tv.shot(); u = save(b); } catch (Tv.Said x) { e = x.getMessage(); } catch (Exception x) { e = "That didn't work. Try again"; } String f = e; Uri g = u; m.runOnUiThread(() -> { if (f != null) m.toast(f, null, null); else m.toast("Saved in your photos", "Share", () -> m.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, g).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))); }); }); }
  private Uri save(byte[] b) throws IOException { ContentValues v = new ContentValues(); v.put(MediaStore.MediaColumns.DISPLAY_NAME, "TV " + new java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(new Date()) + ".jpg"); v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg"); if (Build.VERSION.SDK_INT >= 29) v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/TV"); Uri u = m.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v); if (u == null) throw new IOException("no place"); try (OutputStream o = m.getContentResolver().openOutputStream(u)) { o.write(b); } return u; }

  // ---- timer
  void timer() {
    if (!there()) return; LinearLayout l = m.panel("timer", "Timer", "Large on the Focus screen, small on the home screen"); JSONObject t = m.tv.hub.optJSONObject("timer"); boolean on = t != null && t.optLong("all") > 0; if (on) { TextView c = text(m, "", 44, true, WHITE); c.setGravity(Gravity.CENTER); l.addView(c, wide(14)); LinearLayout r = row(m); r.addView(button(m, t.optLong("end") > 0 ? "Pause" : "Continue", true, () -> { say("pause timer"); soon(); }), share(0)); r.addView(button(m, "Stop", false, () -> { say("stop timer"); m.sheet.close(); }), share(10)); l.addView(r, wide(16)); new Runnable() { @Override public void run() { if (!m.sheet.isOpen() || !m.sheetKind.equals("timer")) return; JSONObject z = m.tv.hub.optJSONObject("timer"); long left = z == null ? 0 : z.optLong("end") > 0 ? z.optLong("end") - System.currentTimeMillis() : z.optLong("left"); c.setText(Main.clock(Math.max(0, left + 999))); c.postDelayed(this, 250); } }.run(); }
    Flow f = new Flow(m); for (int i : new int[]{1, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120}) f.addView(chip(m, i < 60 ? i + " min" : i == 60 ? "1 hour" : i == 90 ? "1\u00BD hours" : "2 hours", false, () -> { say("timer " + i + " minutes"); m.toast("Timer for " + (i < 60 ? i + " minutes" : i == 60 ? "1 hour" : i + " minutes"), null, null); m.sheet.close(); })); l.addView(f, wide(18)); m.sheet.open(null);
  }
  private void soon() { m.root.postDelayed(() -> { if (m.sheet.isOpen() && m.sheetKind.equals("timer")) timer(); }, 350); } private void say(String s) { m.tv.command(s, a -> { if (a != null && a.startsWith("The TV didn't")) m.toast(a, null, null); }); }

  // ---- good night
  void night() {
    if (!there()) return; if (!m.tv.hub.has("night")) { m.toast("The TV needs the newest version for this", null, null); return; } String now = m.tv.hub.optString("night"); LinearLayout l = m.panel("night", "Good night", "Sound and picture fade slowly, then the TV switches off. Tomorrow both are back to normal."); if (!now.isEmpty()) { TextView c = text(m, now, 30, true, WHITE); c.setGravity(Gravity.CENTER); l.addView(c, wide(14)); l.addView(button(m, "Stay awake", true, () -> { m.tv.night("off"); m.sheet.close(); }), wide(14)); }
    Flow f = new Flow(m); for (int i : new int[]{15, 30, 45, 60, 90}) f.addView(chip(m, i < 60 ? i + " min" : i == 60 ? "1 hour" : "1\u00BD hours", false, () -> { m.tv.night("" + i); m.toast("Good night. The TV switches off in " + (i < 60 ? i + " minutes" : i == 60 ? "an hour" : "an hour and a half"), null, null); m.sheet.close(); })); if (m.tv.playing()) f.addView(chip(m, "After this video", true, () -> { m.tv.night("film"); m.toast("Good night. The TV switches off after this video", null, null); m.sheet.close(); })); l.addView(f, wide(18)); m.sheet.open(null);
  }

  // ---- a call pauses the TV
  void ring() { if (!Ring.may(m)) { LinearLayout l = m.panel("ring", "Pause the TV when this phone rings?", "Android asks for a permission. Dog on Loop only learns that there is a call, never from whom."); l.addView(button(m, "Turn it on", true, () -> { m.sheet.close(); m.requestPermissions(new String[]{android.Manifest.permission.READ_PHONE_STATE}, 14); }), wide(16)); m.sheet.open(null); return; } ring(!Ring.on(m)); }
  void ring(boolean on) { Ring.set(m, on); m.toast(on ? "The TV pauses when this phone rings" : "Calls don't pause the TV any more", null, null); m.toolsAgain(); }

  // ---- YouTube on the TV
  void tube() {
    if (!there()) return; if (!m.tv.hub.has("tube")) { m.toast("The TV needs the newest version for this", null, null); return; } boolean on = m.tv.hub.optBoolean("tube"); LinearLayout l = m.panel("tube", on ? "YouTube is connected" : "YouTube without the interruptions", on ? "Sponsor parts are skipped. Ads are skipped as soon as YouTube allows it, and are silent until then." : "Skips sponsor parts, skips ads as soon as YouTube allows it, and mutes the rest. YouTube opens on the TV for a moment.");
    if (on) l.addView(button(m, "Disconnect", false, () -> { m.sheet.close(); m.tv.post("/tube?off=1", s -> m.toast("YouTube is on its own again", null, null)); }), wide(16)); else l.addView(button(m, "Connect", true, () -> { m.sheet.close(); m.toast("Connecting. This takes a few seconds", null, null); m.tv.slow("/tube", s -> { if (s.equals("ok")) m.toast("YouTube is connected", null, null); else if (s.equals("code")) code(); else m.toast(s, null, null); }); }), wide(16)); if (!on) l.addView(button(m, "I have a TV code", false, this::code), wide(8)); m.sheet.open(null);
  }
  private void code() { LinearLayout l = m.panel("tubecode", "YouTube's TV code", "On the TV, open YouTube, then Settings, then Link with TV code"); EditText e = field(m, "12 digits"); e.setInputType(android.text.InputType.TYPE_CLASS_PHONE); e.setBackground(round(SOFT, 16)); e.setPadding(dp(16), dp(14), dp(16), dp(14)); l.addView(e, wide(16)); l.addView(button(m, "Connect", true, () -> { String c = e.getText().toString().replaceAll("\\D", ""); if (c.length() != 12) { m.toast("The code has 12 digits", null, null); return; } m.tv.slow("/tube?code=" + c, s -> { if (s.equals("ok")) m.sheet.close(); m.toast(s.equals("ok") ? "YouTube is connected" : s, null, null); }); }), wide(12)); m.sheet.open(null); }

  // ---- guest Wi-Fi
  void wifi() {
    if (!there()) return; String had = m.tv.hub.optString("guest"); LinearLayout l = m.panel("wifi", "Guest Wi-Fi", "Friends scan a code on the TV and are connected"); EditText n = field(m, "Name of your Wi-Fi"), p = field(m, had.isEmpty() ? "Password" : "Password, only to change it"); n.setText(had); p.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); p.setTypeface(plain()); for (EditText e : new EditText[]{n, p}) { e.setBackground(round(SOFT, 16)); e.setPadding(dp(16), dp(14), dp(16), dp(14)); l.addView(e, wide(e == n ? 16 : 10)); } l.addView(text(m, "It's stored only on your TV. Anyone who can see the TV can scan the code while it's shown.", 13.5f, false, GREY), wide(12));
    l.addView(button(m, "Show the code on the TV", true, () -> { String a = n.getText().toString().trim(), b = p.getText().toString(); try { JSONObject o = new JSONObject().put("show", true); if (!a.equals(had) || !b.isEmpty()) o.put("name", a).put("pass", b); byte[] x = o.toString().getBytes("UTF-8"); m.keys(null); m.tv.send("/wifi", x, s -> { if (s.equals("ok")) m.sheet.close(); else m.toast(s, null, null); }); } catch (JSONException | UnsupportedEncodingException e) { /* cannot happen */ } }), wide(16)); if (!had.isEmpty()) l.addView(button(m, "Forget it on the TV", false, () -> { try { m.tv.send("/wifi", new JSONObject().put("name", "").put("pass", "").toString().getBytes("UTF-8"), s -> m.sheet.close()); } catch (JSONException | UnsupportedEncodingException e) { /* cannot happen */ } }), wide(8)); m.sheet.open(null);
  }

  // ---- calendar
  void calendar() { if (!Daily.may(m)) { m.requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 13); return; } boolean on = !m.p.getBoolean("calendar", false); calendar(on); }
  void calendar(boolean on) { m.p.edit().putBoolean("calendar", on).putString("calendarWas", "sent").apply(); Daily.plan(m); later(() -> { try { Daily.calendar(m, !on); m.runOnUiThread(() -> m.toast(on ? "Your calendar is on the home screen" : "The calendar is off the TV", null, null)); } catch (Exception e) { m.runOnUiThread(() -> m.toast("The TV didn't answer", null, null)); } }); m.toolsAgain(); }

  // ---- the owner's picture, and wallpapers from photos
  void face() { if (!m.tv.hub.optBoolean("me")) { choose(); return; } LinearLayout l = m.panel("me", "My picture", "On the TV's home screen and on your page"); l.addView(button(m, "Choose another one", true, () -> { m.sheet.close(); choose(); }), wide(16)); l.addView(button(m, "Remove it", false, () -> { m.sheet.close(); m.tv.send("/me", new byte[0], s -> m.toast("Your picture is off the TV", null, null)); }), wide(8)); m.sheet.open(null); }
  private void choose() { Intent i = Build.VERSION.SDK_INT >= 33 ? new Intent("android.provider.action.PICK_IMAGES").setType("image/*") : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE); try { m.startActivityForResult(i, 12); } catch (ActivityNotFoundException e) { m.toast("No app here can choose a photo", null, null); } }
  void face(Uri u) { if (!there()) return; later(() -> { String r; try { Bitmap b = Convert.view(m, u, false, 1400, 1400); int s = Math.min(b.getWidth(), b.getHeight()); Bitmap q = Bitmap.createScaledBitmap(Bitmap.createBitmap(b, (b.getWidth() - s) / 2, Math.max(0, (int) ((b.getHeight() - s) * .32f)), s, s), 512, 512, true); ByteArrayOutputStream o = new ByteArrayOutputStream(); q.compress(Bitmap.CompressFormat.JPEG, 92, o); r = m.tv.photo("/me", o.toByteArray()); } catch (Exception | OutOfMemoryError e) { r = "This phone can't read that photo"; } String f = r; m.runOnUiThread(() -> m.toast(f.equals("ok") ? "That's you on the TV now" : f, null, null)); }); }
  void walls(List<Album.Shot> l) {
    if (!there() || l.isEmpty()) return; if (l.size() > 60) { m.toast("Choose up to 60 photos at once", null, null); return; } m.toast(l.size() == 1 ? "Making it your wallpaper" : "Adding " + l.size() + " wallpapers", null, null); later(() -> { int n = 0; String e = null; for (Album.Shot s : l) { if (s.film) continue; try { String r = m.tv.photo("/mywall?now=" + (n == 0 ? 1 : 0), Convert.wall(m, s.uri)); if (r.equals("ok")) n++; else { e = r; break; } } catch (Exception | OutOfMemoryError x) { e = "Some photos couldn't be read"; } } int k = n; String f = e; m.runOnUiThread(() -> { m.toast(f != null ? f : k == 1 ? "It's your wallpaper now" : k + " wallpapers added", k > 1 ? "Only use these" : null, k > 1 ? () -> m.tv.post("/set?o=set&v=6", s -> { }) : null); m.toolsLoad(); }); });
  }
}
