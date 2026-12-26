package com.dogonloop.playerone;
import android.content.*;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.SystemClock;
/** What is playing right now in Spotify, YouTube Music or any other player. */
final class Music {
  MediaController player; String title, artist, album, artUri; Bitmap art; boolean playing; long pos, len;
  /** A video is about to start: pause properly now, so the music can go on afterwards. */
  static void makeRoom(Context c) { Music m = now(c); if (m != null && m.playing) { MusicListener.interrupted = m.player.getPackageName(); MusicListener.mine(); m.player.getTransportControls().pause(); } }
  static volatile long stay; /** The app that was just closed, so its last breath doesn't bring the player back. */ static volatile String closed; /** It may still say "playing" for a moment after it was stopped. */ static volatile long closedAt;
  /** Same signal as the remote's play button. Spotify opens itself when it gets the other kind. */
  static void resume(MediaController x) {
    stay = SystemClock.elapsedRealtime(); long t = SystemClock.uptimeMillis();
    for (int a = 0; a < 2; a++) if (!x.dispatchMediaButtonEvent(new android.view.KeyEvent(t, t, a, android.view.KeyEvent.KEYCODE_MEDIA_PLAY, 0))) { if (a == 0) x.getTransportControls().play(); return; }
  }
  static Music now(Context c) {
    Music paused = null;
    try {
      MediaSessionManager m = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
      for (MediaController x : m.getActiveSessions(new ComponentName(c, MusicListener.class))) {
        PlaybackState s = x.getPlaybackState(); MediaMetadata d = x.getMetadata(); if (s == null || d == null || s.getState() <= PlaybackState.STATE_STOPPED) continue; if (x.getPackageName().equals(closed)) { if (s.getState() == PlaybackState.STATE_PLAYING && SystemClock.elapsedRealtime() - closedAt > 4000) closed = null; else continue; }
        Music r = new Music(); r.player = x; r.title = first(d, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE); if (r.title == null) continue;
        r.artist = first(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE); r.album = first(d, MediaMetadata.METADATA_KEY_ALBUM);
        for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) if (r.art == null) r.art = cover(d.getBitmap(k));
        r.artUri = first(d, MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
        r.playing = s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING; r.len = d.getLong(MediaMetadata.METADATA_KEY_DURATION);
        r.pos = s.getPosition() + (r.playing ? (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()) : 0);
        if (r.playing) return r; if (paused == null) paused = r;
      }
    } catch (SecurityException e) { /* song access not allowed */ }
    return paused;
  }
  /** Some apps show their own round logo while the real cover is still loading. A cover fills its corners, a logo doesn't. */
  private static Bitmap cover(Bitmap b) { if (b == null || !b.hasAlpha()) return b; try { int w = b.getWidth() - 1, h = b.getHeight() - 1, clear = 0; for (int i = 0; i < 4; i++) if (b.getPixel(i % 2 * w, i / 2 * h) >>> 24 < 100) clear++; return clear >= 3 ? null : b; } catch (RuntimeException e) { return b; } }
  String id() { return title + "|" + artist + "|" + album; }
  private static String first(MediaMetadata d, String... keys) { for (String k : keys) { CharSequence v = d.getText(k); if (v != null && v.length() > 0) return v.toString(); } return null; }
}
