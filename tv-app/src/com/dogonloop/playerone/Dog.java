package com.dogonloop.playerone;
import android.graphics.*;
import java.util.*;
/** The Dog on Loop dog. Listens to music by day, sleeps from 11 pm to 7 am, and has a word now and then. */
final class Dog {
  static final String[] G = {"....HHHHHHHH....", "...HBBBBBBBBH...", "..HBBBBBBBBBBH..", ".DHBBBBBBBBBBHD.", "HHDBBEBBBBEBBDHH", "HHDBBEBBBBEBBDHH", "HHDBBWWNNWWBBDHH", ".DDBBWWNNWWBBDD.", "...BBWWPPWWBB...", "....BBWWWWBB....", "....BBBBBBBB....", "...BBBWWWWBBB...", "...BBWWWWWWBB...", "...BBWWWWWWBB...", "...WWBBBBBBWW...", "...WWW....WWW..."};
  private static final int[][] T1 = {{15, 9}, {14, 10}, {15, 10}, {13, 11}, {14, 11}, {13, 12}}, T2 = {{16, 11}, {15, 11}, {14, 12}, {15, 12}, {13, 12}, {13, 13}};
  private static final String[] SAYS = {"Ship it.", "Loop closed.", "Woof. It compiled.", "One more episode?", "Commit first.", "Drink some water.", "Believe it!", "Stay weird.", "Refactor later.", "Good human."};
  private final Ui u; private final float d; private float at = 40, hop; private String word = ""; private final Random r = new Random(); Dog(Ui u) { this.u = u; d = u.d; }
  private Layers.Tex body(Layers l, boolean wag, boolean blink, boolean hat) {
    float s = 3.4f * d; return l.make(0xD06L * 64 + (wag ? 1 : 0) + (blink ? 2 : 0) + (hat ? 4 : 0), 17 * s + 1, 17 * s, c -> {
      Paint p = new Paint(); for (int y = 0; y < G.length; y++) for (int x = 0; x < G[y].length(); x++) { char k = G[y].charAt(x); if ((k == 'H') != hat || k == '.') continue; p.setColor(k == 'H' ? -1 : k == 'B' || k == 'E' && (blink && y == 4) ? 0xFFE0A766 : k == 'D' ? 0xFF8A5630 : k == 'W' ? 0xFFFFF6E8 : k == 'P' ? 0xFFF08A8A : 0xFF2A1C16); c.drawRect(x * s, y * s, (x + 1) * s + .6f, (y + 1) * s + .6f, p); }
      if (!hat) { p.setColor(0xFFE0A766); for (int[] t : wag ? T1 : T2) c.drawRect(t[0] * s, t[1] * s, (t[0] + 1) * s + .6f, (t[1] + 1) * s + .6f, p); }
    });
  }
  void say(String s) { word = s; hop = 1; at = 60; hold = 6; }
  void paint(Layers l, float dt, float a, float jump) {
    if (a < .004f) return; int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); boolean sleep = h >= 23 || h < 7, song = u.hub.playing(); int n = (int) (u.time / (sleep ? .9f : song ? .3f : .48f)) % 36; at -= dt; if (at < 0) { word = sleep ? "Zzz" : song ? "This one's a loop." : SAYS[r.nextInt(SAYS.length)]; at = 200 + r.nextInt(160); hop = 1; } hop = Part.near(hop, 0, 3, dt);
    float x = 856, y = 463 + jump * 110 - (float) Math.abs(Math.sin(hop * 9)) * hop * 12 + (sleep ? 0 : n % 2 * 1.4f); boolean blink = sleep || n % 9 == 0; Layers.Tex b = body(l, sleep || n % 2 == 0, blink, false), t = body(l, false, false, true); if (b != null) l.pic(b, x * d, y * d, b.w, b.h, 0, -1, a); if (t != null) l.pic(t, x * d, y * d, t.w, t.h, 0, u.accent, a);
    hold = hop > .5f ? 6 : Math.max(0, hold - dt); talk = Part.near(talk, hold > 0 ? 1 : 0, 9, dt); if (talk > .01f && !word.isEmpty()) { float w = u.width(l, word, 13, Type.medium) + 26; l.push(0, (1 - talk) * 10 * d, .8f + .2f * talk, x * d, (y + 14) * d, a * talk); u.glass(l, x - w + 6, y - 10, w, 30, 15, 0xB3101318, 1); u.text(l, word, 13, Type.medium, x - w + 19, y + 9.5f, -1, 1); l.pop(); }
    else if (sleep || song) u.text(l, sleep ? "z z z".substring(0, 1 + n % 3 * 2) : n % 4 < 2 ? "\u266A" : "\u266B", 13, Type.bold, x + 46, y - 2 - n % 3 * 1.5f, u.accent, a);
  }
  private float talk, hold;
}
