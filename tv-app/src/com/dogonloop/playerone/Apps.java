package com.dogonloop.playerone;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import java.util.*;
final class Apps {
  static final class App { String pkg, label; ResolveInfo info; }
  private static final List<String> FIRST = Arrays.asList(
    "com.google.android.youtube.tv", "com.spotify.tv.android", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "in.startv.hotstar",
    "com.crunchyroll.crunchyroid", "com.sonyliv", "com.graymatrix.did", "com.apple.atve.androidtv.appletv", "com.google.android.youtube.tvmusic", "tv.twitch.android.app",
    "com.ionitech.airscreen", "com.phlox.tvwebbrowser", "org.videolan.vlc", "com.mxtech.videoplayer.television", "org.xbmc.kodi", "com.plexapp.android", "com.nousguide.android.rbtv");
  static final String[] GROUPS = {"Streaming", "Music", "Players, casting and web", "Games", "Tools"};
  /** Which group an app belongs to: known apps first, then what the app says about itself. */
  static int group(App a) {
    String p = a.pkg, l = a.label.toLowerCase(Locale.ROOT);
    if (p.matches(".*(youtube\\.tvmusic|spotify|google\\.android\\.music|gurbani|soundcloud|gaana|saavn|jiobeats|amazon\\.music|hungama|tunein|tidal|deezer|wynk).*") || l.equals("music")) return 1;
    if (p.matches(".*(youtube|netflix|amazonvideo|hotstar|crunchyroll|sonyliv|graymatrix|twitch|rbtv|ptc_|android\\.videos|plexapp|mxtech|aha|sunnxt|mubi|discovery).*")) return 0;
    if (p.matches(".*(tvwebbrowser|videolan|xbmc|airscreen|airplay|browser|opera).*") || l.matches("(album|video|screen mirroring|internet browser|.*cast.*)")) return 2;
    ApplicationInfo i = a.info.activityInfo.applicationInfo; if (p.contains("play.games") || (i.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return 3;
    if (android.os.Build.VERSION.SDK_INT >= 26) { if (i.category == ApplicationInfo.CATEGORY_GAME) return 3; if (i.category == ApplicationInfo.CATEGORY_VIDEO) return 0; if (i.category == ApplicationInfo.CATEGORY_AUDIO) return 1; } return 4;
  }
  static List<App> all(Context c) {
    PackageManager pm = c.getPackageManager(); Map<String, App> found = new LinkedHashMap<>();
    for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
      for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
        String p = r.activityInfo.packageName;
        if (p.equals(c.getPackageName()) || found.containsKey(p)) continue;
        if (cat.equals(Intent.CATEGORY_LAUNCHER) && (r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue; // Sony's hidden tools
        App a = new App(); a.pkg = p; a.info = r; a.label = String.valueOf(r.loadLabel(pm)); found.put(p, a);
      }
    List<App> out = new ArrayList<>(found.values());
    List<String> mine = Arrays.asList(c.getSharedPreferences("p1", 0).getString("order", "").split(",")); Collections.sort(out, (x, y) -> { int d = rank(mine, x.pkg) - rank(mine, y.pkg); return d != 0 ? d : x.label.compareToIgnoreCase(y.label); });
    return out;
  }
  /** Puts an app at the start of the row and remembers it. */
  static void first(Context c, String pkg) { SharedPreferences p = c.getSharedPreferences("p1", 0); List<String> l = new ArrayList<>(Arrays.asList(p.getString("order", "").split(","))); l.remove(pkg); l.remove(""); l.add(0, pkg); p.edit().putString("order", android.text.TextUtils.join(",", l)).apply(); }
  private static int rank(List<String> mine, String p) { int i = mine.indexOf(p); if (i >= 0) return i - 1000; i = FIRST.indexOf(p); return i < 0 ? 99 : i; }
  /** Apps that play their own sound as soon as they open, so the music makes room first. */
  static boolean plays(String pkg) { return pkg != null && !pkg.matches(".*(spotify|tvmusic).*") && (Home.FILMS.contains(pkg) || pkg.matches(".*(youtube|netflix|amazonvideo|hotstar|crunchyroll|sonyliv|graymatrix|twitch|rbtv|android\\.videos|plexapp|mxtech|xbmc|videolan|appletv|mubi|discovery).*")); }
  static boolean open(Context c, String pkg) {
    if (plays(pkg)) Music.makeRoom(c); PackageManager pm = c.getPackageManager(); Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
    if (i == null) i = pm.getLaunchIntentForPackage(pkg);
    return i != null && start(c, i);
  }
  static boolean start(Context c, Intent i) {
    try { HomeActivity.leaving = HomeActivity.showing; c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); String p = i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage(); if (!c.getPackageName().equals(p)) { Hub.front = p == null ? "?" : p; MusicListener.back(Hub.front); } else { if (Hub.front != null) Hub.under = Hub.front; Hub.front = null; } /* our own player or home screen covers it now */ if (!i.hasCategory(Intent.CATEGORY_HOME)) Hub.get(c).opened(p); Live.poke(); return true; } catch (Exception e) { HomeActivity.leaving = false; return false; }
  }
  static boolean link(Context c, String url) { return start(c, new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
}
