package com.dogonloop.playerone;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.graphics.*;
import android.opengl.GLES20;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
/** The wallpaper collection: which one is on, when the next one comes, and getting pictures ready away from the screen's own thread. */
final class Walls {
  static final class Item { String name, title; int set, mood, ring, tone, tone2; float clock = .5f; boolean cut, /** not in the app itself */ far, /** a film whose depth is known */ deep, /** it moves: there is a short film next to the picture */ clip; }
  private static final List<String> SETS = Arrays.asList("", "anime", "games", "calm", "potter", "marvel", "mine", "bollywood", "hollywood", "series", "web", "moving"), MOODS = Arrays.asList("mote", "ember", "snow", "rain", "petal");
  static volatile Walls me; static String set(int i) { return SETS.get(i); }
  final List<Item> all = new ArrayList<>(); /** Wallpapers can also be copied into this folder on the TV. */ private final File dir; private final Context c; private final Hub hub; private final Scene scene; private final ExecutorService work = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Walls"); t.setPriority(3); return t; });
  private final Map<String, Integer> accents = new ConcurrentHashMap<>(); private final Random rnd = new Random(); private final Deque<Item> past = new ArrayDeque<>();
  /** What the TV shows as its wallpaper, and what is on the screen this moment (a film's artwork or a photo can cover it). */
  Item now; private volatile boolean loading; private boolean first = true; private volatile Object onScreen; volatile int accent = 0xFFF2B45A, accent2 = 0xFFF2B45A, ring; long since;

  Walls(Context c, Hub h, Scene s) {
    me = this; this.c = c; hub = h; scene = s; clip = new Clip(c, s); Scene.astc = h.prefs.getBoolean("astc", true); dir = new File(c.getExternalFilesDir(null), "walls");
    names("wallsWanted", wanted); names("wallsGone", gone); try {
      inside.addAll(Arrays.asList(c.getAssets().list("walls"))); Set<String> files = new HashSet<>(inside); String[] own = dir.list(); if (own != null) files.addAll(Arrays.asList(own));
      try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("walls.txt"), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) { Item i = read(l); if (i == null) continue; if (here(files, i) && !gone.contains(i.name)) all.add(i); else coming.put(i.name, i); } } catch (IOException e) { /* use the plain list */ }
      try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("worlds.txt"), "UTF-8"))) { Map<String, Item> by = new HashMap<>(); for (Item i : all) by.put(i.name, i); for (Item i : coming.values()) by.put(i.name, i); for (String l; (l = r.readLine()) != null; ) { String[] x = l.trim().split("\\|"); Item i = x.length < 4 ? null : by.get(x[0]); if (i != null) world(i, x[1], x[2], x[3]); } } catch (IOException | IllegalArgumentException e) { /* then the colours come from the pictures */ }
      more();
      if (all.isEmpty()) { String[] f = files.toArray(new String[0]); Arrays.sort(f); for (String x : f) { Item i = new Item(); i.name = x.replaceAll("\\.\\w+$", ""); i.title = nice(i.name); i.set = 2; all.add(i); } }
    } catch (IOException e) { /* no wallpapers in this build */ }
    mine(); fetched(); String was = hub.prefs.getString("wallpaper", "").replaceAll("\\.\\w+$", ""); for (Item i : all) if (i.name.equals(was)) now = i; if (now == null && !all.isEmpty()) now = all.get(0); since = android.os.SystemClock.elapsedRealtime();
  }
  /** One line of the list: name | title | group | mood | place of the clock | clock behind the character | highlight | two colours. */
  private static Item read(String l) { String[] x = l.trim().split("\\|"); if (x.length < 6 || !x[0].matches("[a-z0-9-]{1,60}")) return null; Item i = new Item(); i.name = x[0]; i.title = x[1]; i.set = Math.max(1, SETS.indexOf(x[2])); i.mood = Math.max(0, MOODS.indexOf(x[3])); i.clock = x[4].equals("l") ? 0 : x[4].equals("r") ? 1 : .5f; i.cut = x[5].equals("1"); if (x.length > 8) world(i, x[6], x[7], x[8]); return i; }
  private static void world(Item i, String ring, String a, String b) { try { i.ring = Rings.at(ring); i.tone = Color.parseColor(a); i.tone2 = Color.parseColor(b); } catch (IllegalArgumentException e) { i.tone = i.tone2 = 0; } }
  /** Wallpapers that were added on GitHub after this app was made. They bring their small picture and their depth along. */
  private void more() {
    Set<String> known = new HashSet<>(); for (Item i : all) known.add(i.name); for (Item i : coming.values()) known.add(i.name); try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(dir, "more.txt")), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) { Item i = read(l); if (i == null || !known.add(i.name)) continue; i.far = true; if (!gone.contains(i.name) && new File(dir, i.name + ".s.jpg").exists() && (sharp(i) || light(i) != null)) all.add(i); else coming.put(i.name, i); } } catch (IOException e) { /* none yet */ }
  }
  // ---- what the owner chose from the library
  /** Live wallpapers that were chosen and are on their way or here, and ones from the app itself that were removed. */ private final Set<String> wanted = Collections.synchronizedSet(new LinkedHashSet<>()), gone = Collections.synchronizedSet(new LinkedHashSet<>()), busy = Collections.synchronizedSet(new HashSet<>()); private volatile String after = "";
  private void names(String key, Set<String> s) { for (String n : hub.prefs.getString(key, "").split(",")) if (!n.isEmpty()) s.add(n); } private void note(String key, Set<String> s) { synchronized (s) { hub.prefs.edit().putString(key, android.text.TextUtils.join(",", s)).apply(); } }
  private File web(String n) { File f = new File(c.getFilesDir(), "web"); f.mkdirs(); return new File(f, n); } private static boolean web(Item i) { return i.set > 6; }
  /** Every live wallpaper, here or not. */ List<Item> every() { List<Item> l = new ArrayList<>(); for (Item i : new ArrayList<>(all)) if (i.set < 6) l.add(i); synchronized (coming) { l.addAll(coming.values()); } return l; }
  boolean has(String id) { for (Item i : new ArrayList<>(all)) if (i.name.equals(id)) return true; return false; } boolean busy(String id) { return busy.contains(id) || !has(id) && wanted.contains(id); }
  private void fetched() { String[] f = web("").list(); if (f == null) return; List<File> l = new ArrayList<>(); for (String n : f) if (n.endsWith(".txt")) l.add(web(n)); Collections.sort(l, (a, b) -> Long.compare(a.lastModified(), b.lastModified())); for (File t : l) try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(t), "UTF-8"))) { String n = t.getName().substring(0, t.getName().length() - 4); String[] x = r.readLine().split("\\|", -1); if (web(n + ".w.jpg").exists()) { chosen(n, x[0], Math.max(7, Math.min(11, Integer.parseInt(x[1]))), x[2].equals("1")); Library.remember(n, x[0], Integer.parseInt(x[1])); } } catch (IOException | RuntimeException e) { /* that one is broken */ } }
  private Item chosen(String n, String title, int set, boolean deep) { Item i = new Item(); i.name = n; i.title = title; i.set = set; i.ring = Rings.SOFT; i.deep = deep; i.clip = web(n + ".mp4").exists(); all.add(i); return i; }
  private final Clip clip; /** Another app is in front, or something covers the wallpaper. */ void still() { clip.stop(); }
  interface Said { void on(String s); }
  /** Puts a wallpaper from the library on the TV, and on the screen if it should be used at once. The answer comes on the main thread, "ok" when it is here. */
  void get(Library.Entry e, boolean use, Said said) {
    if (has(e.id)) { hub.ui.post(() -> { for (Item i : all) if (use && i.name.equals(e.id)) { pick(i); break; } said.on("ok"); }); return; }
    if (e.item != null) { if (gone.remove(e.id)) note("wallsGone", gone); wanted.add(e.id); note("wallsWanted", wanted); if (use) after = e.id; Set<String> f = new HashSet<>(inside); String[] own = dir.list(); if (own != null) f.addAll(Arrays.asList(own)); if (here(f, e.item)) { hub.ui.post(() -> { join(e.item); said.on("ok"); }); return; } waits.put(e.id, said); Pack.now(); hub.ui.post(hub.changed); return; }
    int n = 0; for (Item i : new ArrayList<>(all)) if (web(i)) n++; if (n >= 200) { hub.ui.post(() -> said.on("200 pictures is the limit. Remove some first")); return; } if (e.big == null || !busy.add(e.id)) return; hub.ui.post(hub.changed);
    new Thread(() -> { String a = "ok"; boolean deep = false; try { if (c.getFilesDir().getUsableSpace() < 150_000_000L) throw new IOException("room"); Bitmap b = Library.fit(Library.bytes(e.big)); if (e.clip != null) film(e.clip, web(e.id + ".mp4")); deep = Library.same(b, e.sign); File w = web(e.id + ".w.jpg"), t = web(e.id + ".new"); try (OutputStream o = new FileOutputStream(web(e.id + ".s.jpg"))) { Bitmap.createScaledBitmap(b, 480, 270, true).compress(Bitmap.CompressFormat.JPEG, 88, o); } try (OutputStream o = new FileOutputStream(t)) { b.compress(Bitmap.CompressFormat.JPEG, 92, o); } if (!t.renameTo(w)) throw new IOException("room"); try (Writer o = new OutputStreamWriter(new FileOutputStream(web(e.id + ".txt")), "UTF-8")) { o.write(e.title.replace('|', ' ').replace('\n', ' ') + "|" + e.set + "|" + (deep ? 1 : 0) + "|" + e.from); } b.recycle(); }
      catch (Exception | OutOfMemoryError x) { android.util.Log.w("Walls", e.id + ": " + x); a = "room".equals(x.getMessage()) ? "The TV's memory is full" : "too small".equals(x.getMessage()) ? "That picture is too small for a TV" : Link.state != Link.ON ? "The TV isn't online right now" : "Couldn't get that picture. Try another one"; for (String s : new String[]{".w.jpg", ".s.jpg", ".new", ".txt", ".mp4"}) web(e.id + s).delete(); }
      String said1 = a; boolean d = deep; hub.ui.post(() -> { busy.remove(e.id); if (said1.equals("ok") && !has(e.id)) { Item i = chosen(e.id, e.title, e.set, d); if (use) pick(i); } hub.changed.run(); said.on(said1); }); }, "Library").start();
  }
  /** The short film of a moving wallpaper. It only counts when all of it has arrived. */
  private static void film(String[] from, File to) throws IOException { IOException why = null; for (String u : from) { File t = new File(to.getPath() + ".part"); try { java.net.HttpURLConnection x = Net.open(u); try (InputStream in = x.getInputStream(); OutputStream o = new FileOutputStream(t)) { byte[] b = new byte[1 << 16]; long all = x.getContentLength(), n = 0; for (int k; (k = in.read(b)) > 0; n += k) { if (n > 24_000_000) throw new IOException("too large"); o.write(b, 0, k); } if (all > 0 && n != all || n < 100_000) throw new IOException("cut off"); } finally { x.disconnect(); } if (t.renameTo(to)) return; } catch (IOException e) { why = e; } catch (Exception e) { why = new IOException(e); } t.delete(); } throw why == null ? new IOException("nowhere") : why; }
  private final Map<String, Said> waits = new ConcurrentHashMap<>();
  /** Main thread: one of the live ones has arrived. */
  private void join(Item i) { synchronized (coming) { coming.remove(i.name); } if (!all.contains(i)) all.add(i); else if (onScreen == i) again(); Said s = waits.remove(i.name); if (i.name.equals(after)) { after = ""; pick(i); } if (s != null) s.on("ok"); hub.changed.run(); }
  // ---- wallpapers that are not on the TV
  private final Map<String, Item> coming = new LinkedHashMap<>(); private final List<Item> here = Collections.synchronizedList(new ArrayList<>());
  /** How many are here, and how many there will be. */ int[] count() { int n = 0; synchronized (coming) { for (String s : coming.keySet()) if (wanted.contains(s)) n++; } return new int[]{all.size(), all.size() + n}; }
  /** Once a second. Only what somebody has chosen is fetched. */
  void second(boolean looking) {
    if (!loading) { Item x = shown(); boolean m = x != null && x.clip; clip.want(m ? x : null, m ? web(x.name + ".mp4") : null); }
    if (Pack.list(c, dir)) more(); if (Scene.known && Scene.astc != hub.prefs.getBoolean("astc", true)) hub.prefs.edit().putBoolean("astc", Scene.astc).apply();
    List<Item> want = new ArrayList<>(); synchronized (coming) { for (Item i : coming.values()) if (wanted.contains(i.name)) want.add(i); } if (Scene.known && !Scene.astc && !complete) { complete = true; for (Item i : all) if (!my(i) && light(i) == null) { want.add(i); complete = false; } } if (!want.isEmpty()) Pack.fetch(c, dir, want, here::add);
    Item s = shown(); if (want.isEmpty() && !looking && s != null && !my(s) && Scene.known && Scene.astc && !loading && android.os.SystemClock.elapsedRealtime() - since > 6000 && !sharp(s)) Pack.sharp(c, dir, s, () -> hub.ui.post(() -> sharper(s)));
    if (here.isEmpty()) return; List<Item> l; synchronized (here) { l = new ArrayList<>(here); here.clear(); } for (Item i : l) join(i);
  }
  /** Each wallpaper as an ordinary picture, which every TV can show, and for most graphics chips also as a file they read directly. */
  private final Set<String> inside = new HashSet<>(); private boolean complete; private static final String[] LIGHT = {".webp", ".w.jpg", ".jpg"};
  private static boolean here(Set<String> f, Item i) { if (Scene.astc && f.contains(i.name + ".astc")) return true; for (String x : LIGHT) if (f.contains(i.name + x)) return true; return false; }
  private boolean sharp(Item i) { return Scene.astc && (inside.contains(i.name + ".astc") || new File(dir, i.name + ".astc").exists()); }
  /** The ending of its ordinary picture, or null. */ private String light(Item i) { for (String x : LIGHT) if (inside.contains(i.name + x) || new File(dir, i.name + x).exists()) return x; return null; }
  /** The sharp version has come and takes the place of the light one, without anybody noticing. */
  private void sharper(Item i) { if (onScreen != i || loading || scene.busy()) return; work.execute(() -> { try { Scene.Wall w = load(i); w.same = true; if (onScreen == i && !loading) scene.wall(w); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Walls", "stays light: " + e); } }); }
  // ---- the owner's own photos
  private File own(String n) { File f = new File(c.getFilesDir(), "mine"); f.mkdirs(); return new File(f, n); } private static boolean my(Item i) { return i.set == 6; } /** Where the small picture is, for lists. */ String small(Item i) { if (web(i)) return "file:" + web(i.name + ".s.jpg").getPath() + "?1"; if (i.far && !new File(dir, i.name + ".s.jpg").exists()) return "https://cdn.jsdelivr.net/gh/dogonloop/dog-on-loop-walls@main/thumbs/" + i.name + ".jpg"; if (i.far) return "file:" + new File(dir, i.name + ".s.jpg").getPath() + "?1"; if (!my(i)) return "asset:thumbs/" + i.name + ".webp"; File f = own(i.name + ".s.jpg"); return "file:" + f.getPath() + "?" + f.lastModified(); }
  private void mine() { String[] f = own("").list(); if (f == null) return; Arrays.sort(f); for (String n : f) if (n.endsWith(".w.jpg")) add(n.substring(0, n.length() - 6)); } private Item add(String n) { Item i = new Item(); i.name = n; i.title = "My photo"; i.set = 6; i.ring = Rings.SOFT; all.add(i); return i; }
  /** A photo from the phone becomes a wallpaper. */
  String take(byte[] b, boolean now) { Bitmap x = BitmapFactory.decodeByteArray(b, 0, b.length); if (x == null) return "The TV can't read that photo"; int n = 0; for (Item i : all) if (my(i)) n++; if (n >= 300) return "300 photos is the limit. Remove some first"; String name = "p" + System.currentTimeMillis(); try { try (OutputStream o = new FileOutputStream(own(name + ".s.jpg"))) { Bitmap.createScaledBitmap(x, 480, 270, true).compress(Bitmap.CompressFormat.JPEG, 88, o); } try (OutputStream o = new FileOutputStream(own(name + ".w.jpg"))) { o.write(b); } } catch (IOException e) { return "The TV's memory is full"; } hub.ui.post(() -> { Item i = add(name); if (now) pick(i); hub.changed.run(); }); return "ok"; }
  String drop(String n) { for (Item i : all) if (my(i) && i.name.equals(n)) { hub.ui.post(() -> { all.remove(i); past.remove(i); own(n + ".w.jpg").delete(); own(n + ".s.jpg").delete(); if (now == i) { now = null; pick(another(0)); } hub.changed.run(); }); return "ok"; } for (Item i : new ArrayList<>(all)) if (!my(i) && i.name.equals(n)) { if (all.size() < 2) return "One wallpaper has to stay"; hub.ui.post(() -> remove(i)); return "ok"; } return "That one isn't on the TV"; }
  private void remove(Item i) { all.remove(i); past.remove(i); if (web(i)) for (String s : new String[]{".w.jpg", ".s.jpg", ".txt", ".mp4"}) web(i.name + s).delete(); if (web(i)) Library.forget(i.name); else { for (String s : new String[]{".astc", ".webp", ".w.jpg", ".jpg"}) new File(dir, i.name + s).delete(); if (wanted.remove(i.name)) note("wallsWanted", wanted); gone.add(i.name); note("wallsGone", gone); synchronized (coming) { coming.put(i.name, i); } } if (now == i) { now = null; pick(another(hub.val(Hub.SET))); } hub.changed.run(); }
  private static String nice(String n) { StringBuilder b = new StringBuilder(); for (String w : n.split("-")) b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' '); return b.toString().trim(); }
  List<Item> in(int set) { if (set == 0) return all; List<Item> l = new ArrayList<>(); for (Item i : all) if (i.set == set) l.add(i); return l.isEmpty() ? all : l; }
  void pick(Item i) { if (i == null) return; Live.poke(); if (now != null && now != i) { past.push(now); if (past.size() > 40) past.removeLast(); } now = i; since = android.os.SystemClock.elapsedRealtime(); hub.prefs.edit().putString("wallpaper", i.name).apply(); hub.won.seen("walls", i.name, "walls", 10); show(); }
  /** The next one by itself, when its time is up. */
  void next(int set) { Item i = another(set); if (i == null) return; if (now != null) { past.push(now); if (past.size() > 40) past.removeLast(); } if (set == 3) { since = android.os.SystemClock.elapsedRealtime(); show(i); return; } now = i; since = android.os.SystemClock.elapsedRealtime(); hub.prefs.edit().putString("wallpaper", i.name).apply(); show(); }
  /** A surprise from the chosen collection, never one of the last few. */
  Item another(int set) { List<Item> l = in(set), fresh = new ArrayList<>(l); fresh.remove(now); int n = 0; for (Item p : past) { if (n++ >= l.size() * 2 / 3) break; fresh.remove(p); } if (fresh.isEmpty()) fresh = l; return fresh.isEmpty() ? null : fresh.get(rnd.nextInt(fresh.size())); }
  void step(int by) { if (by < 0 && !past.isEmpty()) { Item i = past.pop(); now = null; pick(i); past.poll(); } else pick(another(hub.val(Hub.SET))); }
  boolean find(String words) { for (Item i : all) if (i.name.replace('-', ' ').contains(words) || i.title.toLowerCase(Locale.ROOT).contains(words)) { pick(i); return true; } return false; }
  void show() { show(now); }
  /** Puts a wallpaper on the screen without choosing it, for previews and the rest screen. */
  void show(Item i) { if (i == null || onScreen == i) return; onScreen = i; loading = true; work.execute(() -> { if (onScreen != i) return; try { if (first) { first = false; scene.wall(plain(thumb(i))); /* a soft preview, so the screen is never black */ } Scene.Wall w = load(i); int a = accent(i); if (onScreen == i) { accent = a; accent2 = i.tone2 == 0 ? a : i.tone2; ring = i.ring; scene.wall(w); hub.ui.post(hub.changed); } } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Walls", i.name + ": " + e); } finally { if (onScreen == i) loading = false; } }); }
  /** Artwork or a photo. Null leaves what is there. */
  void show(Object key, Bitmap b) { if (b == null || key.equals(onScreen)) return; onScreen = key; loading = false; work.execute(() -> { if (onScreen != key) return; Scene.Wall w = plain(b); int a = accentOf(b); if (onScreen == key) { accent = accent2 = a; ring = Rings.SOFT; scene.wall(w); hub.ui.post(hub.changed); } }); }
  boolean showing(Object key) { return key.equals(onScreen); } Item shown() { Object o = onScreen; return o instanceof Item ? (Item) o : null; }
  /** The graphics chip lost its pictures. */
  void again() { if (loading) return; /* it is on its way already */ Object o = onScreen; onScreen = null; if (o instanceof Item) show((Item) o); else show(); }

  private Scene.Wall load(Item i) throws IOException {
    if (my(i)) try (InputStream in = new FileInputStream(own(i.name + ".w.jpg"))) { Bitmap b = BitmapFactory.decodeStream(in); if (b == null) throw new IOException("no picture"); return plain(b); }
    if (web(i)) { Scene.Wall w; try (InputStream in = new FileInputStream(web(i.name + ".w.jpg"))) { Bitmap b = BitmapFactory.decodeStream(in); if (b == null) throw new IOException("no picture"); w = plain(b); } if (i.deep) deepen(w, i, "deep/" + i.name.substring(2) + ".webp"); return w; }
    Scene.Wall w = new Scene.Wall(); w.cut = i.cut; w.cx = i.clock; Bitmap small = thumb(i); Scene.Wall p; if (sharp(i)) p = astc(c, dir, i.name + ".astc"); else { Bitmap b = null; String x = light(i); File f = new File(dir, i.name + x); boolean mine = f.exists(); if (x != null) try (InputStream in = mine ? new FileInputStream(f) : c.getAssets().open("walls/" + i.name + x)) { b = BitmapFactory.decodeStream(in); } if (b == null && mine) { f.delete(); complete = false; hub.ui.post(() -> { wanted.add(i.name); synchronized (coming) { if (!coming.containsKey(i.name)) coming.put(i.name, i); } }); /* damaged: it comes again */ } p = plain(b == null ? small : b); }
    w.w = p.w; w.h = p.h; w.format = p.format; w.pix = p.pix; w.blur = blur(small);
    try (InputStream in = i.far ? new FileInputStream(new File(dir, i.name + ".d.jpg")) : c.getAssets().open("depth/" + i.name + ".webp")) { w.deep = BitmapFactory.decodeStream(in); int dw = w.deep.getWidth(), dh = w.deep.getHeight(); int[] px = new int[dw * dh]; w.deep.getPixels(px, 0, dw, 0, 0, dw, dh); w.mesh = new Mesh(px, dw, dh); w.life = Life.of(c, i.name, px, dw, dh); } catch (IOException | RuntimeException e) { w.deep = null; w.mesh = null; w.life = null; w.cut = false; }
    return w;
  }
  /** A film picture gets the same depth as the live ones. The clock stays in front of it. */
  private void deepen(Scene.Wall w, Item i, String file) { try (InputStream in = c.getAssets().open(file)) { w.deep = BitmapFactory.decodeStream(in); int dw = w.deep.getWidth(), dh = w.deep.getHeight(); int[] px = new int[dw * dh]; w.deep.getPixels(px, 0, dw, 0, 0, dw, dh); w.mesh = new Mesh(px, dw, dh); w.life = Life.of(c, i.name, px, dw, dh); } catch (IOException | RuntimeException e) { w.deep = null; w.mesh = null; w.life = null; } }
  /** A wallpaper just as the graphics chip wants it, from the TV's own folder or from the app. */
  static Scene.Wall astc(Context c, File dir, String file) throws IOException {
    Scene.Wall w = new Scene.Wall(); File own = new File(dir, file); try (AssetFileDescriptor f = own.exists() ? null : c.getAssets().openFd("walls/" + file); FileInputStream in = f == null ? new FileInputStream(own) : f.createInputStream()) {
      ByteBuffer b = ByteBuffer.allocateDirect((int) (f == null ? own.length() : f.getLength())).order(ByteOrder.nativeOrder()); java.nio.channels.FileChannel ch = in.getChannel(); while (b.hasRemaining() && ch.read(b) > 0) { /* fill it */ } b.position(0);
      int bx = b.get(4), by = b.get(5); w.w = b.get(7) & 255 | (b.get(8) & 255) << 8 | (b.get(9) & 255) << 16; w.h = b.get(10) & 255 | (b.get(11) & 255) << 8 | (b.get(12) & 255) << 16; w.format = bx == 4 ? 0x93B0 : bx == 5 ? 0x93B2 : bx == 6 && by == 5 ? 0x93B3 : bx == 6 ? 0x93B4 : 0x93B7; b.position(16); w.pix = b.slice().order(ByteOrder.nativeOrder());
    } return w;
  }
  private static Scene.Wall plain(Bitmap b) {
    Scene.Wall w = new Scene.Wall(); w.w = Math.min(1920, b.getWidth()); w.h = w.w * 9 / 16; Bitmap t = Bitmap.createBitmap(w.w, w.h, Bitmap.Config.RGB_565); float k = Math.max(w.w / (float) b.getWidth(), w.h / (float) b.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((w.w - b.getWidth() * k) / 2, (w.h - b.getHeight() * k) * .3f);
    new Canvas(t).drawBitmap(b, m, new Paint(Paint.DITHER_FLAG | Paint.FILTER_BITMAP_FLAG)); w.pix = ByteBuffer.allocateDirect(t.getByteCount()).order(ByteOrder.nativeOrder()); t.copyPixelsToBuffer(w.pix); w.pix.position(0); w.blur = blur(t); t.recycle(); return w;
  }
  Bitmap thumb(Item i) throws IOException { try (InputStream in = my(i) ? new FileInputStream(own(i.name + ".s.jpg")) : web(i) ? new FileInputStream(web(i.name + ".s.jpg")) : i.far ? new FileInputStream(new File(dir, i.name + ".s.jpg")) : c.getAssets().open("thumbs/" + i.name + ".webp")) { return BitmapFactory.decodeStream(in); } }
  private static Bitmap blur(Bitmap b) { Bitmap x = Bitmap.createScaledBitmap(b, 120, 68, true), y = Bitmap.createScaledBitmap(x, 30, 17, true), z = Bitmap.createScaledBitmap(y, 15, 9, true); Bitmap o = Bitmap.createScaledBitmap(y, 64, 36, true).copy(Bitmap.Config.ARGB_8888, true); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); p.setAlpha(130); new Canvas(o).drawBitmap(z, null, new Rect(0, 0, 64, 36), p); return o; }
  private int accent(Item i) { if (i.tone != 0) return i.tone; Integer a = accents.get(i.name); if (a == null) try { accents.put(i.name, a = accentOf(thumb(i))); } catch (IOException e) { a = 0xFFF2B45A; } return a; }
  /** The strongest colour in the picture, made bright enough to read on black. */
  static int accentOf(Bitmap b) {
    Bitmap s = Bitmap.createScaledBitmap(b, 48, 27, true); float[] hsv = new float[3], score = new float[24]; for (int y = 0; y < 27; y++) for (int x = 0; x < 48; x++) { Color.colorToHSV(s.getPixel(x, y), hsv); score[(int) (hsv[0] / 15) % 24] += hsv[1] * hsv[1] * hsv[2]; }
    int best = 0; for (int i = 1; i < 24; i++) if (score[i] > score[best]) best = i; return Color.HSVToColor(new float[]{best * 15 + 7.5f, .52f, .98f});
  }
}
