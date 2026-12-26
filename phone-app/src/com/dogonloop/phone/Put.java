package com.dogonloop.phone;
import static com.dogonloop.phone.Look.*;
import android.content.*;
import android.net.*;
import android.net.nsd.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
/** Puts Dog on Loop on a TV from this phone: tap once to start, once on the TV. The list fills by itself, and a TV that isn't open yet becomes ready the moment its switch is on. */
final class Put extends FrameLayout {
  private static final int START = 0, LIST = 1, WORK = 2, DONE = 3, FAIL = 4, PICK = 5; private static final String[] KINDS = {"_androidtvremote2._tcp.", "_googlecast._tcp."};
  private static final class Box { String host, name = ""; int port = Cable.PORT; volatile boolean ready; Box(String h) { host = h; } }
  private final Main m; private final LinearLayout body; private final ScrollView scroll; private final Handler h = new Handler(Looper.getMainLooper()); private final ExecutorService io = Executors.newCachedThreadPool(); private final Map<String, Box> found = new ConcurrentHashMap<>(); private final List<NsdManager.DiscoveryListener> ears = new ArrayList<>(); private final ArrayDeque<NsdServiceInfo> names = new ArrayDeque<>(); private boolean asking;
  private int state = -1; private volatile int round; private String drawn = "", why = ""; private Box chosen; private TextView head, small, count; private ProgressBar bar; private boolean guest, locked, save;
  Put(Main x) { super(x); m = x; setVisibility(GONE); setClickable(true); setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF2A1A66, 0xFF0D0A1C, 0xFF07060D})); scroll = new ScrollView(m); scroll.setFillViewport(true); body = column(m); body.setPadding(dp(24), dp(20), dp(24), dp(24)); scroll.addView(body); addView(scroll, new LayoutParams(-1, -1)); }
  boolean isOpen() { return getVisibility() == VISIBLE; } boolean waits() { return isOpen() && state == START; } boolean busy() { return state == WORK; }
  void space(int up, int down) { setPadding(0, up, 0, down); View e = body.findFocus(); if (e != null) scroll.postDelayed(() -> e.requestRectangleOnScreen(new android.graphics.Rect(0, -dp(40), e.getWidth(), e.getHeight() + dp(24))), 60); /* the keyboard must not cover what is being typed */ }
  /** This TV once more: it keeps everything, and only what is missing is done. */
  void again(String host, String name) { if (host == null) { open(false); return; } Box b = new Box(host); b.name = name; io.execute(() -> { b.ready = knock(host, b.port, 1500); h.post(() -> { open(false); if (b.ready) go(b); }); }); }
  /** A TV that shows nothing, or should be as it was before. */
  void rescue() { save = true; show(); list(); }
  void open(boolean first) { save = false; show(); if (first) start(); else list(); }
  private void show() { setVisibility(VISIBLE); setAlpha(0); animate().alpha(1).setDuration(220).start(); m.keys(null); }
  void close() { round++; quiet(); state = -1; m.p.edit().putBoolean("met", true).apply(); keep(false); animate().alpha(0).setDuration(180).withEndAction(() -> setVisibility(GONE)).start(); m.tv.look(); }
  void back() { if (state == WORK) m.toast("Still working. It only takes a moment", null, null); else if (state == LIST && !m.p.getBoolean("met", false)) start(); else if (state == FAIL || state == PICK) list(); else close(); }
  /** The app went to the background, or came back. */ void seen(boolean on) { if (state != LIST) return; if (on) look(); else { round++; quiet(); } }
  private void keep(boolean on) { if (on) m.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else m.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }

  // ---- the pages
  private void page(int s) { state = s; body.removeAllViews(); scroll.scrollTo(0, 0); body.setAlpha(0); body.setTranslationY(dp(14)); body.animate().alpha(1).translationY(0).setDuration(260).start(); }
  private void dog(int size) { ImageView i = new ImageView(m); i.setImageResource(R.drawable.icon_dog); i.setContentDescription("The dog of Dog on Loop"); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(size), dp(size)); l.gravity = Gravity.CENTER_HORIZONTAL; body.addView(i, l); }
  private TextView title(String s) { TextView t = text(m, s, 30, true, WHITE); t.setLetterSpacing(-.02f); body.addView(t, wide(12)); return t; }
  private TextView say(String s, int top) { TextView t = text(m, s, 16, false, 0xFFCFC8E6); body.addView(t, wide(top)); return t; }
  private void room() { body.addView(new Space(m), new LinearLayout.LayoutParams(-1, 0, 1)); }
  private void start() {
    round++; quiet(); page(START); room(); dog(210); title("Let's wake up your TV"); say("A new home screen with live wallpapers, lyrics and your phone as the remote. Your old one stays on the TV, and you can switch back at any time.", 12); room();
    body.addView(button(m, "Put it on my TV", true, this::list), wide(26)); body.addView(button(m, "It's already on my TV", false, this::close), wide(10));
  }
  private void list() { page(LIST); drawn = ""; draw(); look(); }
  private List<Box> boxes() { List<Box> l = new ArrayList<>(found.values()); Collections.sort(l, (a, b) -> a.ready != b.ready ? a.ready ? -1 : 1 : a.name.isEmpty() != b.name.isEmpty() ? a.name.isEmpty() ? 1 : -1 : (a.name + a.host).compareToIgnoreCase(b.name + b.host)); return l; }
  private void draw() {
    if (state != LIST) return; List<Box> l = boxes(); boolean none = m.tv.own() == null; StringBuilder now = new StringBuilder(none ? "w" : "x"); boolean ready = false; for (Box b : l) { now.append(b.host).append(b.port).append(b.name).append(b.ready); ready |= b.ready; } if (now.toString().equals(drawn)) return; boolean news = ready && !drawn.contains("true") && drawn.length() > 1; drawn = now.toString(); EditText was = body.findViewWithTag("address"); if (was != null && was.isFocused()) return; if (news) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    body.removeAllViews(); LinearLayout top = row(m); top.addView(icon(m, R.drawable.i_back, "Back", WHITE, 48, this::back)); body.addView(top); ((LinearLayout.LayoutParams) top.getLayoutParams()).leftMargin = -dp(12); title(none ? "This phone isn't on Wi-Fi" : l.isEmpty() ? "Looking for your TV" : ready ? "Tap your TV" : "I can see your TV"); say(none ? "Connect it to the same Wi-Fi as your TV. I go on by myself then." : l.isEmpty() ? "Switch it on. It has to be on the same Wi-Fi as this phone." : ready && save ? "It gets its own home screen back. Whether Dog on Loop stays on it is up to you." : ready ? "It gets Dog on Loop, and it becomes the home screen. That takes two to four minutes." : "It just doesn't let this phone in yet. That's one switch on the TV:", 10);
    if (none) { body.addView(button(m, "Open the Wi-Fi settings", true, m::wifi), wide(26)); return; }
    for (Box b : l) if (b.ready || !ready || !b.name.isEmpty()) {
      LinearLayout c = row(m); c.setPadding(dp(16), dp(16), dp(16), dp(16)); c.addView(icon(m, R.drawable.i_tv, "TV", b.ready ? DARK : WHITE, 40, null)); LinearLayout w = column(m); w.addView(one(text(m, b.name.isEmpty() ? "TV at " + b.host : b.name, 18, true, b.ready ? DARK : WHITE))); w.addView(text(m, b.ready ? save ? "Ready. Tap to choose" : "Ready. Tap to install" : "Waiting for the switch", 14, false, b.ready ? 0xFF4A3205 : 0xFFB3A9D4), wide(3)); c.addView(w, share(10)); if (!b.ready) { ProgressBar r = new ProgressBar(m); r.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFB3A9D4)); c.addView(r, box(24, 24)); }
      c.setBackground(tap(b.ready ? 0xFFF2B45A : 0x24FFFFFF, 20)); press(c, () -> { if (b.ready) pick(b); else m.toast("First the switch on the TV", null, null); }); body.addView(c, wide(l.indexOf(b) == 0 ? 22 : 10));
    }
    if (l.isEmpty()) { ProgressBar r = new ProgressBar(m); r.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFF2B45A)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(40), dp(40)); q.topMargin = dp(26); body.addView(r, q); }
    if (!ready) {
      if (l.isEmpty()) { TextView t = text(m, "Meanwhile, on the TV", 19, true, WHITE); body.addView(t, wide(30)); } String[] s = {"Open Settings, then About. On some TVs it's inside “Device preferences” or “System”.", "Go down to “Build” and press OK seven times.", "Go back, open “Developer options” and switch on “USB debugging”. If you see “Network debugging” or “ADB debugging”, switch that on too."};
      for (int i = 0; i < 3; i++) { LinearLayout c = row(m); c.setGravity(Gravity.TOP); c.setBaselineAligned(false); TextView n = text(m, String.valueOf(i + 1), 34, true, 0xFFF2B45A); c.addView(n, box(38, -2)); n.getLayoutParams().height = -2; TextView t = text(m, s[i], 16, false, WHITE); t.setPadding(0, dp(7), 0, 0); c.addView(t, share(0)); body.addView(c, wide(i == 0 ? 16 : 14)); } say("I notice it by myself as soon as it's on. Leave this page open.", 18);
    }
    body.addView(text(m, "Not in the list? Type its address. On the TV: Settings, Network, your Wi-Fi.", 14, false, 0xFFB3A9D4), wide(34)); LinearLayout r = row(m); EditText e = field(m, "192.168.1.20"); e.setTag("address"); e.setBackground(round(0x24FFFFFF, 14)); e.setPadding(dp(14), dp(12), dp(14), dp(12)); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO); e.setOnEditorActionListener((v, a, k) -> { typed(e.getText().toString()); return true; }); r.addView(e, share(0)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2); q.leftMargin = dp(10); r.addView(chip(m, "Use it", true, () -> typed(e.getText().toString())), q); body.addView(r, wide(10));
  }
  private void typed(String s) { java.util.regex.Matcher a = java.util.regex.Pattern.compile("(\\d{1,3}(?:\\.\\d{1,3}){3})(?::(\\d{2,5}))?").matcher(s.trim()); if (!a.matches()) { m.toast("That isn't an address", null, null); return; } m.keys(null); Box b = new Box(a.group(1)); if (a.group(2) != null) b.port = Integer.parseInt(a.group(2)); pick(b); }
  private void pick(Box b) { if (!save) { go(b); return; } round++; quiet(); page(PICK); LinearLayout top = row(m); top.addView(icon(m, R.drawable.i_back, "Back", WHITE, 48, this::back)); body.addView(top); ((LinearLayout.LayoutParams) top.getLayoutParams()).leftMargin = -dp(12); room(); dog(130); title(b.name.isEmpty() ? "TV at " + b.host : b.name); say("Its own home screen comes back in any case. Dog on Loop can wait in the TV's list of apps, or leave for good, with its settings.", 12); room(); body.addView(button(m, "Back to its own home screen", true, () -> undo(b, false)), wide(26)); body.addView(button(m, "And remove Dog on Loop", false, () -> undo(b, true)), wide(10)); }

  // ---- finding TVs: they say their name on the Wi-Fi by themselves, and a knock tells whether one is open
  private void look() {
    int r = ++round; quiet(); listen(); io.execute(() -> { for (int n = 0; r == round; n++) { if (n % 4 == 0) scan(r); else for (Box b : found.values()) b.ready = knock(b.host, b.port, 700); h.post(() -> { if (r == round) draw(); }); try { Thread.sleep(2000); } catch (InterruptedException e) { return; } } });
  }
  private boolean knock(String host, int port, int wait) { try (Socket s = new Socket()) { Network w = m.tv.wifi(); if (w != null) w.bindSocket(s); s.connect(new InetSocketAddress(host, port), wait); return true; } catch (IOException e) { return false; } }
  private void scan(int r) {
    String mine = m.tv.own(); if (mine == null) return; Set<String> me = new HashSet<>(); try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) for (InetAddress a : Collections.list(n.getInetAddresses())) me.add(a.getHostAddress()); } catch (SocketException | NullPointerException e) { me.add(mine); } String net = mine.substring(0, mine.lastIndexOf('.') + 1); ExecutorService many = Executors.newFixedThreadPool(48); Set<String> open = ConcurrentHashMap.newKeySet();
    for (int i = 1; i < 255; i++) { String a = net + i; if (!me.contains(a)) many.execute(() -> { if (r == round && knock(a, Cable.PORT, 450)) { open.add(a); found.computeIfAbsent(a, Box::new).ready = true; h.post(this::draw); } }); } many.shutdown(); try { many.awaitTermination(6, TimeUnit.SECONDS); } catch (InterruptedException e) { return; } if (r != round) return;
    for (Box b : found.values()) if (!open.contains(b.host)) { if (b.name.isEmpty()) found.remove(b.host); else b.ready = false; }
  }
  private void listen() {
    NsdManager n = (NsdManager) m.getSystemService(Context.NSD_SERVICE); if (n == null) return; for (String k : KINDS) {
      NsdManager.DiscoveryListener l = new NsdManager.DiscoveryListener() { public void onServiceFound(NsdServiceInfo s) { h.post(() -> { names.add(s); ask(n); }); } public void onServiceLost(NsdServiceInfo s) { } public void onDiscoveryStarted(String t) { } public void onDiscoveryStopped(String t) { } public void onStartDiscoveryFailed(String t, int e) { } public void onStopDiscoveryFailed(String t, int e) { } };
      try { n.discoverServices(k, NsdManager.PROTOCOL_DNS_SD, l); ears.add(l); } catch (RuntimeException e) { /* the knocking finds it too */ }
    }
  }
  /** Android answers only one of these questions at a time. */
  private void ask(NsdManager n) {
    if (asking || names.isEmpty()) return; asking = true; NsdServiceInfo s = names.poll();
    try { n.resolveService(s, new NsdManager.ResolveListener() {
      public void onServiceResolved(NsdServiceInfo i) { h.post(() -> { named(i); asking = false; ask(n); }); } public void onResolveFailed(NsdServiceInfo i, int e) { h.post(() -> { asking = false; ask(n); }); }
    }); } catch (RuntimeException e) { asking = false; }
  }
  private void named(NsdServiceInfo i) {
    if (!(i.getHost() instanceof Inet4Address)) return; String name = i.getServiceName(); if (i.getServiceType() != null && i.getServiceType().contains("googlecast")) { byte[] f = i.getAttributes().get("fn"), a = i.getAttributes().get("ca"); try { if (f == null || a != null && (Integer.parseInt(new String(a)) & 1) == 0) return; /* a speaker */ } catch (NumberFormatException e) { return; } name = new String(f, java.nio.charset.StandardCharsets.UTF_8); }
    Box b = found.computeIfAbsent(i.getHost().getHostAddress(), Box::new); if (b.name.isEmpty() || i.getServiceType() == null || !i.getServiceType().contains("googlecast")) b.name = name; draw();
  }
  private void quiet() { NsdManager n = (NsdManager) m.getSystemService(Context.NSD_SERVICE); for (NsdManager.DiscoveryListener l : ears) try { n.stopServiceDiscovery(l); } catch (RuntimeException e) { /* it had stopped */ } ears.clear(); names.clear(); }

  // ---- doing it
  private void undo(Box b, boolean away) {
    work(b); io.execute(() -> { String no; try (Cable c = cable(b)) { Install i = new Install(c, (w, p) -> step(w, "Leave this page open and the TV on.", p)); step("Hello, TV", "Leave this page open and the TV on.", -1); i.check(); i.undo(away); h.post(() -> { m.tv.resume(); page(DONE); keep(false); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); room(); dog(170); title("Your TV has its own home screen back"); say(away ? "Dog on Loop is gone from it." : "Dog on Loop waits in the TV's list of apps.", 12); room(); body.addView(button(m, "Done", true, this::close), wide(26)); }); return; } catch (Exception e) { no = why(e, b); } String n = no; h.post(() -> { m.tv.resume(); fail(n); }); });
  }
  private Cable cable(Box b) throws Exception { return Cable.open(m.getFilesDir(), b.host, b.port, m.tv.wifi(), () -> step("Look at your TV", "It asks “Allow debugging?”. Tick “Always allow”, then go to “Allow” (not “Cancel”) and press OK.", -1)); }
  private void work(Box b) {
    round++; quiet(); m.tv.pause(); /* it must not ask the TV anything in between */ chosen = b; page(WORK); keep(true); room(); dog(150); head = title("Knocking on the TV"); small = say("Leave this page open and the TV on.", 10); bar = new ProgressBar(m, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(100); bar.setIndeterminate(true); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFF2B45A)); bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFF2B45A)); body.addView(bar, wide(26)); count = say("", 6); room();
  }
  private void go(Box b) {
    work(b); io.execute(() -> {
      String no; Future<File> file = io.submit(this::fetch); try (Cable c = cable(b)) {
        Install i = new Install(c, (w, p) -> step(w, "Leave this page open and the TV on.", p)); step("Hello, TV", "Leave this page open and the TV on.", -1); i.check(); if (b.name.isEmpty()) b.name = i.name; File f; while (true) try { f = file.get(400, TimeUnit.MILLISECONDS); break; } catch (TimeoutException e) { step("Getting Dog on Loop", "Leave this page open and the TV on.", got); } catch (ExecutionException e) { throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
        i.run(f, Tv.phone()); guest = i.guest; String k = i.key; h.post(() -> { if (k != null) m.tv.given(b.host, k, b.name); m.tv.resume(); if (k == null) m.tv.typed(b.host); done(); }); return;
      } catch (Exception e) { no = why(e, b); } String n = no; file.cancel(true); h.post(() -> { m.tv.resume(); fail(n); });
    });
  }
  /** What went wrong, for the person. */
  private String why(Exception x, Box b) {
    if (x instanceof Install.Said) return x.getMessage(); if (x instanceof Cable.No) return "The TV didn't get a yes. Try again. When it asks, tick “Always allow” and then choose “Allow”, not “Cancel”."; if (x instanceof Cable.Code) return "This TV only opens with a code. Use a computer this time: tv.dogonloop.com shows how."; if (m.tv.own() == null) return "This phone lost its Wi-Fi. Connect it to the same Wi-Fi as your TV and try again.";
    if (x instanceof ConnectException || x instanceof SocketTimeoutException || x instanceof NoRouteToHostException) return "The TV doesn't answer at " + b.host + ". Check that it's on, on the same Wi-Fi, and that debugging is switched on."; android.util.Log.w("Put", x); return "The connection to the TV broke. Check the Wi-Fi and try again. If the TV looks odd, wait three minutes: it brings its own home screen back by itself.";
  }
  private void step(String a, String b, int p) { if (p <= 0) android.util.Log.i("Put", a); h.post(() -> { if (state != WORK) return; if (!a.contentEquals(head.getText())) { head.setText(a); head.announceForAccessibility(a); } small.setText(b); bar.setIndeterminate(p < 0); if (p >= 0) bar.setProgress(p); count.setText(p >= 0 ? p + " %" : ""); }); }
  private volatile int got;
  /** The newest version for the TV, checked against the number its makers wrote down for it. */
  private File fetch() throws Exception {
    got = 0; String place; try (InputStream i = m.getAssets().open("place.txt")) { place = Finder.text(i, 500).trim(); } JSONObject o; try { o = new JSONObject(new String(load(place + "version.json", null, 0), "UTF-8")); } catch (IOException | JSONException e) { throw new Install.Said("I can't reach the download. Check this phone's internet and try again. Nothing was changed on the TV."); }
    File f = new File(m.getCacheDir(), "tv-" + o.getInt("code") + ".apk"); String sum = o.getString("sha256"); if (f.exists() && sum.equals(sum(f))) return f; File[] old = m.getCacheDir().listFiles((d, n) -> n.startsWith("tv-") && n.endsWith(".apk")); if (old != null) for (File x : old) x.delete();
    try { load(place + o.getString("apk"), f, o.getLong("size")); } catch (IOException e) { f.delete(); throw new Install.Said("The download stopped. Check this phone's internet and try again. Nothing was changed on the TV."); } if (!sum.equals(sum(f))) { f.delete(); throw new Install.Said("The download was damaged, so I threw it away. Try again."); } return f;
  }
  private byte[] load(String url, File to, long size) throws IOException { HttpURLConnection x = (HttpURLConnection) new URL(url).openConnection(); x.setConnectTimeout(12_000); x.setReadTimeout(20_000); if (x.getResponseCode() != 200) throw new IOException("answer " + x.getResponseCode()); try (InputStream i = x.getInputStream(); OutputStream o = to == null ? new ByteArrayOutputStream() : new FileOutputStream(to)) { byte[] b = new byte[1 << 16]; long n = 0; for (int k; (k = i.read(b)) > 0; ) { o.write(b, 0, k); n += k; if (size > 0) got = (int) Math.min(100, n * 100 / size); if (to == null && n > 100_000) throw new IOException("too long"); } return to == null ? ((ByteArrayOutputStream) o).toByteArray() : null; } finally { x.disconnect(); } }
  private static String sum(File f) throws Exception { MessageDigest d = MessageDigest.getInstance("SHA-256"); try (InputStream i = new FileInputStream(f)) { byte[] b = new byte[1 << 16]; for (int n; (n = i.read(b)) > 0; ) d.update(b, 0, n); } StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString(); }

  private void done() {
    android.util.Log.i("Put", "DONE" + (guest ? " as a guest" : "")); page(DONE); keep(false); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); room(); dog(190); title(guest ? "It's on your TV" : "Your TV is awake"); say(guest ? "Dog on Loop runs, but this TV keeps its own screen on the Home button. You find Dog on Loop in the TV's list of apps." : "Now take the TV remote. The TV asks for your name, your city and your apps. This phone is already connected.", 12); room();
    body.addView(button(m, "Open the remote", true, () -> { close(); m.go(0); }), wide(26)); locked = false; TextView t = button(m, "Switch debugging off on the TV", false, () -> { if (locked) return; locked = true; ((TextView) body.findViewWithTag("lock")).setText("Switched off"); io.execute(() -> { try (Cable c = Cable.open(m.getFilesDir(), chosen.host, chosen.port, m.tv.wifi(), () -> { })) { new Install(c, null).lock(); } catch (Exception e) { h.post(() -> { locked = false; m.toast("That didn't work. You find the switch in the TV's Developer options", null, null); }); } }); }); t.setTag("lock"); body.addView(t, wide(10)); say("If you leave it on, the remote works in every app. Only devices you have allowed on the TV can use it.", 10);
  }
  private void fail(String s) {
    android.util.Log.i("Put", "FAIL " + s); keep(false); why = s; page(FAIL); room(); dog(130); title("That didn't work"); say(s, 12); room(); body.addView(button(m, "Try again", true, () -> { if (chosen != null && chosen.ready) pick(chosen); else list(); }), wide(26)); if (!save) body.addView(button(m, "Other ways to install", false, () -> { try { m.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://tv.dogonloop.com/docs/#install"))); } catch (ActivityNotFoundException e) { m.toast("tv.dogonloop.com", null, null); } }), wide(10));
  }
}
