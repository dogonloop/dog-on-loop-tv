package com.dogonloop.playerone;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.*;
import android.view.TextureView;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.mediacodec.*;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import java.util.*;
/** Small pictures of other moments in the film, for skipping. A second, silent player looks at them in the lowest quality and stops when nobody skips any more. */
final class Peek implements Player.Listener {
  static final long GRID = 10_000; private static final int W = 256, H = 144;
  private final Context c; private final MediaSource.Factory web; private final MediaItem item; private final TextureView view; private final Runnable news; private final Handler h = new Handler(Looper.getMainLooper()); private boolean broken; private int bad;
  private final LinkedHashMap<Long, Bitmap> got = new LinkedHashMap<Long, Bitmap>(16, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, Bitmap> e) { return size() > 90; } }; private final Set<Long> gaps = new HashSet<>();
  private ExoPlayer p; private long busy = -1; private List<Long> want = new ArrayList<>();
  Peek(Context c, MediaSource.Factory web, MediaItem item, TextureView view, Runnable news) { this.c = c; this.web = web; this.item = item; this.view = view; this.news = news; }
  static long key(long ms) { return Math.round(ms / (double) GRID); }
  Bitmap at(long ms) { return got.get(key(ms)); } boolean any() { return !got.isEmpty(); }
  /** The moments somebody looks at now, the most important first. */
  void want(List<Long> moments) { if (broken) return; want = new ArrayList<>(); for (long m : moments) if (!want.contains(key(m))) want.add(key(m)); h.removeCallbacks(rest); h.postDelayed(rest, 20_000); if (p == null) open(); if (busy < 0) next(); }
  private void open() {
    DefaultTrackSelector s = new DefaultTrackSelector(c); s.setParameters(s.buildUponParameters().setForceLowestBitrate(true).setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).setExceedRendererCapabilitiesIfNecessary(true));
    // the TV's own video chip belongs to the film, so these small pictures are decoded by the processor
    MediaCodecSelector soft = (mime, safe, tunnel) -> { List<MediaCodecInfo> l = new ArrayList<>(MediaCodecUtil.getDecoderInfos(mime, safe, tunnel)); if (mime.startsWith("video/")) Collections.sort(l, (a, b) -> Boolean.compare(b.softwareOnly, a.softwareOnly)); return l; };
    p = new ExoPlayer.Builder(c, new DefaultRenderersFactory(c).setMediaCodecSelector(soft).setEnableDecoderFallback(true)).setMediaSourceFactory(web).setTrackSelector(s).setSeekParameters(SeekParameters.CLOSEST_SYNC).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(700, 1500, 50, 50).setTargetBufferBytes(4 << 20).setPrioritizeTimeOverSizeThresholds(false).build()).build();
    p.addListener(this); p.setVideoTextureView(view); p.setPlayWhenReady(false);
  }
  private void next() {
    if (p == null) return; for (long k : want) if (!got.containsKey(k) && !gaps.contains(k) && k >= 0) { busy = k; if (p.getPlaybackState() == Player.STATE_IDLE) { p.setMediaItem(item, k * GRID); p.prepare(); } else p.seekTo(k * GRID); h.removeCallbacks(slow); h.postDelayed(slow, 7000); return; }
  }
  private final Runnable slow = () -> { if (busy >= 0) { gaps.add(busy); busy = -1; if (++bad > 3) { broken = true; close(); } else next(); } };
  private final Runnable take = this::take; private void take() { if (busy < 0 || p == null || !view.isAvailable()) return; Bitmap b = view.getBitmap(Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565)); long k = busy; busy = -1; bad = 0; h.removeCallbacks(slow); if (b != null) got.put(k, b); news.run(); next(); }
  @Override public void onRenderedFirstFrame() { h.removeCallbacks(take); h.postDelayed(take, 45); } // the picture reaches the view with the next screen refresh
  @Override public void onPlayerError(PlaybackException e) { android.util.Log.i("Peek", "no preview: " + e.getMessage()); if (busy >= 0) gaps.add(busy); busy = -1; h.removeCallbacks(slow); if (++bad > 2) { broken = true; close(); } else next(); }
  private final Runnable rest = this::close;
  void close() { h.removeCallbacksAndMessages(null); busy = -1; if (p != null) { p.release(); p = null; } }
}
