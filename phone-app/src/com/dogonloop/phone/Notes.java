package com.dogonloop.phone;
import android.app.Notification;
import android.content.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;
import org.json.JSONObject;
/** New messages from the apps that were chosen, sent to the TV as one small line. Nothing else is read, and nothing is kept. */
public class Notes extends NotificationListenerService {
  static final String[][] APPS = {{"com.whatsapp", "WhatsApp"}, {"com.whatsapp.w4b", "WhatsApp Business"}, {"com.google.android.apps.messaging", "Messages"}, {"com.samsung.android.messaging", "Messages"}, {"com.android.messaging", "Messages"}, {"com.instagram.android", "Instagram"}, {"org.telegram.messenger", "Telegram"}, {"org.thoughtcrime.securesms", "Signal"}, {"com.discord", "Discord"}, {"com.snapchat.android", "Snapchat"}, {"com.facebook.orca", "Messenger"}, {"com.google.android.gm", "Gmail"}, {"com.microsoft.teams", "Teams"}, {"com.Slack", "Slack"}};
  static boolean allowed(Context c) { String s = android.provider.Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners"); return s != null && s.contains(c.getPackageName() + "/"); } static Set<String> chosen(Context c) { return new HashSet<>(c.getSharedPreferences("app", 0).getStringSet("noteApps", new HashSet<>())); }
  private final Map<String, String> was = new LinkedHashMap<String, String>() { @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 40; } }; private final java.util.concurrent.ExecutorService out = java.util.concurrent.Executors.newSingleThreadExecutor();
  @Override public void onNotificationPosted(StatusBarNotification s) {
    if (s == null || !chosen(this).contains(s.getPackageName())) return; Notification n = s.getNotification(); if (n == null || (n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0) return; String k = n.category; if (Notification.CATEGORY_CALL.equals(k) || Notification.CATEGORY_TRANSPORT.equals(k) || Notification.CATEGORY_PROGRESS.equals(k) || Notification.CATEGORY_SERVICE.equals(k)) return; if (System.currentTimeMillis() - s.getPostTime() > 60_000) return;
    Bundle b = n.extras; String from = word(b.getCharSequence(Notification.EXTRA_TITLE)), text = word(b.getCharSequence(Notification.EXTRA_TEXT)); Parcelable[] m = b.getParcelableArray(Notification.EXTRA_MESSAGES); if (m != null && m.length > 0 && m[m.length - 1] instanceof Bundle) { String t = word(((Bundle) m[m.length - 1]).getCharSequence("text")); if (!t.isEmpty()) text = t; } String id = s.getKey(), now = from + "|" + text; if (now.equals(was.put(id, now)) || from.isEmpty() && text.isEmpty()) return;
    String app = s.getPackageName(); for (String[] a : APPS) if (a[0].equals(app)) app = a[1]; boolean only = getSharedPreferences("app", 0).getBoolean("noteOnlyWho", true); String t = only ? "" : text.length() > 120 ? text.substring(0, 120) : text, a = app; out.execute(() -> { try { Tv.quick(this, "/note", new JSONObject().put("app", a).put("from", from).put("text", t).toString().getBytes("UTF-8")); } catch (Exception e) { /* the TV is off or elsewhere */ } });
  }
  private static String word(CharSequence c) { return c == null ? "" : c.toString().replaceAll("\\s+", " ").trim(); }
}
