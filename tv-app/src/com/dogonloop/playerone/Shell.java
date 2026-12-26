package com.dogonloop.playerone;
import android.content.*;
import android.media.*;
/** What the helper needs so that Android knows who is asking for the sound: its debugging service, which its owner has allowed. */
@android.annotation.TargetApi(31) final class Shell extends ContextWrapper {
  private static final String NAME = "com.android.shell"; private Shell(Context c) { super(c); }
  @Override public String getPackageName() { return NAME; } @Override public String getOpPackageName() { return NAME; } @Override public Context getApplicationContext() { return this; }
  @Override public AttributionSource getAttributionSource() { return new AttributionSource.Builder(android.os.Process.myUid()).setPackageName(NAME).build(); }
  private static Context mine;
  /** The app has gone in the middle of it: the speakers must not take over by themselves. */ static void hush() { try { ((AudioManager) mine.getSystemService(Context.AUDIO_SERVICE)).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0); } catch (RuntimeException e) { /* nothing more can be done */ } }
  /** Android has a volume of its own for this inner line. It goes to full only once the sound really runs there and not to the speakers. */
  static void full() { new Thread(() -> { try { AudioManager m = (AudioManager) mine.getSystemService(Context.AUDIO_SERVICE); java.lang.reflect.Method where = AudioManager.class.getMethod("getDevicesForStream", int.class); for (int i = 0; i < 40; i++) { if ((Integer) where.invoke(m, AudioManager.STREAM_MUSIC) == 0x8000) { m.setStreamVolume(AudioManager.STREAM_MUSIC, m.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0); return; } Thread.sleep(50); } } catch (Exception e) { /* then it is quieter */ } }).start(); }
  static AudioRecord record() throws Exception {
    Class<?> t = Class.forName("android.app.ActivityThread"); java.lang.reflect.Constructor<?> k = t.getDeclaredConstructor(); k.setAccessible(true); Object a = k.newInstance(); java.lang.reflect.Field now = t.getDeclaredField("sCurrentActivityThread"), sys = t.getDeclaredField("mSystemThread"); now.setAccessible(true); now.set(null, a); sys.setAccessible(true); sys.setBoolean(a, true); Context c = mine = new Shell((Context) t.getDeclaredMethod("getSystemContext").invoke(a));
    return new AudioRecord.Builder().setContext(c).setAudioSource(MediaRecorder.AudioSource.REMOTE_SUBMIX).setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()).setBufferSizeInBytes(48000 / 5 * 4).build();
  }
}
