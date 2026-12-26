package com.dogonloop.playerone;
import android.content.*;
import android.media.tv.*;
import android.net.Uri;
import java.util.*;
/** The TV's own sockets: HDMI, antenna and the rest. Android has an official way to list them and to switch to one. */
final class Inputs {
  static final class Socket { String id, name, device = ""; int icon; boolean ready; Uri uri; /** The name the person gave it, else what is plugged in, else the socket. */ String title() { return device.isEmpty() ? name : device; } }
  static final String[] NAMES = {"Gaming PC", "Laptop", "PlayStation", "Xbox", "Switch", "Set-top box", "Soundbar", "Camera"};

  static List<Socket> all(Context c) {
    List<Socket> l = new ArrayList<>(); TvInputManager m = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE); if (m == null) return l; Map<String, Socket> at = new HashMap<>(); List<TvInputInfo> infos; try { infos = m.getTvInputList(); } catch (Exception e) { return l; } SharedPreferences p = c.getSharedPreferences("inputs", 0); boolean antenna = false;
    for (TvInputInfo i : infos) if (i.getParentId() == null) {
      int t = i.getType(); boolean out = i.isPassthroughInput(); if (!out && (t != TvInputInfo.TYPE_TUNER || !i.getServiceInfo().packageName.contains("tuner") || antenna)) continue; Socket s = new Socket(); s.id = i.getId(); int state = 0; try { state = m.getInputState(s.id); } catch (Exception e) { /* counts as ready */ } s.ready = state != TvInputManager.INPUT_STATE_DISCONNECTED;
      if (out) { CharSequence n = i.loadLabel(c); s.name = n == null ? "Input" : n.toString().replace("/MHL", ""); s.icon = t == TvInputInfo.TYPE_HDMI ? Icons.HDMI : Icons.PLUG; s.uri = TvContract.buildChannelUriForPassthroughInput(s.id); } else { antenna = true; s.name = "Antenna"; s.icon = Icons.AERIAL; s.uri = TvContract.Channels.CONTENT_URI; } at.put(s.id, s); l.add(s);
    }
    for (TvInputInfo i : infos) if (i.getParentId() != null) { Socket s = at.get(i.getParentId()); CharSequence n = i.loadLabel(c); if (s != null && n != null) s.device = n.toString(); } // a device that told the TV its name
    for (Socket s : l) s.device = p.getString(s.id, s.device); Collections.sort(l, (a, b) -> order(a) - order(b)); return l;
  }
  private static int order(Socket s) { return s.icon == Icons.HDMI ? number(s.name) : s.icon == Icons.AERIAL ? 50 : 60; } private static int number(String s) { String n = s.replaceAll("\\D", ""); return n.isEmpty() ? 9 : Integer.parseInt(n.substring(0, Math.min(2, n.length()))); }
  static void name(Context c, Socket s, String n) { SharedPreferences.Editor e = c.getSharedPreferences("inputs", 0).edit(); if (n == null) e.remove(s.id); else e.putString(s.id, n); e.apply(); s.device = n == null ? "" : n; }
  /** The music makes room, because the TV plays the sound of the new input. */
  static boolean go(Context c, Socket s) {
    Music.makeRoom(c); Intent i = new Intent(Intent.ACTION_VIEW, s.uri); boolean ok = Apps.start(c, i); if (ok) { Hub.front = "input"; c.getSharedPreferences("inputs", 0).edit().putString("last", s.id).apply(); } return ok;
  }
  static Socket find(Context c, String words) { String w = words.toLowerCase(Locale.ROOT).replace(" ", ""); for (Socket s : all(c)) if (s.name.toLowerCase(Locale.ROOT).replace(" ", "").startsWith(w) || !s.device.isEmpty() && s.device.toLowerCase(Locale.ROOT).replace(" ", "").contains(w)) return s; return null; }
}
