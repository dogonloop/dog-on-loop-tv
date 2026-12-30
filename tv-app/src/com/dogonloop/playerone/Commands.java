package com.dogonloop.playerone;
import android.content.*;
import android.net.Uri;
import java.util.Locale;
/** Fixed phrases typed or dictated on the phone. Returns the message shown back on the phone. */
final class Commands {
  static String run(Context c, String raw) {
    String s = raw.trim(), l = s.toLowerCase(Locale.ROOT).replaceAll("[.!?]+$", "");
    if (s.isEmpty()) return "Type or say something first";
    if (l.matches("https?://\\S+") || l.matches("[a-z0-9-]+(\\.[a-z0-9-]+)+(/\\S*)?")) return Cast.go(c, s);
    if (l.equals("toggle")) { Music m = Music.now(c); if (m == null) return Bravia.press(c, "Play") ? "Play" : "Nothing is playing"; MusicListener.mine(); MusicListener.interrupted = null; if (m.playing) m.player.getTransportControls().pause(); else Music.resume(m.player); return m.playing ? "Paused" : "Playing"; }
    if (l.matches("(?s)(say|message|type) .+")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("say", s.replaceFirst("(?s)^\\S+ ", ""))); return "It's on the TV"; }
    if (l.matches("demo|show off")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("show", 1).putExtra("now", true)); return "Watch the TV"; }
    if (l.matches("quick panel|quick|settings|focus|focus mode|rest|rest mode|black|black screen|discover|karaoke|year|my year|me|my profile|profile|wi-?fi|wi-?fi settings|original tv|updates?")) { String g = l.startsWith("wi") ? "wifi" : l.startsWith("orig") ? "leave" : l.startsWith("update") ? "update" : l.startsWith("sett") ? "quick" : l.contains("profile") ? "me" : l.contains("year") ? "year" : l.split(" ")[0]; Apps.start(c, new Intent(c, HomeActivity.class).putExtra("go", g)); return "It's on the TV"; }
    if (l.matches("close (everything|all|all apps)")) { for (String p : Hub.get(c).open()) Hub.get(c).close(p); return "Everything is closed"; }
    if (l.startsWith("close ")) { String n = l.substring(6).replace(" ", ""); for (Apps.App a : Apps.all(c)) if (a.label.toLowerCase(Locale.ROOT).replace(" ", "").contains(n)) { Hub.get(c).close(a.pkg); return a.label + " closed"; } return "That app isn't on the TV"; }
    if (l.matches("(switch to |open |go to )?(hdmi ?\\d|antenna|gaming pc|laptop|playstation|xbox|switch|set-top box)")) { Inputs.Socket x = Inputs.find(c, l.replaceFirst("^(switch to |open |go to )", "")); if (x != null) return Inputs.go(c, x) ? "Switching to " + x.title() : "The TV didn't let me switch to " + x.title(); }
    if (l.matches("(stop|cancel|end|clear) (the )?timer|timer (off|stop)")) { Hub.get(c).ui.post(() -> Hub.get(c).timer.stop()); return "Timer stopped"; } if (l.matches("(pause|continue|resume) (the )?timer")) { Hub.get(c).ui.post(() -> Hub.get(c).timer.pause()); return "Done"; }
    if (l.matches("(set |start )?(a |the )?(timer|countdown).*|.* (minutes?|hours?|seconds?) timer")) { long t = Timer.read(l); if (t == 0) t = 15 * 60_000; long ms = t; Hub.get(c).ui.post(() -> Hub.get(c).timer.start(ms)); if (HomeActivity.showing) Apps.start(c, new Intent(c, HomeActivity.class).putExtra("go", "focus")); return "Timer for " + Timer.name(ms); }
    if (l.matches("brightness( to)? \\d{1,3} ?%?|brightness (full|max)|brighter|darker|full brightness")) { Hub h = Hub.get(c); int now = Dim.bright(h), v = l.contains("full") || l.contains("max") ? 100 : l.equals("brighter") ? now + 15 : l.equals("darker") ? now - 15 : Integer.parseInt(l.replaceAll("\\D", "")); v = Math.max(Dim.LOW, Math.min(100, v)); Dim.set(h, v); return "Brightness " + v + " %"; }
    if (l.matches("incognito( mode)?( on| off)?")) { Hub h = Hub.get(c); boolean on = !l.endsWith("off") && (l.endsWith("on") || !h.on(Hub.PRIVATE)); h.set(Hub.PRIVATE, on ? 1 : 0); return on ? "Incognito is on" : "Incognito is off"; }
    if (l.matches("(stop|cancel) (the )?good night|stay awake")) { Hub.get(c).ui.post(() -> Night.stop(c)); return "Staying awake"; }
    if (l.matches("good ?night.*|sleep( timer| in)?.*")) { boolean film = l.matches(".*(film|video|episode|movie).*"); long t = film ? 0 : Timer.read(l); int m = film ? Night.FILM : t == 0 ? 30 : (int) Math.max(1, Math.min(600, t / 60_000)); Hub.get(c).ui.post(() -> Night.start(c, m)); return film ? "Good night. The TV switches off after this video" : "Good night. The TV switches off in " + Timer.name(m * 60_000L); }
    if (l.matches("skip( the)?( intro| recap| credits)?")) { if (Cinema.showing()) Cinema.tell("skip", ""); else if (!Bravia.press(c, "OK")) Hand.press(c, "OK"); return "Skipped"; }
    if (l.matches("night( look)?( on| off)?")) { Hub h = Hub.get(c); boolean on = l.endsWith("off") ? false : l.endsWith("on") || !h.on(Hub.NIGHT); h.set(Hub.NIGHT, on ? 1 : 0); return on ? "Night look is on" : "Night look is off"; }
    if (l.matches("inputs?|hdmi|sockets?")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("go", "inputs")); return "It's on the TV"; }
    if (l.equals("home") || l.equals("go home")) { home(c, null); return "Home"; }
    if (l.equals("intro") || l.equals("play intro")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("intro", 1)); return "Playing your opening"; }
    if (l.startsWith("wallpaper")) { home(c, l.substring(9).trim()); return "Changing wallpaper"; }
    if (l.equals("movie night")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("go", "movie")); return "Movie night"; }
    if (l.matches("(find|movie|watch|series) .+")) { Apps.start(c, new Intent(c, HomeActivity.class).putExtra("find", s.replaceFirst("^\\S+ ", ""))); return "Searching on the TV"; }
    if (l.matches("pause|play|resume|next|next song|previous|previous song")) { Music m = Music.now(c); if (m == null) return "Nothing is playing"; android.media.session.MediaController.TransportControls k = m.player.getTransportControls(); MusicListener.mine(); MusicListener.interrupted = null; if (l.equals("pause")) k.pause(); else if (l.startsWith("next")) k.skipToNext(); else if (l.startsWith("prev")) k.skipToPrevious(); else Music.resume(m.player); return "Done"; }
    if (l.startsWith("search ")) return search(c, s.substring(7).replaceFirst("(?i)^for ", ""));
    String name = l.replaceFirst("^(open|launch|start|play) ", "").replace(" ", "");
    for (Apps.App a : Apps.all(c))
      if (a.label.toLowerCase(Locale.ROOT).replace(" ", "").contains(name)) return Apps.open(c, a.pkg) ? "Opening " + a.label : "Couldn't open " + a.label;
    return l.startsWith("open ") ? "That app isn't on the TV" : search(c, s);
  }
  private static String search(Context c, String q) {
    return Apps.link(c, "https://www.youtube.com/results?search_query=" + Uri.encode(q)) ? "Searching YouTube for " + q : "Couldn't open YouTube";
  }
  private static void home(Context c, String wall) {
    Intent i = new Intent(c, HomeActivity.class); if (wall != null) i.putExtra("wall", wall); Apps.start(c, i);
  }
}
