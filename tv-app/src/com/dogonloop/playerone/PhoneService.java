package com.dogonloop.playerone;
import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.concurrent.*;
import org.json.*;
/** Small web page for phones on the home Wi-Fi. Every request needs the secret from the QR code. */
public class PhoneService extends Service {
  static final int PORT = 8765;
  private ServerSocket server; private final ExecutorService pool = Executors.newCachedThreadPool();
  static String key(Context c) {
    SharedPreferences p = c.getSharedPreferences("p1", 0); String k = p.getString("key", null);
    if (k == null) {
      String abc = "abcdefghjkmnpqrstuvwxyz23456789"; StringBuilder b = new StringBuilder(); SecureRandom r = new SecureRandom();
      for (int i = 0; i < 12; i++) b.append(abc.charAt(r.nextInt(abc.length())));
      p.edit().putString("key", k = b.toString()).apply();
    }
    return k;
  }
  static String url(Context c) { String ip = Net.localIp(); return ip == null ? null : "http://" + ip + ":" + PORT + "/?k=" + key(c); }
  @Override public IBinder onBind(Intent i) { return null; }
  private static volatile PhoneService me; private Notification note;
  /** Newer Android wants to know what a running service is for: the phones, and for a moment a picture of the screen. */
  private void front(boolean picture) { if (Build.VERSION.SDK_INT < 29) startForeground(1, note); else startForeground(1, note, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE | (picture ? android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION : 0)); }
  static void picture(boolean on) { PhoneService s = me; if (s != null && Build.VERSION.SDK_INT >= 29) try { s.front(on); } catch (RuntimeException e) { android.util.Log.i("PhoneService", "picture: " + e); } }
  @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  @Override public void onCreate() {
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("phone", "Phone control", NotificationManager.IMPORTANCE_MIN));
      b = new Notification.Builder(this, "phone");
    } else b = new Notification.Builder(this);
    me = this; note = b.setSmallIcon(R.drawable.icon).setContentTitle("Phone control is ready").build(); try { front(false); } catch (RuntimeException e) { /* Android trips over itself while the app is being replaced */ new Handler().postDelayed(() -> { try { front(false); } catch (RuntimeException x) { stopSelf(); } }, 1500); }
    registerReceiver(off, new IntentFilter(Intent.ACTION_SCREEN_OFF)); Night.mend(this); Dim.apply(this); Tune.apply(this); Tube.start(this); new Handler().postDelayed(() -> Hand.soon(this), 6000); Diary.get(this).start(); new Thread(() -> Bravia.renew(this)).start();
    new Thread(() -> {
      try {
        server = new ServerSocket(); server.setReuseAddress(true); server.bind(new InetSocketAddress(PORT)); Phones.show(this);
        while (true) { Socket s = server.accept(); pool.execute(() -> handle(s)); }
      } catch (IOException e) { /* closed in onDestroy */ }
    }).start();
  }
  /** Incognito lasts until the TV is switched off. */ private final BroadcastReceiver off = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { Hub h = Hub.get(c); if (h.on(Hub.PRIVATE)) h.set(Hub.PRIVATE, 0); } };
  @Override public void onDestroy() { try { unregisterReceiver(off); } catch (RuntimeException e) { /* never was */ } Phones.hide(this); try { if (server != null) server.close(); } catch (IOException e) { } pool.shutdownNow(); }
  private void handle(Socket s) {
    try (Socket x = s) {
      x.setSoTimeout(5000);
      InputStream in = new BufferedInputStream(x.getInputStream()); StringBuilder b = new StringBuilder(); int ch;
      while ((ch = in.read()) >= 0 && b.length() < 8000) { b.append((char) ch); if (ch == '\n' && b.toString().endsWith("\r\n\r\n")) break; }
      String[] line = b.toString().split("\r\n", 2)[0].split(" ");
      if (line.length < 2) return;
      android.net.Uri u = android.net.Uri.parse("http://tv" + line[1]);
      String key = u.getQueryParameter("k"), at = String.valueOf(u.getPath());
      if (at.equals("/hello") || at.equals("/join")) { // the only two things a stranger may ask. The extra header keeps web pages out.
        if (!b.toString().toLowerCase(java.util.Locale.ROOT).contains("\r\nx-dog:")) { send(x, "403 Forbidden", "text/plain", new byte[0]); return; }
        if (at.equals("/hello")) { send(x, "200 OK", "application/json", new JSONObject().put("app", "dogonloop").put("tv", Phones.name()).put("known", Phones.knows(this, key)).toString().getBytes("UTF-8")); return; }
        String k = line[0].equals("POST") ? Phones.join(this, arg(u, "name")) : ""; send(x, k.isEmpty() ? "403 Forbidden" : "200 OK", "text/plain", k.getBytes("UTF-8")); return;
      }
      if (!key(this).equals(key) && !Phones.knows(this, key)) { send(x, "403 Forbidden", "text/plain", "Scan the QR code on the TV".getBytes("UTF-8")); return; }
      String path = u.getPath();
      if ("/".equals(path)) send(x, "200 OK", "text/html; charset=utf-8", new String(Net.all(getAssets().open("phone.html")), "UTF-8").replace("{{k}}", key.replaceAll("[^A-Za-z0-9]", "")).getBytes("UTF-8")); // the remote for iPhones and everybody without the app
      else if ("/name".equals(path)) send(x, "200 OK", "application/json", new JSONObject().put("name", Phones.name()).toString().getBytes("UTF-8"));
      else if ("/icon.png".equals(path)) send(x, "200 OK", "image/png", Net.all(getAssets().open("phone-icon.png")));
      else if (path.startsWith("/font")) send(x, "200 OK", "font/ttf", Net.all(getAssets().open("fonts/outfit" + (path.endsWith("400") ? 400 : 500) + ".ttf")));
      else if ("/mirror".equals(path)) { Mirror.run(this, x, in); }
      else if ("/shot".equals(path)) { String[] why = {""}; byte[] j = Shot.take(this, why); if (j == null) send(x, "409 Conflict", "text/plain; charset=utf-8", why[0].getBytes("UTF-8")); else send(x, "200 OK", "image/jpeg", j); }
      else if ("/live".equals(path)) { Phones.hi(this, key); Live.run(this, x, in, key); }
      else if ("/dog-on-loop.apk".equals(path)) apk(x);
      else if (path.matches("/(icon|cover|thumb)")) { byte[] q = picture(path, u); if (q == null) send(x, "404 Not Found", "text/plain", new byte[0]); else send(x, "200 OK", "image/jpeg", q); }
      else if (path.matches("/(seen|apps|shop|walls|library|paper|inputs|shelves|more|find|title)") && !line[0].equals("POST")) send(x, "200 OK", "application/json; charset=utf-8", list(path, u).getBytes("UTF-8"));
      else if ("/seen.jpg".equals(path)) { Seen.Spot z = Seen.get(this).of(arg(u, "i")); if (z == null || !z.pic.exists()) send(x, "404 Not Found", "text/plain", new byte[0]); else send(x, "200 OK", "image/jpeg", Net.all(new FileInputStream(z.pic))); }
      else if ("/now".equals(path)) send(x, "200 OK", "application/json", Hub.get(this).state().toString().getBytes("UTF-8"));
      else if ("/listen".equals(path)) send(x, "200 OK", "application/json", Cast.listen(this).toString().getBytes("UTF-8"));
      else if ("/cinema".equals(path) && !line[0].equals("POST")) send(x, "200 OK", "application/json", Cinema.state().getBytes("UTF-8"));
      else if (path.matches("/(lead|ears)") && arg(u, "again").equals("1") && Scope.lost(key)) send(x, "410 Gone", "text/plain", "Another phone has the sound".getBytes("UTF-8"));
      else if ("/lead".equals(path)) { if (Lead.ready()) Lead.serve(this, x, in, key, arg(u, "v").equals("2")); else send(x, "404 Not Found", "text/plain", new byte[0]); }
      else if ("/ears".equals(path)) { if (!Hub.get(this).awake()) send(x, "410 Gone", "text/plain", "The TV is off".getBytes("UTF-8")); else if (Tap.allowed(this)) { if (arg(u, "v").equals("2")) Scope.feed(this, x, key); else if (arg(u, "q").equals("1")) Tap.stream(this, x); else Scope.stream(this, x, key); } else { Apps.start(this, new Intent(this, HomeActivity.class).putExtra("go", "ears")); send(x, "409 Conflict", "text/plain", "Press Allow on the TV".getBytes("UTF-8")); } }
      else if (path.startsWith("/file/")) file(x, b.toString(), line[0].equals("HEAD"));
      else if ("/state".equals(path)) {
        JSONArray groups = new JSONArray(), walls = new JSONArray(); JSONArray[] g = new JSONArray[Apps.GROUPS.length]; for (int i = 0; i < g.length; i++) g[i] = new JSONArray();
        for (Apps.App a : Apps.all(this)) g[Apps.group(a)].put(new JSONObject().put("label", a.label).put("pkg", a.pkg)); for (int i = 0; i < g.length; i++) if (g[i].length() > 0) groups.put(new JSONObject().put("name", Apps.GROUPS[i]).put("apps", g[i]));
        java.util.TreeSet<String> all = new java.util.TreeSet<>(); for (String w : getAssets().list("walls")) all.add(w.replaceAll("\\.\\w+$", "").replace('-', ' ')); for (String w : all) walls.put(w);
        send(x, "200 OK", "application/json", new JSONObject().put("groups", groups).put("walls", walls).put("paired", Bravia.paired(this)).toString().getBytes("UTF-8"));
      } else if ("/cmd".equals(path) && line[0].equals("POST")) {
        String q = u.getQueryParameter("q");
        send(x, "200 OK", "text/plain; charset=utf-8", Commands.run(this, q == null ? "" : q).getBytes("UTF-8"));
      } else if (line[0].equals("POST")) say(x, answer(path, u, b.toString(), in, x, key));
      else send(x, "404 Not Found", "text/plain", new byte[0]);
    } catch (Exception e) { /* phone went away */ }
  }
  private void say(Socket x, String s) throws IOException { send(x, "200 OK", "text/plain; charset=utf-8", s.getBytes("UTF-8")); }
  private String arg(android.net.Uri u, String n) { String s = u.getQueryParameter(n); return s == null ? "" : s; }
  private String answer(String path, android.net.Uri u, String head, InputStream in, Socket x, String key) throws Exception {
    switch (path) {
      case "/set": { Hub.Opt o = Hub.opt(arg(u, "o")); if (o == null) return "Unknown setting"; if (o == Hub.BEAT && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Turn this on once from the quick panel on the TV"; Hub.get(this).set(o, o.values[Math.max(0, Math.min(o.values.length - 1, Integer.parseInt(arg(u, "v"))))]); return "ok"; }
      case "/do": { String said = "ok"; for (String l : body(head, in).split("\n")) { int i = l.indexOf(' '); String s = l.isEmpty() ? "" : order(i < 0 ? l : l.substring(0, i), i < 0 ? "" : l.substring(i + 1)); if (!s.isEmpty()) said = s; } return said; } // presses from the page in the browser, in order
      case "/show": return upload(u, head, in, x);
      case "/loud": Scope.loud(Hub.get(this)); return "ok";
      case "/bright": Dim.set(Hub.get(this), Integer.parseInt(arg(u, "v"))); return "ok";
      case "/volume": Hub.get(this).setVolume(Integer.parseInt(arg(u, "v"))); return "ok"; case "/close": Hub.get(this).close(arg(u, "p")); return "Closed";
      case "/get": { Shop.Offer o = Shop.of(arg(u, "p")); return o != null && Shop.open(this, o.pkg) ? "The TV shows " + o.name + ". Choose Install there" : "This TV has no Play Store"; }
      case "/getwall": { Library.Entry e = Library.known(this, arg(u, "n")); if (e == null) e = Library.of(this, title(u)); if (e == null || Walls.me == null) return "Search for it once more"; java.util.concurrent.SynchronousQueue<String> q = new java.util.concurrent.SynchronousQueue<>(); Walls.me.get(e, !arg(u, "use").equals("0"), s -> new Thread(() -> { try { q.offer(s, 2, TimeUnit.SECONDS); } catch (InterruptedException z) { /* nobody waits */ } }).start()); String s = q.poll(13, TimeUnit.SECONDS); return s == null ? "It's on its way" : s; }
      case "/dropwall": return Walls.me == null ? "no" : Walls.me.drop(arg(u, "n"));
      case "/wall": return HomeActivity.wall(arg(u, "n")) ? "ok" : "That wallpaper isn't on the TV"; case "/input": { for (Inputs.Socket s : Inputs.all(this)) if (s.id.equals(arg(u, "id"))) return Inputs.go(this, s) ? "Switching to " + s.title() : "The TV didn't let me switch to " + s.title(); return "That input is gone"; }
      case "/watch": { Titles.Title t = title(u); if (t == null || t.where == null) return "Look at it again first"; for (Titles.Where w : t.where) if (w.app.equals(arg(u, "app"))) return Titles.me.open(w) ? w.here ? "Opening it in " + w.app : w.app + " isn't on the TV yet, so its store page is open there" : "Couldn't open " + w.app; return "That app doesn't have it"; }
      case "/trailer": { Titles.Title t = title(u); if (t == null) return "No trailer found"; return Apps.link(this, t.trailer.isEmpty() ? "https://www.youtube.com/results?search_query=" + android.net.Uri.encode(t.name + " " + t.year + " trailer") : "https://www.youtube.com/watch?v=" + t.trailer) ? "The trailer is on the TV" : "YouTube isn't on the TV"; }
      case "/keep": { Titles.Title t = title(u); if (t == null) return "Look at it again first"; Hub.get(this).ui.post(() -> { Titles.me.keep(t); Hub.get(this).changed.run(); }); return "ok"; }
      case "/goon": { Seen.Spot s = Seen.get(this).of(arg(u, "i")); if (s == null) return "That one is gone"; java.util.concurrent.FutureTask<String> t = new java.util.concurrent.FutureTask<>(() -> Seen.go(this, s)); Hub.get(this).ui.post(t); String a = t.get(6, TimeUnit.SECONDS); return a.equals("ok") ? "It goes on, on the TV" : a; }
      case "/unseen": { Seen.Spot s = Seen.get(this).of(arg(u, "i")); if (s != null) Hub.get(this).ui.post(() -> { Seen.get(this).drop(s); Hub.get(this).changed.run(); }); return "ok"; }
      case "/tube": { if (!arg(u, "code").isEmpty()) return Tube.code(this, arg(u, "code")); if (arg(u, "off").equals("1")) { Hub.get(this).ui.post(() -> Tube.forget(this)); return "ok"; } java.util.concurrent.SynchronousQueue<String> q = new java.util.concurrent.SynchronousQueue<>(); Hub.get(this).ui.post(() -> Tube.connect(this, s -> new Thread(() -> { try { q.offer(s, 2, TimeUnit.SECONDS); } catch (InterruptedException z) { /* nobody waits */ } }).start())); String s = q.poll(28, TimeUnit.SECONDS); return s == null ? "code" : s; }
      case "/key": return key(arg(u, "n")); case "/cast": return Cast.go(this, arg(u, "u")); case "/open": return Apps.open(this, arg(u, "p")) ? "Opening it on the TV" : "Couldn't open that app";
      case "/text": return !Bravia.paired(this) && !Hand.ready() ? "Unlock the full remote first" : Bravia.type(this, arg(u, "v")) || Hand.type(this, arg(u, "v")) ? "Sent. Press OK on the TV" : "Open a text box on the TV first. Some apps don't accept typing from a phone";
      case "/play": { Cinema.Job j = Cinema.Job.from(new JSONObject(body(head, in))); j.key = key; return Cinema.play(this, j); } case "/cinema": return Cinema.tell(arg(u, "c"), arg(u, "v"));
      case "/pair": Bravia.pair(this, null); return Bravia.paired(this) ? "Your remote is ready" : "Look at your TV for the PIN"; case "/pin": return Bravia.pair(this, arg(u, "v").replaceAll("\\D", "")) ? "Your remote is ready" : "That PIN didn't work. Ask for a new one";
      case "/back": return Leave.back(this); case "/hand": return Hand.unlock(this, arg(u, "keep").equals("1"));
      case "/tvsound": ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).adjustStreamVolume(3, arg(u, "on").equals("1") ? android.media.AudioManager.ADJUST_UNMUTE : android.media.AudioManager.ADJUST_MUTE, 0); return "ok";
      case "/album": return Gallery.begin(this, arg(u, "s"), Integer.parseInt(arg(u, "n")), Integer.parseInt(arg(u, "at")), arg(u, "t"), key); case "/photo": { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *(\\d{1,9})").matcher(head); if (!m.find()) return "gone"; x.setSoTimeout(15_000); return Gallery.photo(this, arg(u, "s"), Integer.parseInt(arg(u, "i")), arg(u, "v").equals("1"), arg(u, "r"), in, Long.parseLong(m.group(1))); } case "/diary": try { String b = body(head, in); return b.length() > 2 ? Diary.get(this).back(b) : Diary.get(this).after(Long.parseLong(arg(u, "after"))); } catch (Exception e) { return "no"; } case "/me": return picture(head, in); case "/day": return Day.put(this, body(head, in)); case "/note": { JSONObject n = new JSONObject(body(head, in)); return Note.show(this, n.optString("app"), n.optString("from"), n.optString("text")); } case "/wifi": { JSONObject n = new JSONObject(body(head, in)); if (n.has("name")) { String r = Guest.keep(Hub.get(this), n.getString("name"), n.optString("pass")); if (!r.equals("ok")) return r; Hub.get(this).ui.post(Hub.get(this).changed); } if (n.optBoolean("show")) return Apps.start(this, new Intent(this, HomeActivity.class).putExtra("go", "guest")) ? "ok" : "The TV couldn't show it"; return "ok"; } case "/mywall": { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *(\\d{1,8})").matcher(head); if (!m.find()) return "no"; byte[] b = new byte[Math.min(9_000_000, Integer.parseInt(m.group(1)))]; int n = 0, k; x.setSoTimeout(15_000); while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; return n < b.length ? "The transfer stopped early" : Walls.me == null ? "Open the home screen first" : Walls.me.take(b, arg(u, "now").equals("1")); } case "/mywallgone": return Walls.me == null ? "no" : Walls.me.drop(arg(u, "n")); case "/subtitles": return Cinema.file(arg(u, "n"), body(head, in)); case "/upload": return upload(u, head, in, x); default: return "Unknown request";
    }
  }
  private String typedWas = ""; private long typedAt;
  /** The phone sends everything that is in its field, again with every letter. Only what is new is typed. */
  private boolean typed(String v) { long t = SystemClock.elapsedRealtime(); String was = t - typedAt > 60_000 ? "" : typedWas; typedAt = t; int k = 0; while (k < was.length() && k < v.length() && was.charAt(k) == v.charAt(k)) k++; for (int i = k; i < was.length(); i++) if (!Hand.press(this, "Del")) return false; typedWas = v; return k == v.length() ? Hand.ready() : Hand.type(this, v.substring(k)); }
  /** Switches the picture on. Sony's own button if the remote is unlocked, and Android's way in any case. */
  @SuppressWarnings("deprecation") void wake() { PowerManager.WakeLock w = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "dog:on"); w.acquire(4000); new Thread(() -> Bravia.press(this, "On")).start(); }
  /** A short order that came over the live line. */
  String order(String what, String v) {
    try { switch (what) { case "key": return key(v); case "on": wake(); return "ok"; case "vol": Hub.get(this).setVolume(Integer.parseInt(v)); return "ok"; case "bright": Dim.set(Hub.get(this), Integer.parseInt(v)); return "ok"; case "skip": return Cinema.showing() ? Cinema.tell("skip", "") : key("OK"); case "ring": Hub.get(this).ui.post(() -> ring(v)); return "ok"; case "night": Hub.get(this).ui.post(() -> { if (v.equals("off")) Night.stop(this); else Night.start(this, v.equals("film") ? Night.FILM : Math.max(1, Math.min(600, Integer.parseInt(v)))); }); return "ok"; case "mute": Hub.get(this).mute(v.equals("1")); return "ok"; case "soon": if (v.length() > 2 && v.length() < 120) Show.of(this, v.substring(2).trim(), v.charAt(0) == '1', () -> { }); return "ok"; case "film": { int i = v.indexOf(' '); return Cinema.tell(i < 0 ? v : v.substring(0, i), i < 0 ? "" : v.substring(i + 1)); } case "album": return Gallery.order(v); case "text": return HomeActivity.type(v) || Bravia.type(this, v) || typed(v) ? "ok" : "Open a text box on the TV first"; case "music": Hub.get(this).ui.post(() -> { Hub h = Hub.get(this); if (v.startsWith("seek ")) h.seek(Long.parseLong(v.substring(5))); else if (v.startsWith("by ")) { Music m = h.song; if (m != null) h.seek(h.position(m) + Long.parseLong(v.substring(3))); } else if (v.equals("toggle")) h.toggle(); else h.skip(v.equals("next") ? 1 : -1); }); return "ok"; default: return "ok"; } } catch (Exception e) { return ""; }
  }
  /** A phone rings, and its owner wants the TV to wait. It goes on when somebody presses play. */
  private void ring(String who) { Hub h = Hub.get(this); boolean did = false; if (Cinema.showing()) { if (Cinema.plays()) { Cinema.tell("pause", ""); did = true; } } else { String f = HomeActivity.showing ? null : Hub.front; if (MusicListener.pause(f)) did = true; } if (did) { String s = "Paused. " + (who.isEmpty() ? "A phone" : who.length() > 30 ? who.substring(0, 30) : who) + " is ringing"; if (HomeActivity.showing) HomeActivity.note(s); else android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); h.changed.run(); } }
  private Titles.Title title(android.net.Uri u) { return Titles.me == null ? null : Titles.me.known(arg(u, "type"), arg(u, "id")); }
  private static JSONArray few(java.util.List<Titles.Title> l, int max) throws JSONException { JSONArray a = new JSONArray(); for (int i = 0; i < Math.min(max, l.size()); i++) { Titles.Title t = l.get(i); a.put(new JSONObject().put("id", t.id).put("type", t.type).put("name", t.name).put("poster", t.poster).put("year", t.year).put("rating", t.rating).put("soon", t.soon).put("genres", t.genres).put("back", t.back).put("logo", t.logo)); } return a; }
  /** Lists for the phone app. */
  private String list(String path, android.net.Uri u) throws Exception {
    JSONArray a = new JSONArray(); Titles q = Titles.me; switch (path) {
      case "/apps": for (Apps.App x : Apps.all(this)) a.put(new JSONObject().put("label", x.label).put("pkg", x.pkg).put("group", Apps.GROUPS[Apps.group(x)])); return a.toString();
      case "/walls": if (Walls.me != null) for (Walls.Item i : Walls.me.all) a.put(new JSONObject().put("n", i.name).put("t", i.title).put("s", Walls.set(i.set))); return a.toString();
      case "/seen": return Seen.get(this).json().toString(); case "/shop": return Shop.json(this).toString();
      case "/library": if (Walls.me != null) { Walls w = Walls.me; JSONArray here = papers(Library.here(w), w); for (Walls.Item i : new java.util.ArrayList<>(w.all)) if (i.set == 6) here.put(new JSONObject().put("n", i.name).put("t", "My photo").put("have", true)); a.put(new JSONObject().put("name", "On this TV").put("list", here)); for (int s : Library.ORDER) a.put(new JSONObject().put("name", Library.name(s)).put("list", papers(Library.shelf(this, w, s), w))); } return a.toString();
      case "/paper": return Walls.me == null ? "[]" : papers(Library.search(arg(u, "q")), Walls.me).toString();
      case "/inputs": for (Inputs.Socket s : Inputs.all(this)) a.put(new JSONObject().put("id", s.id).put("name", s.name).put("title", s.title()).put("ready", s.ready).put("hdmi", s.icon == Icons.HDMI)); return a.toString();
      case "/shelves": if (q != null) { q.refresh(); if (!q.mine.list.isEmpty()) a.put(new JSONObject().put("name", q.mine.name).put("s", -1).put("list", few(q.mine.list, 10))); int k = 0; for (Titles.Shelf s : q.shelves) { if (!s.list.isEmpty()) a.put(new JSONObject().put("name", s.name).put("s", k).put("list", few(s.list, 10))); k++; } } return a.toString();
      case "/more": { if (q == null) return "[]"; int k = Integer.parseInt(arg(u, "s")), from = Math.max(0, Integer.parseInt(arg(u, "from"))); return few(q.part(k < 0 ? q.mine : q.shelves.get(k), from, 10), 10).toString(); }
      case "/find": { if (q == null || arg(u, "q").trim().isEmpty()) return "[]"; java.util.concurrent.SynchronousQueue<java.util.List<Titles.Title>> w = new java.util.concurrent.SynchronousQueue<>(); q.search(arg(u, "q").trim(), l -> new Thread(() -> { try { w.offer(l, 2, TimeUnit.SECONDS); } catch (InterruptedException e) { /* nobody waits */ } }).start()); java.util.List<Titles.Title> l = w.poll(16, TimeUnit.SECONDS); return few(l == null ? new java.util.ArrayList<>() : l, 40).toString(); }
      default: { Titles.Title t = title(u); if (t == null) return "{}"; q.ask(t); for (int i = 0; i < 90 && t.where == null; i++) Thread.sleep(100); JSONObject o = t.json().put("facts", t.facts()).put("kept", q.kept(t)); if (t.where != null) for (Titles.Where w : t.where) a.put(new JSONObject().put("app", w.app).put("how", w.how).put("here", w.here)); return o.put("where", a).toString(); }
    }
  }
  /** Small pictures come from the TV when it has them, otherwise from where the large ones are. */
  private static JSONArray papers(java.util.List<Library.Entry> l, Walls w) throws JSONException { JSONArray a = new JSONArray(); for (Library.Entry e : l) { JSONObject o = new JSONObject().put("n", e.id).put("t", e.title); if (w.has(e.id)) o.put("have", true); else if (w.busy(e.id)) o.put("busy", true); if (e.item == null && e.small != null && e.small.startsWith("https:")) o.put("p", e.small); a.put(o); } return a; }
  private byte[] picture(String path, android.net.Uri u) throws IOException {
    if (path.equals("/thumb")) { String n = arg(u, "n"); if (n.matches("w-(m-[a-z0-9-]{2,40}|[a-z0-9]{4,16})")) try (InputStream i = new FileInputStream(new File(getFilesDir(), "web/" + n + ".s.jpg"))) { return Net.all(i); } if (n.matches("p\\d{10,16}")) try (InputStream i = new FileInputStream(new File(getFilesDir(), "mine/" + n + ".s.jpg"))) { return Net.all(i); } if (!n.matches("[a-z0-9-]{1,60}")) return null; File far = new File(getExternalFilesDir(null), "walls/" + n + ".s.jpg"); try (InputStream i = far.exists() ? new FileInputStream(far) : getAssets().open("thumbs/" + n + ".webp")) { return Net.all(i); } }
    android.graphics.Bitmap b = path.equals("/cover") ? Hub.get(this).cover : Hub.arts.get(arg(u, "p")); if (b == null) return null; if (b.getWidth() > 640) b = android.graphics.Bitmap.createScaledBitmap(b, 640, 640 * b.getHeight() / b.getWidth(), true); ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, o); return o.toByteArray();
  }
  /** The phone app itself, so a phone can get it from the TV. */
  private void apk(Socket s) throws IOException { byte[] b = Net.all(getAssets().open("phone.apk")); OutputStream o = s.getOutputStream(); o.write(("HTTP/1.1 200 OK\r\nContent-Type: application/vnd.android.package-archive\r\nContent-Disposition: attachment; filename=\"dog-on-loop.apk\"\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.write(b); o.flush(); }
  /** Sony's remote works everywhere. Until it is unlocked, the parts Android allows still work. */
  private String key(String n) {
    if (n.equals("Hold")) return HomeActivity.hold() || Hand.hold(this) ? "ok" : key("OK"); int own = n.equals("Up") ? 19 : n.equals("Down") ? 20 : n.equals("Left") ? 21 : n.equals("Right") ? 22 : n.equals("OK") ? 23 : n.equals("Back") ? 4 : 0; if (own > 0 && HomeActivity.press(own)) return "ok"; // quickest way while our own screen is in front
    if (Bravia.press(this, n) || !n.equals("Home") && Hand.press(this, n)) return "ok"; Hand.soon(this); android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE); Music s = Music.now(this);
    switch (n) {
      case "VolUp": m.adjustStreamVolume(3, 1, 1); return "ok"; case "VolDown": m.adjustStreamVolume(3, -1, 1); return "ok"; case "Mute": m.adjustStreamVolume(3, android.media.AudioManager.ADJUST_TOGGLE_MUTE, 1); return "ok"; case "Home": Apps.start(this, Leave.gone(this) ? new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME) : new Intent(this, HomeActivity.class)); return "ok";
      case "Next": if (s != null) { s.player.getTransportControls().skipToNext(); return "ok"; } break; case "Prev": if (s != null) { s.player.getTransportControls().skipToPrevious(); return "ok"; } break;
    }
    int k = n.equals("Up") ? 19 : n.equals("Down") ? 20 : n.equals("Left") ? 21 : n.equals("Right") ? 22 : n.equals("OK") ? 23 : n.equals("Back") ? 4 : 0;
    if (k > 0 && HomeActivity.press(k)) return "ok";
    return Bravia.paired(this) ? "The TV didn't accept that button" : Hand.need(this);
  }
  private static String body(String head, InputStream in) throws IOException {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *(\\d{1,6})\r\n").matcher(head); if (!m.find()) throw new IOException("no size"); byte[] b = new byte[Integer.parseInt(m.group(1))]; int n = 0, k; while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; return new String(b, 0, n, "UTF-8");
  }
  /** The owner's picture, for the home screen. */
  private String picture(String head, InputStream in) throws IOException { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *(\\d{1,7})").matcher(head); if (!m.find()) return "no"; byte[] b = new byte[Integer.parseInt(m.group(1))]; int n = 0, k; while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; File f = Me.picture(this); if (n < 200) f.delete(); else { File t = new File(f.getPath() + ".new"); try (OutputStream o = new FileOutputStream(t)) { o.write(b, 0, n); } t.renameTo(f); } Me.fresh(); Hub.get(this).ui.post(Hub.get(this).changed); return "ok"; }
  private File shared() { return new File(getCacheDir(), "shared"); }
  private String upload(android.net.Uri u, String head, InputStream in, Socket x) throws Exception {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *(\\d+)").matcher(head); if (!m.find()) return "The phone didn't say how big the file is"; long n = Long.parseLong(m.group(1)); if (n > getCacheDir().getUsableSpace() - 700_000_000L) return "That file is too big for the TV's free space";
    x.setSoTimeout(30_000); File f = shared(); String type = arg(u, "t"); try (OutputStream o = new FileOutputStream(f)) { byte[] b = new byte[65536]; int k; long got = 0; while (got < n && (k = in.read(b, 0, (int) Math.min(b.length, n - got))) > 0) { o.write(b, 0, k); got += k; } if (got < n) return "The transfer stopped early"; }
    if (type.startsWith("image/")) return Apps.start(this, new Intent(this, HomeActivity.class).putExtra("photo", f.getPath())) ? "Showing your photo" : "Couldn't show the photo";
    getSharedPreferences("p1", 0).edit().putString("sharedType", type.isEmpty() ? "video/mp4" : type).apply(); return Cast.play(this, "http://127.0.0.1:" + PORT + "/file/" + android.net.Uri.encode(arg(u, "n")) + "?k=" + key(this), "Playing it on the TV");
  }
  /** Lets the video player on this TV jump around in the file the phone sent. */
  private void file(Socket s, String head, boolean only) throws IOException {
    File f = shared(); long len = f.length(), from = 0, to = len - 1; java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\nrange: *bytes=(\\d+)-(\\d*)").matcher(head); boolean part = m.find(); if (part) { from = Math.min(len, Long.parseLong(m.group(1))); if (!m.group(2).isEmpty()) to = Math.min(to, Long.parseLong(m.group(2))); }
    s.setSoTimeout(0); OutputStream o = s.getOutputStream(); o.write(("HTTP/1.1 " + (part ? "206 Partial Content" : "200 OK") + "\r\nContent-Type: " + getSharedPreferences("p1", 0).getString("sharedType", "video/mp4") + "\r\nAccept-Ranges: bytes\r\nContent-Length: " + (to - from + 1) + (part ? "\r\nContent-Range: bytes " + from + "-" + to + "/" + len : "") + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); if (only) { o.flush(); return; }
    try (RandomAccessFile q = new RandomAccessFile(f, "r")) { q.seek(from); byte[] b = new byte[65536]; long left = to - from + 1; int k; while (left > 0 && (k = q.read(b, 0, (int) Math.min(b.length, left))) > 0) { o.write(b, 0, k); left -= k; } } o.flush();
  }
  private static void send(Socket s, String status, String type, byte[] body) throws IOException {
    OutputStream o = s.getOutputStream();
    o.write(("HTTP/1.1 " + status + "\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
      + "\r\nReferrer-Policy: no-referrer\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
    o.write(body); o.flush();
  }
}
