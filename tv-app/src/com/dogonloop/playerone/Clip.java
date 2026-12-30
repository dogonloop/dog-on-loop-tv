package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.SurfaceTexture;
import android.net.Uri;
import android.os.*;
import android.view.Surface;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import java.io.File;
/**
 * A wallpaper that moves: a short film without sound that runs in a circle, over the still picture of the same name. The TV has only one or two decoders for films,
 * so this one is given back the moment another app comes to the front.
 */
final class Clip implements Player.Listener {
  private final Context c; private final Scene scene; private ExoPlayer p; private Surface to; private SurfaceTexture from; private Walls.Item now; private long at; private int wrong, slow; private long wait; private boolean on;
  Clip(Context c, Scene s) { this.c = c; scene = s; }
  /** Main thread, once a second and when something changes: is this the right film? Null for none. */
  void want(Walls.Item i, File f) {
    on = true; if (p != null && (slow = scene.pace > 36 ? slow + 1 : 0) > 8) { android.util.Log.i("Clip", "too much for this TV"); slow = 0; stop(); wait = SystemClock.elapsedRealtime() + 3_600_000; }
    if (i == now && (i == null || p != null) || scene.busy() || i != null && SystemClock.elapsedRealtime() < wait) return; if (i != now) { stop(); at = 0; wrong = 0; now = i; scene.film(null); if (i == null) return; }
    scene.film(t -> new Handler(Looper.getMainLooper()).post(() -> { if (!on || now != i || p != null) { t.release(); return; } start(t, f); }));
  }
  private void start(SurfaceTexture t, File f) {
    from = t; to = new Surface(t); p = new ExoPlayer.Builder(c).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(2000, 6000, 200, 400).build()).build(); p.addListener(this); p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()); p.setVolume(0); p.setRepeatMode(Player.REPEAT_MODE_ONE); p.setVideoSurface(to); p.setMediaItem(MediaItem.fromUri(Uri.fromFile(f)), at); p.setPlayWhenReady(true); p.prepare();
  }
  /** Gives the decoder back. The last picture stays on the screen, and it goes on from there. */
  void stop() { on = false; if (p == null) return; at = p.getCurrentPosition(); p.removeListener(this); p.release(); p = null; to.release(); to = null; scene.free(from); from = null; }
  /** This TV can't play it, or something else needs the decoder: the still picture is there anyway. */
  @Override public void onPlayerError(PlaybackException e) { android.util.Log.i("Clip", "stays still: " + e); stop(); scene.film(null); wait = SystemClock.elapsedRealtime() + (wrong++ < 3 ? 4000 : 600_000); }
}
