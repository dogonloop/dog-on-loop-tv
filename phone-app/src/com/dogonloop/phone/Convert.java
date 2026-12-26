package com.dogonloop.phone;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.*;
import com.google.common.collect.ImmutableList;
import java.io.*;
/** Makes photos and videos fit the TV. Phones film in 4K, HDR and Dolby Vision, which a 1080p TV can't play; this phone's chip turns them into ordinary Full HD in a moment. */
final class Convert {
  interface Done { void on(File f, String error); } interface Part { void on(int percent); }
  // ---- photos
  /** The photo, the right way up, no larger than this. A video gives its first good picture. */
  static Bitmap view(Context c, Uri u, boolean film, int w, int h) throws IOException {
    if (film) { if (Build.VERSION.SDK_INT >= 29) try { return c.getContentResolver().loadThumbnail(u, new android.util.Size(1280, 1280), null); } catch (IOException e) { /* the slower way */ } MediaMetadataRetriever r = new MediaMetadataRetriever(); try { r.setDataSource(c, u); return r.getFrameAtTime(1_000_000); } finally { try { r.release(); } catch (Exception e) { /* gone */ } } }
    if (Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, i, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); float iw = i.getSize().getWidth(), ih = i.getSize().getHeight(), k = Math.min(1, Math.min(w / iw, h / ih)); d.setTargetSize(Math.max(1, Math.round(iw * k)), Math.max(1, Math.round(ih * k))); });
    BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); } int k = 1; while (Math.max(o.outWidth, o.outHeight) / (k * 2) >= Math.max(w, h)) k *= 2; o = new BitmapFactory.Options(); o.inSampleSize = k; Bitmap b; try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o); } if (b == null) throw new IOException("no picture");
    int turn = 0; try (InputStream in = c.getContentResolver().openInputStream(u)) { turn = new androidx.exifinterface.media.ExifInterface(in).getRotationDegrees(); } catch (Exception e) { /* upright then */ } float z = Math.min(1, Math.min(w / (float) (turn % 180 == 0 ? b.getWidth() : b.getHeight()), h / (float) (turn % 180 == 0 ? b.getHeight() : b.getWidth()))); Matrix m = new Matrix(); m.postScale(z, z); m.postRotate(turn); return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
  }
  static Bitmap small(Context c, Uri u, boolean film, int px) throws IOException { if (Build.VERSION.SDK_INT >= 29) try { return c.getContentResolver().loadThumbnail(u, new android.util.Size(px, px), null); } catch (IOException | RuntimeException e) { /* the slower way */ } return view(c, u, film, px, px); }
  /** Exactly what the TV needs, so it arrives in a moment. */
  static byte[] tv(Context c, Uri u, boolean film) throws IOException { return jpeg(view(c, u, film, 1920, 1080)); }
  private static byte[] jpeg(Bitmap b) throws IOException { if (b == null) throw new IOException("no picture"); ByteArrayOutputStream o = new ByteArrayOutputStream(700_000); b.compress(Bitmap.CompressFormat.JPEG, 90, o); b.recycle(); return o.toByteArray(); }
  /** A photo as a wallpaper for a wide screen. A tall one stands on the right, where the home screen has room, on its own soft colours. */
  static byte[] wall(Context c, Uri u) throws IOException {
    Bitmap b = view(c, u, false, 3400, 1500); if (b == null) throw new IOException("no picture"); if (b.getConfig() != Bitmap.Config.ARGB_8888) b = b.copy(Bitmap.Config.ARGB_8888, false); Bitmap o = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(o); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG | Paint.ANTI_ALIAS_FLAG); float r = b.getWidth() / (float) b.getHeight(); if (r >= 1.3f) { float z = Math.max(1920f / b.getWidth(), 1080f / b.getHeight()), w = b.getWidth() * z, h = b.getHeight() * z; k.drawBitmap(b, null, new RectF((1920 - w) / 2, (1080 - h) * .35f, (1920 + w) / 2, (1080 - h) * .35f + h), p); return jpeg(o); }
    Bitmap s = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(b, 14, 8, true), 60, 34, true), 240, 135, true); k.drawBitmap(s, null, new Rect(0, 0, 1920, 1080), p); k.drawColor(0x59000000); float h = 1080, w = h * r, x = Math.min(1920 - w, 1240 - w / 2); int save = k.saveLayer(0, 0, 1920, 1080, null); k.drawBitmap(b, null, new RectF(x, 0, x + w, h), p); Paint e = new Paint(); e.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN)); float edge = Math.min(.3f, 150 / w); e.setShader(new LinearGradient(x, 0, x + w, 0, new int[]{0, 0xFF000000, 0xFF000000, x + w > 1915 ? 0xFF000000 : 0}, new float[]{0, edge, 1 - edge, 1}, Shader.TileMode.CLAMP)); k.drawRect(0, 0, 1920, 1080, e); k.restoreToCount(save); return jpeg(o);
  }
  /** One part of the photo, as sharp as the photo is. Numbers from 0 to 1. */
  static byte[] part(Context c, Uri u, float x, float y, float w, float h) throws IOException {
    if (Build.VERSION.SDK_INT < 28) return null; return jpeg(ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, i, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); float iw = i.getSize().getWidth(), ih = i.getSize().getHeight(), k = Math.min(1, Math.min(1920 / (iw * w), 1080 / (ih * h))); int W = Math.max(8, Math.round(iw * k)), H = Math.max(8, Math.round(ih * k)); d.setTargetSize(W, H); int l = Math.max(0, Math.round(x * W)), t = Math.max(0, Math.round(y * H)); d.setCrop(new Rect(l, t, Math.max(l + 1, Math.min(W, Math.round((x + w) * W))), Math.max(t + 1, Math.min(H, Math.round((y + h) * H))))); }));
  }
  /** Name and text of a subtitle file, also when it is still packed in a .zip. Null when there are none in it. */
  static String[] words(String name, InputStream in) throws IOException {
    byte[] b = bytes(in); if (b.length > 3 && b[0] == 'P' && b[1] == 'K') { java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new ByteArrayInputStream(b)); b = null; for (java.util.zip.ZipEntry e; b == null && (e = z.getNextEntry()) != null; ) if (e.getName().matches("(?i).*\\.(srt|ass|ssa|vtt)")) { name = e.getName().replaceAll("^.*/", ""); b = bytes(z); } if (b == null) return null; }
    String t; if (b.length > 2 && (b[0] == (byte) 0xFF && b[1] == (byte) 0xFE || b[0] == (byte) 0xFE && b[1] == (byte) 0xFF)) t = new String(b, "UTF-16"); else try { t = java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString(); } catch (java.nio.charset.CharacterCodingException e) { t = new String(b, "windows-1252"); }
    if (t.contains("Dialogue:")) { StringBuilder o = new StringBuilder(); for (String l : t.split("\\r?\\n")) if (l.startsWith("Dialogue:") && !l.matches(".*\\\\p[1-9].*")) o.append(l).append('\n'); t = o.toString(); } else if (!t.contains("-->")) return null; if (t.isEmpty() || t.length() > 450_000) return null; return new String[]{name.replaceFirst("\\.[^.]{2,4}$", ""), t};
  }
  private static byte[] bytes(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; while (o.size() < 4_000_000 && (n = in.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); }
  /** Whether the TV can't play this video as it is. */
  static boolean heavy(Context c, Uri u, long size) {
    MediaExtractor e = new MediaExtractor(); try { e.setDataSource(c, u, null); for (int i = 0; i < e.getTrackCount(); i++) { MediaFormat f = e.getTrackFormat(i); String m = String.valueOf(f.getString(MediaFormat.KEY_MIME)); if (!m.startsWith("video/")) continue; int w = num(f, MediaFormat.KEY_WIDTH), h = num(f, MediaFormat.KEY_HEIGHT), t = num(f, MediaFormat.KEY_COLOR_TRANSFER), p = num(f, MediaFormat.KEY_PROFILE); long len = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0; boolean ten = m.equals("video/hevc") && p > 1 || m.equals("video/avc") && p == 16 || t == 6 || t == 7; return !m.equals("video/avc") && !m.equals("video/hevc") || Math.max(w, h) > 1920 || Math.min(w, h) > 1088 || ten || len > 0 && size * 8_000_000. / len > 40_000_000; } } catch (Exception x) { /* send it as it is */ } finally { e.release(); } return false;
  }
  private static int num(MediaFormat f, String k) { try { return f.containsKey(k) ? f.getInteger(k) : 0; } catch (ClassCastException e) { return 0; } }
  /** Main thread. */
  static void video(Context c, Uri u, Part part, Done done) { video(c, u, part, done, Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL); }
  private static void video(Context c, Uri u, Part part, Done done, int hdr) {
    File out = new File(c.getCacheDir(), "send.mp4"); out.delete(); Handler h = new Handler(Looper.getMainLooper()); boolean[] over = {false}; Transformer t = new Transformer.Builder(c).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(new DefaultEncoderFactory.Builder(c).setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(14_000_000).build()).build()).addListener(new Transformer.Listener() {
      @Override public void onCompleted(Composition a, ExportResult r) { over[0] = true; done.on(out, null); }
      @Override public void onError(Composition a, ExportResult r, ExportException e) { over[0] = true; android.util.Log.w("Convert", "mode " + hdr, e); if (hdr == Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL) video(c, u, part, done, Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC); else if (hdr == Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC) video(c, u, part, done, Composition.HDR_MODE_EXPERIMENTAL_FORCE_INTERPRET_HDR_AS_SDR); else done.on(null, e.getErrorCodeName()); }
    }).build();
    EditedMediaItem i = new EditedMediaItem.Builder(MediaItem.fromUri(u)).setEffects(new Effects(ImmutableList.of(), ImmutableList.of(Presentation.createForWidthAndHeight(1920, 1080, Presentation.LAYOUT_SCALE_TO_FIT)))).build(); t.start(new Composition.Builder(new EditedMediaItemSequence(i)).setHdrMode(hdr).build(), out.getPath());
    ProgressHolder p = new ProgressHolder(); h.post(new Runnable() { @Override public void run() { if (over[0]) return; if (t.getProgress(p) == Transformer.PROGRESS_STATE_AVAILABLE) part.on(p.progress); h.postDelayed(this, 200); } });
  }
  /** A photo the right way up, no larger than the TV needs. Works for every type this phone can show. */
  static byte[] photo(Context c, Uri u) throws IOException {
    Bitmap b; if (Build.VERSION.SDK_INT >= 28) b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, i, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); float k = Math.min(1, 2560f / Math.max(i.getSize().getWidth(), i.getSize().getHeight())); d.setTargetSize(Math.max(1, Math.round(i.getSize().getWidth() * k)), Math.max(1, Math.round(i.getSize().getHeight() * k))); }); else try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2; b = BitmapFactory.decodeStream(in, null, o); }
    if (b == null) throw new IOException("no picture"); ByteArrayOutputStream o = new ByteArrayOutputStream(900_000); b.compress(Bitmap.CompressFormat.JPEG, 92, o); return o.toByteArray();
  }
}
