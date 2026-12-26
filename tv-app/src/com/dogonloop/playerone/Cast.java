package com.dogonloop.playerone;
import android.content.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.regex.*;
/** Sends any link to the best place on the TV: its own app, the video player, or the browser. */
final class Cast {
  private static final String[][] HOME = {{"music.youtube.com", "com.google.android.youtube.tvmusic"}, {"youtube.com", "com.google.android.youtube.tv"}, {"youtu.be", "com.google.android.youtube.tv"}, {"netflix.com", "com.netflix.ninja"}, {"primevideo.com", "com.amazon.amazonvideo.livingroom"}, {"hotstar.com", "in.startv.hotstar"}, {"crunchyroll.com", "com.crunchyroll.crunchyroid"}, {"spotify.com", "com.spotify.tv.android"}, {"twitch.tv", "tv.twitch.android.app"}, {"sonyliv.com", "com.sonyliv"}, {"zee5.com", "com.graymatrix.did"}};
  private static final Pattern MEDIA = Pattern.compile("(?i).*\\.(m3u8|mpd|mp4|m4v|mkv|webm|mov|avi|ts|mp3|m4a|flac)$"), INSIDE = Pattern.compile("(?i)https?:(?:\\\\?/){2}[^\"'<>\\s\\\\]+(?:\\\\?/[^\"'<>\\s\\\\]*)*\\.(?:m3u8|mp4|webm)(?:\\?[^\"'<>\\s\\\\]*)?"), TAG = Pattern.compile("(?is)<(?:video|source)[^>]+src=[\"']([^\"']+)[\"']");
  static String go(Context c, String raw) {
    Matcher f = Pattern.compile("https?://\\S+").matcher(raw.trim()); String s = f.find() ? f.group() : "https://" + raw.trim(); String host; try { host = new URL(s).getHost().toLowerCase(java.util.Locale.ROOT); } catch (Exception e) { return "That doesn't look like a link"; }
    for (String[] h : HOME) if (host.equals(h[0]) || host.endsWith("." + h[0])) { if (!h[1].contains("music") && !h[1].contains("spotify")) Music.makeRoom(c); if (Apps.start(c, new Intent(Intent.ACTION_VIEW, Uri.parse(s)).setPackage(h[1]))) return "Opening it in its own app"; if (Apps.open(c, h[1])) return "That app can't open links on this TV, so I opened the app itself"; break; }
    if (MEDIA.matcher(Uri.parse(s).getPath() == null ? "" : Uri.parse(s).getPath()).matches()) return play(c, s, "Playing the video");
    try {
      HttpURLConnection h = (HttpURLConnection) new URL(s).openConnection(); h.setConnectTimeout(6000); h.setReadTimeout(8000); h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Safari/537.36");
      try (InputStream in = h.getInputStream()) {
        String t = String.valueOf(h.getContentType()).toLowerCase(java.util.Locale.ROOT); if (t.startsWith("video/") || t.startsWith("audio/") || t.contains("mpegurl")) return play(c, s, "Playing the video");
        if (t.contains("html")) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; while (o.size() < 3_000_000 && (n = in.read(b)) > 0) o.write(b, 0, n); String p = o.toString("UTF-8"), v = null; Matcher m = TAG.matcher(p); while (m.find() && v == null) { String q = m.group(1).replace("&amp;", "&"); if (!q.startsWith("blob:") && !q.startsWith("data:")) v = new URL(h.getURL(), q).toString(); }
          if (v == null) { m = INSIDE.matcher(p); while (m.find()) { String q = m.group().replace("\\/", "/").replace("&amp;", "&"); if (v == null || q.contains(".m3u8") && !v.contains(".m3u8")) v = q; } } if (v != null) return play(c, v, "Found the video on that page and playing it"); }
      } finally { h.disconnect(); }
    } catch (Exception e) { /* let the browser try */ }
    return Apps.start(c, new Intent(Intent.ACTION_VIEW, Uri.parse(s)).setPackage("com.phlox.tvwebbrowser")) || Apps.link(c, s) ? "No direct video found, so I opened the page in the TV's browser" : "Nothing on the TV can open that";
  }
  /** What the TV's player was last given, so a phone can play the same sound. */
  static volatile String now;
  static org.json.JSONObject listen(Context c) throws Exception {
    org.json.JSONObject o = new org.json.JSONObject(); if (now == null) return o;
    for (android.media.session.MediaController x : ((android.media.session.MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(c, MusicListener.class))) if (x.getPackageName().equals("org.videolan.vlc") && x.getPlaybackState() != null) {
      android.media.session.PlaybackState s = x.getPlaybackState(); boolean on = s.getState() == android.media.session.PlaybackState.STATE_PLAYING; if (s.getState() <= 1) return o; long at = s.getPosition() + (on ? (long) ((android.os.SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()) : 0);
      return o.put("url", now.replace("http://127.0.0.1:" + PhoneService.PORT, "")).put("at", at).put("playing", on);
    } return o;
  }
  /** The TV's own player shows it. Titles from file names lose their ending. */
  static String play(Context c, String url, String ok) { now = url; try { String t = Uri.parse(url).getLastPathSegment(); t = url.startsWith("http://127.0.0.1") && t != null ? t.replaceAll("\\.\\w{2,4}$", "").replace('_', ' ') : ""; return Cinema.play(c, Cinema.Job.from(new org.json.JSONObject().put("url", url).put("title", t).put("page", url.startsWith("http://127.0.0.1") ? "" : url))).equals("ok") ? ok : "The TV's player didn't start"; } catch (org.json.JSONException e) { return "That address doesn't work"; } }
}
