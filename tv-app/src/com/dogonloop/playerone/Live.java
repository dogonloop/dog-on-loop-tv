package com.dogonloop.playerone;
import android.content.Context;
import java.io.*;
import java.net.Socket;
import java.util.*;
import org.json.*;
/** The open line to a phone. The TV sends every change the moment it happens; the phone sends button presses as short lines of text. */
final class Live {
  private static final Object bell = new Object(); private static int rings; private static volatile int lines;
  /** Something changed that a phone may be showing. */
  static void poke() { synchronized (bell) { rings++; bell.notifyAll(); } }
  static boolean any() { return lines > 0; }
  private static final Map<Queue<JSONObject>, String> open = new java.util.concurrent.ConcurrentHashMap<>();
  /** Asks the phone that sent a video to do something, like opening the next episode. False when that phone isn't there. */
  static boolean ask(String key, JSONObject o) { boolean any = false; for (Map.Entry<Queue<JSONObject>, String> e : open.entrySet()) if (e.getValue().equals(key)) { e.getKey().add(o); any = true; } poke(); return any; }
  static boolean has(String key) { return key != null && open.containsValue(key); }

  static void run(PhoneService c, Socket s, InputStream in, String key) throws IOException {
    s.setTcpNoDelay(true); s.setSoTimeout(0); s.setKeepAlive(true); OutputStream o = new BufferedOutputStream(s.getOutputStream(), 8192); o.write("HTTP/1.1 200 OK\r\nContent-Type: application/x-ndjson\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".getBytes("UTF-8")); o.flush(); lines++; Queue<JSONObject> asks = new java.util.concurrent.ConcurrentLinkedQueue<JSONObject>() { @Override public int hashCode() { return System.identityHashCode(this); } @Override public boolean equals(Object x) { return x == this; } }; open.put(asks, key);
    try {
      new Thread(() -> { try { tell(c, s, o, asks, key); } catch (Exception e) { /* the phone left */ } finally { try { s.close(); } catch (IOException e) { /* closed */ } } }, "live").start();
      BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 1024); for (String l; (l = r.readLine()) != null && l.length() < 4000; ) { int i = l.indexOf(' '); String what = i < 0 ? l : l.substring(0, i), v = i < 0 ? "" : l.substring(i + 1), back = c.order(what, v); if (!back.equals("ok") && !back.isEmpty()) synchronized (o) { send(o, new JSONObject().put("say", back)); } }
    } catch (Exception e) { /* the phone left */ } finally { lines--; open.remove(asks); try { s.close(); } catch (IOException e) { /* closed */ } poke(); }
  }
  private static void send(OutputStream o, JSONObject j) throws IOException { o.write(j.toString().getBytes("UTF-8")); o.write('\n'); o.flush(); }
  private static void tell(PhoneService c, Socket s, OutputStream o, Queue<JSONObject> asks, String key) throws Exception {
    Hub h = Hub.get(c); String hub = "", film = "", album = "{}"; int heard = -1; long quiet = 0, at = -9999, when = 0;
    while (!s.isClosed()) { if (key != null && key.length() == 24 && !Phones.knows(c, key)) return; // it was removed on the TV
      synchronized (bell) { if (heard == rings) bell.wait(Cinema.showing() ? 500 : 1500); heard = rings; }
      JSONObject a = h.state(); String x = a.toString(), y = Cinema.state(); boolean news = false; Music m = h.song; long t = android.os.SystemClock.elapsedRealtime(), p = m == null ? 0 : h.position(m); synchronized (o) { for (JSONObject q; (q = asks.poll()) != null; ) { send(o, new JSONObject().put("do", q)); news = true; } if (!x.equals(hub)) { hub = x; send(o, new JSONObject().put("hub", a)); news = true; } if (!y.equals(film)) { film = y; send(o, new JSONObject().put("cinema", new JSONObject(y))); news = true; } JSONObject g = Gallery.state(); String gs = g.toString(); if (!gs.equals(album)) { album = gs; send(o, new JSONObject().put("album", g)); news = true; } if (m != null && (news || Math.abs(p - at - (m.playing ? t - when : 0)) > 900)) { at = p; when = t; send(o, new JSONObject().put("pos", p)); news = true; } if (news) quiet = 0; else if (++quiet >= 2) { o.write('\n'); o.flush(); quiet = 0; } }
      Thread.sleep(35); // several changes at once become one message
    }
  }
}
