package com.dogonloop.playerone;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import java.util.*;
/** Small button sounds, and the calm sounds of focus mode. */
final class Sounds {
  static final String[][] CALM = {{"", "Silence"}, {"rain", "Rain"}, {"thunder", "Thunderstorm"}, {"waves", "Ocean"}, {"fire", "Fireplace"}, {"night", "Night forest"}, {"cafe", "Café"}, {"brown", "Brown noise"}, {"drift", "Drift"}, {"lofi", "Lo-fi"}};
  private final Context c; private final Hub hub; private final SoundPool pool; private final Map<String, Integer> ids = new HashMap<>(); private long lastTick;
  Sounds(Context c, Hub h) { this.c = c; hub = h; pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build(); for (String s : new String[]{"tick", "drop", "win", "open"}) { int r = c.getResources().getIdentifier(s, "raw", c.getPackageName()); if (r != 0) ids.put(s, pool.load(c, r, 1)); } }
  private void play(String s, float v) { Integer i = ids.get(s); if (i != null) pool.play(i, v, v, 1, 0, 1); }
  /** Never over music or a film, and never faster than the ear can follow. */
  void tick() { long t = android.os.SystemClock.uptimeMillis(); if (!hub.on(Hub.TICKS) || hub.playing() || t - lastTick < 45) return; lastTick = t; play("tick", hub.on(Hub.NIGHT) ? .10f : .30f); }
  void drop() { if (hub.on(Hub.TICKS) && !hub.playing()) play("drop", hub.on(Hub.NIGHT) ? .12f : .35f); } void win() { if (!hub.playing()) play("win", .4f); } /** A timer has to be heard over everything. */ void ring() { for (int i = 0; i < 4; i++) hub.ui.postDelayed(() -> play("win", .9f), i * 1100L); }
  private MediaPlayer intro; /** Loads the sound of the opening, so it starts exactly with the picture. */ void openingSoon() { openingOver(); if (!hub.on(Hub.INTRO)) return; try { MediaPlayer m = new MediaPlayer(); m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()); try (AssetFileDescriptor f = c.getResources().openRawResourceFd(c.getResources().getIdentifier("intro", "raw", c.getPackageName()))) { m.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); } m.prepare(); m.setOnCompletionListener(x -> openingOver()); intro = m; } catch (Exception e) { intro = null; } }
  void openingOver() { MediaPlayer m = intro; intro = null; if (m != null) m.release(); }
  void opening() { if (!hub.on(Hub.INTRO)) return; int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); if (intro != null) { float v = hub.on(Hub.NIGHT) || h >= 23 || h < 7 ? .22f : .75f; intro.setVolume(v, v); intro.start(); return; } play("open", hub.on(Hub.NIGHT) || h >= 23 || h < 7 ? .25f : .8f); }

  // ---- calm sounds: one file after another without a gap
  private MediaPlayer a, b; private String on = ""; private float level, want; private final Runnable fade = new Runnable() { @Override public void run() { level += Math.signum(want - level) * Math.min(.03f, Math.abs(want - level)); loud(); if (level != want) hub.ui.postDelayed(this, 40); else if (want == 0) free(); } };
  static List<String[]> calm(Context c) { List<String[]> l = new ArrayList<>(); List<String> have; try { have = Arrays.asList(c.getAssets().list("sounds")); } catch (Exception e) { have = new ArrayList<>(); } for (String[] s : CALM) if (s[0].isEmpty() || have.contains(s[0] + ".ogg")) l.add(s); return l; }
  void calm(String name) {
    if (name.equals(on)) return; free(); on = name; if (name.isEmpty()) return; try { a = ready(name); a.start(); level = 0; want = .85f; hub.ui.post(fade); chain(name); } catch (Exception e) { free(); }
  }
  void hush() { want = 0; hub.ui.removeCallbacks(fade); hub.ui.post(fade); on = ""; }
  void calmPause(boolean stop) { try { if (a != null) { if (stop) a.pause(); else a.start(); } } catch (Exception e) { /* it was just changing over */ } }
  private MediaPlayer ready(String n) throws Exception { MediaPlayer m = new MediaPlayer(); m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()); try (AssetFileDescriptor f = c.getAssets().openFd("sounds/" + n + ".ogg")) { m.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); } m.setVolume(level, level); m.prepare(); return m; }
  private void chain(String n) { try { b = ready(n); a.setNextMediaPlayer(b); a.setOnCompletionListener(x -> { x.release(); if (!n.equals(on) || b == null) return; a = b; chain(n); }); } catch (Exception e) { b = null; if (a != null) a.setLooping(true); } }
  private void loud() { try { if (a != null) a.setVolume(level, level); if (b != null) b.setVolume(level, level); } catch (Exception e) { /* released a moment ago */ } }
  private void free() { hub.ui.removeCallbacks(fade); for (MediaPlayer m : new MediaPlayer[]{a, b}) if (m != null) { m.setOnCompletionListener(null); m.release(); } a = b = null; on = ""; level = want = 0; }
  void end() { free(); pool.release(); }
}
