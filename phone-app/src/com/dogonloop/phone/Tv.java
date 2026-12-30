package com.dogonloop.phone;
import android.content.*;
import android.net.*;
import android.net.nsd.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/** The TV: finds it on the home Wi-Fi, asks to use it once, then keeps one line open. Buttons go out and every change comes in over that line. */
final class Tv {
  static final int LOOKING = 0, NONE = 1, FOUND = 2, ASKING = 3, READY = 4; private static final String KIND = "_dogonloop._tcp."; private static final int PORT = 8765;
  volatile int state = LOOKING; volatile String name = "TV", note = ""; volatile JSONObject now = new JSONObject(), hub = new JSONObject(); volatile long heard; private volatile long songPos, songAt; private volatile Socket line; private volatile OutputStream out; /** Short answers from the TV that the person should read. */ Told said = s -> { }; private volatile String host; private volatile int port = PORT;
  private final Context c; private final SharedPreferences p; Runnable changed; private final Handler ui = new Handler(Looper.getMainLooper()); private final ExecutorService io = Executors.newCachedThreadPool(), keys = Executors.newSingleThreadExecutor();
  private volatile boolean on; private volatile int round; private NsdManager.DiscoveryListener ear; private boolean refused;
  Tv(Context x, Runnable r) { c = x.getApplicationContext(); p = c.getSharedPreferences("tv", 0); changed = r; host = p.getString("host", null); port = p.getInt("port", PORT); name = p.getString("name", "TV"); try { hub = new JSONObject(p.getString("hub", "{}")); hub.remove("song"); hub.remove("home"); hub.remove("front"); } catch (JSONException e) { /* the TV tells it again */ } }
  private void say(int s) { state = s; ui.post(() -> changed.run()); }
  boolean playing() { return state == READY && now.optBoolean("on"); }

  // ---- finding it
  void resume() { if (on) return; on = true; net(true); look(); }
  void pause() { on = false; net(false); round++; quiet(); hang(); p.edit().putString("hub", hub.toString()).apply(); }
  /** The phone changes its Wi-Fi: look at once instead of waiting for the next try. */
  private ConnectivityManager.NetworkCallback wire; private Network same; private final Runnable moved = () -> { if (on && state != ASKING) look(); };
  private void net(boolean yes) {
    ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); if (!yes) { if (wire != null) try { m.unregisterNetworkCallback(wire); } catch (RuntimeException e) { /* it was gone */ } wire = null; ui.removeCallbacks(moved); return; } same = wifi();
    wire = new ConnectivityManager.NetworkCallback() { @Override public void onAvailable(Network n) { ui.post(() -> { if (n.equals(same)) return; same = n; ui.removeCallbacks(moved); ui.postDelayed(moved, 900); }); } @Override public void onLost(Network n) { ui.post(() -> { if (!n.equals(same)) return; same = null; ui.removeCallbacks(moved); ui.postDelayed(moved, 300); }); } };
    try { m.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wire); } catch (RuntimeException e) { wire = null; }
  }
  /** The TV is using the home screen that came with it, and Dog on Loop waits behind it. */ boolean away() { return state == READY && hub.has("home") && !hub.optBoolean("home"); }
  /** The TV has not said yes yet: the buttons only work inside Dog on Loop. */ boolean locked() { return state == READY && (hub.has("hand") ? hub.optInt("hand") == 0 : hub.has("paired") && !hub.optBoolean("paired")); }
  /** Whether the buttons reach whatever is on the screen. */ boolean reaches() { return !away() || hub.optBoolean("full"); }
  static final int FINE = 0, NO_WIFI = 1, OTHER = 2;
  /** Why the TV may be out of sight. */
  int why() { String me = own(); if (me == null) return NO_WIFI; String h = host; return h == null || p.getString("key", null) == null || h.substring(0, h.lastIndexOf('.') + 1).equals(me.substring(0, me.lastIndexOf('.') + 1)) ? FINE : OTHER; }
  /** Dog on Loop becomes the home screen again. The TV may ask its owner first, so this can take a while. */
  void back(Told t) { io.execute(() -> { String s; try { s = ask(host, port, "/back", new byte[0], 110_000); } catch (Exception e) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> { t.on(f); changed.run(); }); }); }
  /** The buttons for every app. The TV may ask its owner once. */
  void hand(boolean keep, Told t) { io.execute(() -> { String s; try { s = ask(host, port, "/hand?keep=" + (keep ? 1 : 0), new byte[0], 110_000); } catch (Exception e) { s = "gone"; } String f = s; ui.post(() -> { t.on(f); changed.run(); }); }); }
  /** Every TV with Dog on Loop on this Wi-Fi: address and name. */
  void all(Many t) {
    io.execute(() -> { Map<String, String> found = new java.util.concurrent.ConcurrentSkipListMap<>(); String mine = own(); if (mine != null) { String net = mine.substring(0, mine.lastIndexOf('.') + 1); ExecutorService many = Executors.newFixedThreadPool(48); for (int i = 1; i < 255; i++) { String h = net + i; if (!h.equals(mine)) many.execute(() -> { try (Socket s = new Socket()) { Network w = wifi(); if (w != null) w.bindSocket(s); s.connect(new InetSocketAddress(h, PORT), 500); } catch (IOException e) { return; } try { JSONObject o = new JSONObject(ask(h, PORT, "/hello", null, 3000)); if ("dogonloop".equals(o.optString("app"))) found.put(h, o.optString("tv", "TV")); } catch (Exception e) { /* something else */ } }); } many.shutdown(); try { many.awaitTermination(9, TimeUnit.SECONDS); } catch (InterruptedException e) { /* enough */ } } ui.post(() -> t.on(found)); });
  }
  interface Many { void on(Map<String, String> found); } /** Where the chosen TV is. */ String host() { return host; }
  /** Another TV. This phone keeps its place on the one before. */
  void use(String h, String n) { SharedPreferences.Editor e = p.edit(); if (host != null && p.getString("key", null) != null) e.putString("key@" + host, p.getString("key", null)); String k = p.getString("key@" + h, null); if (k == null) e.remove("key"); else e.putString("key", k); e.putString("host", h).putInt("port", PORT).putString("name", n).remove("hub").apply(); host = h; port = PORT; name = n; refused = false; note = ""; hub = new JSONObject(); now = new JSONObject(); round++; state = LOOKING; look(); }
  void look() { search(false); }
  /** quiet: tries again by itself, without taking away the page that says what to do. */
  private void search(boolean quiet) {
    int r = ++round; if (state != ASKING && !quiet) say(LOOKING); quiet(); hang();
    io.execute(() -> {
      if (host != null && hello(host, port, r)) return; if (!live(r)) return; ui.post(() -> listen(r)); nap(2500);
      if (live(r) && seeks()) scan(r);
      if (live(r) && seeks()) { say(NONE); nap(6000); if (live(r) && state == NONE) ui.post(() -> { if (live(r)) search(true); }); }
    });
  }
  private boolean seeks() { return state == LOOKING || state == NONE; }
  private boolean live(int r) { return on && r == round; }
  private static void nap(long t) { try { Thread.sleep(t); } catch (InterruptedException e) { /* carry on */ } }
  private void quiet() { NsdManager.DiscoveryListener e = ear; ear = null; if (e != null) try { ((NsdManager) c.getSystemService(Context.NSD_SERVICE)).stopServiceDiscovery(e); } catch (Exception x) { /* it had stopped */ } }
  private void listen(int r) {
    if (!live(r) || !seeks()) return; NsdManager m = (NsdManager) c.getSystemService(Context.NSD_SERVICE); if (m == null) return;
    ear = new NsdManager.DiscoveryListener() {
      public void onServiceFound(NsdServiceInfo s) {
        try { m.resolveService(s, new NsdManager.ResolveListener() {
          public void onServiceResolved(NsdServiceInfo i) { InetAddress a = i.getHost(); int q = i.getPort(); if (a instanceof Inet4Address) io.execute(() -> hello(a.getHostAddress(), q, r)); }
          public void onResolveFailed(NsdServiceInfo i, int e) { }
        }); } catch (Exception e) { /* the scan finds it too */ }
      }
      public void onServiceLost(NsdServiceInfo s) { } public void onDiscoveryStarted(String t) { } public void onDiscoveryStopped(String t) { } public void onStartDiscoveryFailed(String t, int e) { } public void onStopDiscoveryFailed(String t, int e) { }
    };
    try { m.discoverServices(KIND, NsdManager.PROTOCOL_DNS_SD, ear); } catch (Exception e) { ear = null; }
  }
  /** Some routers hide devices from each other's announcements, so also knock on this Wi-Fi's own addresses. */
  private void scan(int r) {
    String mine = own(); if (mine == null) return; String net = mine.substring(0, mine.lastIndexOf('.') + 1); ExecutorService many = Executors.newFixedThreadPool(48);
    for (int i = 1; i < 255; i++) {
      String h = net + i; if (h.equals(mine)) continue;
      many.execute(() -> { if (!live(r) || !seeks()) return; try (Socket s = new Socket()) { Network w = wifi(); if (w != null) w.bindSocket(s); s.connect(new InetSocketAddress(h, PORT), 400); } catch (IOException e) { return; } hello(h, PORT, r); });
    }
    many.shutdown(); try { many.awaitTermination(6, TimeUnit.SECONDS); } catch (InterruptedException e) { /* enough */ }
  }
  Network wifi() {
    ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
    for (Network n : m.getAllNetworks()) { NetworkCapabilities k = m.getNetworkCapabilities(n); if (k != null && !k.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && (k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || k.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return n; }
    return null;
  }
  String own() {
    Network n = wifi(); if (n == null) return null; LinkProperties l = ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getLinkProperties(n);
    if (l != null) for (LinkAddress a : l.getLinkAddresses()) if (a.getAddress() instanceof Inet4Address && a.getAddress().isSiteLocalAddress()) return a.getAddress().getHostAddress();
    return null;
  }
  private synchronized boolean hello(String h, int q, int r) {
    if (!live(r) || state == READY || state == ASKING) return state == READY && h.equals(host);
    try {
      JSONObject o = new JSONObject(ask(h, q, "/hello", null, 3000)); if (!"dogonloop".equals(o.optString("app")) || !live(r)) return false;
      host = h; port = q; name = o.optString("tv", "TV"); p.edit().putString("host", h).putInt("port", q).putString("name", name).apply(); ui.post(this::quiet);
      if (o.optBoolean("known")) { say(READY); follow(r); } else { say(FOUND); if (!refused) { refused = true; ui.post(this::join); } still(r); }
      return true;
    } catch (Exception e) { return false; }
  }
  /** Found, but not connected yet: is it still there? */
  private void still(int r) { io.execute(() -> { while (live(r)) { nap(6000); if (!live(r) || state == READY) return; if (state == ASKING) continue; try { if ("dogonloop".equals(new JSONObject(ask(host, port, "/hello", null, 3000)).optString("app"))) continue; } catch (Exception e) { /* gone */ } if (live(r) && state == FOUND) { refused = false; ui.post(this::look); } return; } }); }
  void typed(String s) {
    String h = s.trim().replaceAll("^https?://", "").replaceAll("[/:?].*$", ""); if (!h.matches("[0-9.]{7,15}")) { note = "That isn't a TV address"; ui.post(() -> changed.run()); return; }
    int r = ++round; note = ""; say(LOOKING); io.execute(() -> { if (!hello(h, PORT, r)) { note = "No TV answered there"; say(NONE); } });
  }
  /** This phone put Dog on Loop on that TV, so the two know each other already. */
  void given(String h, String key, String n) { round++; host = h; port = PORT; name = n == null || n.isEmpty() ? "TV" : n; refused = false; note = ""; p.edit().putString("host", h).putInt("port", PORT).putString("name", name).putString("key", key).apply(); look(); }
  void join() {
    if (state != FOUND || host == null) return; say(ASKING); String h = host; int q = port;
    io.execute(() -> {
      try { String k = ask(h, q, "/join?name=" + enc(phone()), new byte[0], 60_000).trim(); if (k.length() != 24) throw new IOException(); p.edit().putString("key", k).apply(); note = ""; say(READY); follow(round); }
      catch (Exception e) { note = "The TV didn't allow it"; say(FOUND); }
    });
  }
  static String phone() {
    String m = Build.MODEL == null ? "Phone" : Build.MODEL, b = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER; b = b.isEmpty() ? b : b.substring(0, 1).toUpperCase(Locale.ROOT) + b.substring(1);
    return m.toLowerCase(Locale.ROOT).startsWith(b.toLowerCase(Locale.ROOT)) ? m : b + " " + m;
  }

  // ---- while it is connected
  private void hang() { Socket s = line; line = null; out = null; if (s != null) io.execute(() -> { try { s.close(); } catch (IOException e) { /* closed */ } }); }
  /** Keeps the line open. A short break is mended quietly; only a longer one is shown. */
  private void follow(int r) {
    io.execute(() -> {
      long good = SystemClock.elapsedRealtime(); while (live(r) && state == READY) {
        try (Socket s = new Socket()) {
          Network w = wifi(); if (w != null) try { w.bindSocket(s); } catch (IOException e) { /* the normal way then */ } s.connect(new InetSocketAddress(host, port), 2500); s.setTcpNoDelay(true); s.setSoTimeout(9000); OutputStream o = s.getOutputStream(); o.write(("GET /live?k=" + p.getString("key", "") + " HTTP/1.1\r\nHost: tv\r\nX-Dog: 1\r\n\r\n").getBytes("UTF-8"));
          BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"), 16384); String l = in.readLine(); if (l == null) throw new IOException(); if (l.contains(" 403")) { p.edit().remove("key").apply(); now = new JSONObject(); say(FOUND); return; } while ((l = in.readLine()) != null && !l.isEmpty()) { /* the rest of the greeting */ }
          line = s; out = o; while (live(r) && (l = in.readLine()) != null) { good = SystemClock.elapsedRealtime(); if (l.isEmpty()) continue; JSONObject j = new JSONObject(l); if (j.has("hub")) hub = j.getJSONObject("hub"); if (j.has("cinema")) { now = j.getJSONObject("cinema"); heard = good; } if (j.has("album")) album = j.getJSONObject("album"); if (j.has("pos")) { songPos = j.getLong("pos"); songAt = good; } if (j.has("do")) { JSONObject x = j.getJSONObject("do"); ui.post(() -> { if (asks != null) asks.on(x); else tell("failed", "Open Dog on Loop on your phone first"); }); } if (j.has("say")) { String x = j.getString("say"); ui.post(() -> said.on(x)); } ui.post(() -> changed.run()); }
        } catch (Exception e) { /* try again below */ }
        out = null; line = null; if (!live(r) || state != READY) return; if (SystemClock.elapsedRealtime() - good > 6000) { now = new JSONObject(); say(LOOKING); ui.post(this::look); return; } nap(300);
      }
    });
  }
  /** One short order. Uses the open line, or a normal request if it is just being mended. */
  private void send(String s, String path) {
    keys.execute(() -> { OutputStream o = out; if (o != null) try { o.write((s + "\n").getBytes("UTF-8")); o.flush(); return; } catch (IOException e) { /* the other way */ } if (path != null && host != null) try { ask(host, port, path, new byte[0], 4000); } catch (Exception e) { /* the next press may work */ } });
  }
  /** Jumps inside the song, and shows it at once instead of waiting for the answer. */ void seekSong(long ms) { songPos = ms; songAt = SystemClock.elapsedRealtime(); music("seek " + ms); }
  /** Where the song is right now. */ long song() { JSONObject s = hub.optJSONObject("song"); return s == null ? 0 : songPos + (s.optBoolean("playing") ? SystemClock.elapsedRealtime() - songAt : 0); }
  interface Ask { void on(JSONObject o); } /** The TV wants something from the browser, like the next episode. */ volatile Ask asks; /** Lets the TV get the artwork early. */ void soon(boolean series, String show) { if (state == READY && !show.isEmpty()) send("soon " + (series ? 1 : 0) + " " + show.replace('\n', ' '), null); }
  interface Told { void on(String error); }
  /** Sends a video. Answers with nothing when it worked, or with a sentence for the person. */
  void play(JSONObject job, Told t) {
    io.execute(() -> {
      String e; try { String s = ask(host, port, "/play", job.toString().getBytes("UTF-8"), 9000); e = s.equals("ok") ? null : s; } catch (Exception x) { e = "The TV didn't answer. Is it still on?"; }
      String f = e; ui.post(() -> { t.on(f); changed.run(); });
    });
  }
  void open(String link, Told t) { io.execute(() -> { String s; try { s = ask(host, port, "/cast?u=" + enc(link), new byte[0], 15_000); } catch (Exception x) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> t.on(f)); }); }
  void tell(String what, String v) { send("film " + what + " " + v, "/cinema?c=" + what + "&v=" + enc(v)); }
  void key(String n) { if (state == READY) send("key " + n, "/key?n=" + n); }
  /** The TV is reachable, but its picture is off. */ boolean asleep() { return state == READY && hub.has("awake") && !hub.optBoolean("awake"); } void on() { send("on", null); }
  void volume(int v) { send("vol " + v, "/volume?v=" + v); } void bright(int v) { send("bright " + v, "/bright?v=" + v); } void mute(boolean on) { send("mute " + (on ? 1 : 0), null); } void music(String what) { send("music " + what, null); } void type(String s) { send("text " + s.replace('\n', ' '), null); }
  void sound(boolean on) { keys.execute(() -> { try { ask(host, port, "/tvsound?on=" + (on ? 1 : 0), new byte[0], 4000); } catch (Exception e) { /* the volume buttons still work */ } }); }
  /** Where the film is on the TV right now, in milliseconds. */
  long at() { long a = now.optLong("at"); return now.optBoolean("playing") && !now.optBoolean("loading") ? a + (long) ((SystemClock.elapsedRealtime() - heard) * now.optDouble("speed", 1)) : a; }

  /** Asks the TV for something and hands over its answer, or nothing if it didn't answer. */
  void get(String path, Told t) { io.execute(() -> { String s = null; try { s = ask(host, port, path, null, 25_000); } catch (Exception e) { /* nothing then */ } String f = s; ui.post(() -> t.on(f)); }); }
  /** What the TV says about the album that is open there. */ volatile JSONObject album = new JSONObject(); void album(String s) { send("album " + s, null); } /** Waits for the answer. */ String photo(String path, byte[] b) throws IOException { return ask(host, port, path, b, 15_000); }
  /** A sentence from the TV for the person. */ static final class Said extends IOException { Said(String s) { super(s); } }
  byte[] shot() throws IOException { if (host == null) throw new IOException("no TV yet"); HttpURLConnection x = open(host, port, "/shot"); try { x.setReadTimeout(32_000); if (x.getResponseCode() == 409) try (InputStream in = x.getErrorStream()) { throw new Said(Finder.text(in, 400)); } if (x.getResponseCode() != 200) throw new IOException("none"); try (InputStream in = x.getInputStream()) { return Pics.all(in); } } finally { x.disconnect(); } }
  /** An open line of its own, like for the screen. */
  Socket line(String path) throws IOException { Socket s = new Socket(); Network w = wifi(); if (w != null) try { w.bindSocket(s); } catch (IOException e) { /* the normal way */ } s.connect(new InetSocketAddress(host, port), 3000); s.setTcpNoDelay(true); s.setSoTimeout(12_000); s.getOutputStream().write(("GET " + path + "?k=" + p.getString("key", "") + " HTTP/1.1\r\nHost: tv\r\nX-Dog: 1\r\n\r\n").getBytes("UTF-8")); return s; }
  void send(String path, byte[] b, Told t) { io.execute(() -> { String s; try { s = ask(host, port, path, b, 15_000); } catch (Exception e) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> t.on(f)); }); }
  /** One request to the TV that is already known, without the app being open. */
  static String quick(Context c, String path, byte[] b) throws IOException { SharedPreferences p = c.getApplicationContext().getSharedPreferences("tv", 0); String h = p.getString("host", null), k = p.getString("key", null); if (h == null || k == null) throw new IOException("no TV yet"); HttpURLConnection x = (HttpURLConnection) new URL("http://" + h + ":" + p.getInt("port", PORT) + path + (path.contains("?") ? "&" : "?") + "k=" + k).openConnection(); try { x.setConnectTimeout(3000); x.setReadTimeout(12_000); x.setRequestProperty("X-Dog", "1"); x.setRequestMethod("POST"); x.setDoOutput(true); x.setFixedLengthStreamingMode(b.length); try (OutputStream o = x.getOutputStream()) { o.write(b); } if (x.getResponseCode() != 200) throw new IOException("answer " + x.getResponseCode()); try (InputStream in = x.getInputStream()) { return Finder.text(in, 4_000_000); } } finally { x.disconnect(); } }
  void words(String name, String text, Told t) { io.execute(() -> { String s; try { s = ask(host, port, "/subtitles?n=" + enc(name), text.getBytes("UTF-8"), 15_000); } catch (Exception e) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> t.on(f)); }); }
  void post(String path, Told t) { io.execute(() -> { String s; try { s = ask(host, port, path, new byte[0], 15_000); } catch (Exception e) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> t.on(f)); }); }
  /** Good night: minutes, "film" or "off". */ void night(String v) { send("night " + v, "/cmd?q=" + enc(v.equals("off") ? "stop good night" : "good night " + v)); } /** Jumps over the intro, or presses the app's own button for it. */ void skip() { send("skip x", null); }
  /** For something that takes the TV a while. */ void slow(String path, Told t) { io.execute(() -> { String s; try { s = ask(host, port, path, new byte[0], 34_000); } catch (Exception e) { s = "The TV didn't answer. Is it still on?"; } String f = s; ui.post(() -> t.on(f)); }); }
  void command(String s, Told t) { post("/cmd?q=" + enc(s), t); }
  /** A picture from the TV. */
  byte[] bytes(String path) throws IOException { if (host == null) throw new IOException("no TV yet"); HttpURLConnection x = open(host, port, path); try { x.setReadTimeout(9000); if (x.getResponseCode() != 200) throw new IOException("none"); try (InputStream in = x.getInputStream()) { return Pics.all(in); } } finally { x.disconnect(); } }
  /** The TV's own sound, as it plays. */
  Socket ears(String path, boolean again) throws IOException { Socket s = new Socket(); Network w = wifi(); if (w != null) try { w.bindSocket(s); } catch (IOException e) { /* the normal way */ } s.setReceiveBufferSize(1 << 15); s.connect(new InetSocketAddress(host, port), 3000); s.setTcpNoDelay(true); s.setSoTimeout(6000); s.getOutputStream().write(("GET " + path + "?v=2&again=" + (again ? 1 : 0) + "&k=" + p.getString("key", "") + " HTTP/1.1\r\nHost: tv\r\nX-Dog: 1\r\n\r\n").getBytes("UTF-8")); return s; }
  interface Part { void on(int percent); }
  /** Sends a photo or a video from this phone. */
  void file(InputStream in, long size, String type, String title, Part part, Told t) {
    io.execute(() -> {
      String s; HttpURLConnection x = null; try (InputStream i = in) {
        x = open(host, port, "/upload?t=" + enc(type) + "&n=" + enc(title)); x.setReadTimeout(60_000); x.setRequestMethod("POST"); x.setDoOutput(true); x.setFixedLengthStreamingMode(size); try (OutputStream o = x.getOutputStream()) { byte[] b = new byte[65536]; long sum = 0; int n, was = -1; while ((n = i.read(b)) > 0) { o.write(b, 0, n); sum += n; int q = (int) (sum * 100 / Math.max(1, size)); if (q != was) { was = q; ui.post(() -> part.on(q)); } } } try (InputStream q = x.getInputStream()) { s = Finder.text(q, 4000); }
      } catch (Exception e) { s = "Sending stopped. Try again"; } finally { if (x != null) x.disconnect(); } String f = s; ui.post(() -> t.on(f));
    });
  }
  /** Knocks on the sleeping TV's network card. Works when the TV allows being switched on over the network. */
  void wake() { String m = hub.optString("mac"); io.execute(() -> { try (DatagramSocket s = new DatagramSocket()) { Network w = wifi(); if (w != null) w.bindSocket(s); s.setBroadcast(true); String[] x = m.split(":"); if (x.length == 6) { byte[] b = new byte[102]; Arrays.fill(b, 0, 6, (byte) 255); for (int i = 6; i < 102; i++) b[i] = (byte) Integer.parseInt(x[i % 6], 16); String me = own(); for (int k = 0; k < 4; k++) { for (String a : new String[]{"255.255.255.255", me == null ? null : me.substring(0, me.lastIndexOf('.')) + ".255", host}) if (a != null) try { s.send(new DatagramPacket(b, b.length, InetAddress.getByName(a), 9)); } catch (IOException e) { /* the next one */ } nap(150); } } } catch (Exception e) { /* it stays asleep */ } ui.post(this::look); }); }

  private static final class Denied extends IOException { }
  private static String enc(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (UnsupportedEncodingException e) { return ""; } }
  private HttpURLConnection open(String h, int q, String path) throws IOException {
    URL u = new URL("http://" + h + ":" + q + path + (path.contains("?") ? "&" : "?") + "k=" + p.getString("key", "")); Network w = wifi(); HttpURLConnection x;
    try { x = (HttpURLConnection) (w == null ? u.openConnection() : w.openConnection(u)); } catch (IOException e) { x = (HttpURLConnection) u.openConnection(); }
    x.setConnectTimeout(3000); x.setRequestProperty("X-Dog", "1"); return x;
  }
  private String ask(String h, int q, String path, byte[] body, int wait) throws IOException {
    HttpURLConnection x = open(h, q, path); try { x.setReadTimeout(wait);
      if (body != null) { x.setRequestMethod("POST"); x.setDoOutput(true); x.setFixedLengthStreamingMode(body.length); try (OutputStream o = x.getOutputStream()) { o.write(body); } }
      int code = x.getResponseCode(); if (code == 403) throw new Denied(); if (code != 200) throw new IOException("answer " + code); try (InputStream in = x.getInputStream()) { return Finder.text(in, 400_000); }
    } finally { x.disconnect(); }
  }
}
