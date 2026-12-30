package com.dogonloop.playerone;
import android.content.*;
import android.media.audiofx.*;
import android.os.*;
import android.util.Log;
import java.util.*;
/**
 * The equalizer: ready-made sounds, and five bands to set by hand. It works on everything the TV plays.
 * If a TV doesn't allow that, players that say which sound is theirs (Spotify, YouTube Music and others) are changed one by one.
 */
final class Tune {
  /** The bands that can be set, in hertz. */ private static final double[] HZ = {60, 230, 910, 3600, 14000};
  /** Decibels per band, in the order of the names in Hub.EQ. The last one is the owner's own. */
  private static final int[][] SETS = {{0, 0, 0, 0, 0}, {8, 6, 0, 0, 2}, {12, 8, -2, -2, 0}, {-4, 0, 4, 6, 2}, {6, 2, -2, 4, 4}, {4, 2, 0, 2, 4}, {6, 4, -2, 4, 6}, {-2, 2, 4, 2, -2}, {0, 0, 2, 6, 8}, {-10, -6, 2, 2, -2}};
  static final int OWN = SETS.length; private static Equalizer all; private static final Map<Integer, Equalizer> each = new HashMap<>(); private static boolean refused, ears; private static final Handler h = new Handler(Looper.getMainLooper());

  static int[] now(Hub b) { int k = b.val(Hub.EQ); if (k < OWN) return SETS[Math.max(0, k)]; int[] v = new int[5]; for (int i = 0; i < 5; i++) v[i] = b.val(Hub.BANDS[i]); return v; }
  /** Somebody moves one band: it starts from the sound that was on. */
  static void own(Hub b, Hub.Opt band, int by) { int[] v = now(b).clone(); for (int i = 0; i < 5; i++) if (Hub.BANDS[i] == band) v[i] = Math.max(-12, Math.min(12, v[i] / 2 * 2 + by * 2)); for (int i = 0; i < 5; i++) b.quiet(Hub.BANDS[i], v[i] / 2 * 2); b.set(Hub.EQ, OWN); }
  /** Main thread or not. Called when a setting changes, when the TV wakes up and when an app opens. */
  static void apply(Context c) { h.post(() -> { try { set(c.getApplicationContext()); } catch (RuntimeException e) { Log.w("Tune", "" + e); } }); }

  private static void set(Context c) {
    Hub b = Hub.get(c); int[] v = now(b); boolean on = false; for (int x : v) on |= x != 0; if (!on) { drop(); return; } listen(c);
    if (!refused) try { if (all != null && !all.hasControl()) { all.release(); all = null; } if (all == null) all = new Equalizer(1000, 0); bend(all, v); if (all.setEnabled(true) == AudioEffect.SUCCESS && all.getEnabled()) return; throw new IllegalStateException("stays off"); } catch (RuntimeException e) { Log.i("Tune", "not for the whole TV: " + e); if (all != null) all.release(); all = null; refused = true; }
    for (Integer s : new ArrayList<>(each.keySet())) one(s, v);
  }
  private static void one(int session, int[] v) { Equalizer q = each.get(session); try { if (q == null) each.put(session, q = new Equalizer(1000, session)); bend(q, v); q.setEnabled(true); } catch (RuntimeException e) { each.remove(session); if (q != null) q.release(); } }
  private static void drop() { if (all != null) { try { all.setEnabled(false); } catch (RuntimeException e) { /* it is gone */ } all.release(); all = null; } for (Equalizer q : each.values()) if (q != null) q.release(); for (Integer s : each.keySet()) each.put(s, null); }
  /** Every TV has bands of its own; ours are spread over them. Loud ones pull the rest down a little, so nothing crackles. */
  private static void bend(Equalizer q, int[] v) {
    int top = 0; for (int x : v) top = Math.max(top, x); short[] r = q.getBandLevelRange(); for (short i = 0; i < q.getNumberOfBands(); i++) { double f = Math.max(20, q.getCenterFreq(i) / 1000.0), db; if (f <= HZ[0]) db = v[0]; else if (f >= HZ[4]) db = v[4]; else { int k = 0; while (f > HZ[k + 1]) k++; double t = Math.log(f / HZ[k]) / Math.log(HZ[k + 1] / HZ[k]); db = v[k] * (1 - t) + v[k + 1] * t; } q.setBandLevel(i, (short) Math.max(r[0], Math.min(r[1], Math.round((db - top * .2) * 100)))); }
  }
  /** Players tell which sound is theirs when they start. */
  private static void listen(Context c) {
    if (ears) return; ears = true; IntentFilter f = new IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION); f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION); BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { int s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0); if (s <= 0) return; if (AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction())) { Equalizer q = each.remove(s); if (q != null) q.release(); } else { if (!each.containsKey(s)) each.put(s, null); if (refused) one(s, now(Hub.get(c))); } } }; if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(r, f);
  }
  /** For the settings: what the TV made of it. */ static String state(Hub b) { return b.val(Hub.EQ) == 0 ? "" : refused ? "Works in music apps on this TV" : "For every app, except with Dolby sound"; }
}
