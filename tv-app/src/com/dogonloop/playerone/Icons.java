package com.dogonloop.playerone;
import android.graphics.*;
/** All icons, drawn in white so any colour can be laid over them. */
final class Icons {
  static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3, FULL = 4, COLOURS = 5, CLOSE = 6, BLUE = 7, PHONE = 8, PANEL = 9, SEARCH = 10, SOUND = 11, MUTE = 12, PLUS = 13, CHECK = 14, FILM = 15, DROP = 16, MOON = 17, PICTURE = 18, GEAR = 19, RIGHT = 20, WAVE = 21, KEYS = 22, EARS = 23, PAD = 24, BACKSPACE = 25, HDMI = 26, PLUG = 27, AERIAL = 28, CLOCK = 29, WIFI = 30, WIFI2 = 31, WIFI1 = 32, NOWIFI = 33, CABLE = 34, SUN = 35, MASK = 36;
  static void draw(Canvas c, int k, float n) {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(Color.WHITE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); float u = n / 24; c.scale(u, u); p.setStrokeWidth(2); Path q = new Path();
    boolean line = k == FULL || k == CLOSE || k == BLUE || k == PHONE || k == SEARCH || k == PLUS || k == CHECK || k == RIGHT || k == WAVE || k == PICTURE || k == FILM || k == KEYS || k == PAD || k == BACKSPACE || k == HDMI || k == PLUG || k == AERIAL || k >= CLOCK; p.setStyle(line ? Paint.Style.STROKE : Paint.Style.FILL);
    switch (k) {
      case PLAY: q.moveTo(8, 5); q.lineTo(19, 12); q.lineTo(8, 19); q.close(); p.setStyle(Paint.Style.FILL_AND_STROKE); c.drawPath(q, p); break;
      case PAUSE: c.drawRoundRect(6.5f, 5, 10.5f, 19, 1.5f, 1.5f, p); c.drawRoundRect(13.5f, 5, 17.5f, 19, 1.5f, 1.5f, p); break;
      case PREV: case NEXT: if (k == PREV) c.scale(-1, 1, 12, 12); p.setStyle(Paint.Style.FILL_AND_STROKE); q.moveTo(6, 6); q.lineTo(15, 12); q.lineTo(6, 18); q.close(); c.drawPath(q, p); c.drawLine(18.5f, 6, 18.5f, 18, p); break;
      case FULL: q.moveTo(4, 9); q.lineTo(4, 4); q.lineTo(9, 4); q.moveTo(15, 4); q.lineTo(20, 4); q.lineTo(20, 9); q.moveTo(20, 15); q.lineTo(20, 20); q.lineTo(15, 20); q.moveTo(9, 20); q.lineTo(4, 20); q.lineTo(4, 15); c.drawPath(q, p); break;
      case COLOURS: q.moveTo(12, 3); q.cubicTo(17, 9, 19, 12, 19, 15); q.cubicTo(19, 19, 16, 21.5f, 12, 21.5f); q.cubicTo(8, 21.5f, 5, 19, 5, 15); q.cubicTo(5, 12, 7, 9, 12, 3); c.drawPath(q, p); break;
      case CLOSE: c.drawLine(6, 6, 18, 18, p); c.drawLine(18, 6, 6, 18, p); break;
      case BLUE: q.moveTo(6.5f, 7.5f); q.lineTo(17, 16.5f); q.lineTo(12, 21); q.lineTo(12, 3); q.lineTo(17, 7.5f); q.lineTo(6.5f, 16.5f); c.drawPath(q, p); break;
      case PHONE: c.drawRoundRect(7, 2.5f, 17, 21.5f, 2.6f, 2.6f, p); c.drawLine(10.7f, 18.3f, 13.3f, 18.3f, p); break;
      case PANEL: p.setStyle(Paint.Style.STROKE); c.drawLine(4, 8, 20, 8, p); c.drawLine(4, 16, 20, 16, p); p.setStyle(Paint.Style.FILL); c.drawCircle(15, 8, 3.2f, p); c.drawCircle(9, 16, 3.2f, p); break;
      case SEARCH: c.drawCircle(10.5f, 10.5f, 6.5f, p); c.drawLine(15.5f, 15.5f, 20.5f, 20.5f, p); break;
      case SOUND: case MUTE: q.moveTo(4, 9.5f); q.lineTo(7.5f, 9.5f); q.lineTo(12, 5.5f); q.lineTo(12, 18.5f); q.lineTo(7.5f, 14.5f); q.lineTo(4, 14.5f); q.close(); p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(1.4f); c.drawPath(q, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); if (k == SOUND) { c.drawArc(9, 7, 17.5f, 17, -50, 100, false, p); c.drawArc(8, 3.6f, 21.5f, 20.4f, -48, 96, false, p); } else { c.drawLine(16, 9.5f, 21, 14.5f, p); c.drawLine(21, 9.5f, 16, 14.5f, p); } break;
      case PLUS: c.drawLine(12, 5, 12, 19, p); c.drawLine(5, 12, 19, 12, p); break;
      case CHECK: q.moveTo(5, 12.5f); q.lineTo(10, 17.5f); q.lineTo(19.5f, 7); c.drawPath(q, p); break;
      case FILM: c.drawRoundRect(3, 5, 21, 19, 2.5f, 2.5f, p); q.moveTo(10, 9); q.lineTo(15, 12); q.lineTo(10, 15); q.close(); p.setStyle(Paint.Style.FILL_AND_STROKE); c.drawPath(q, p); break;
      case DROP: case MOON: q.addCircle(11.5f, 12.5f, 8.5f, Path.Direction.CW); Path x = new Path(); x.addCircle(16.5f, 8.5f, 7.2f, Path.Direction.CW); q.op(x, Path.Op.DIFFERENCE); c.drawPath(q, p); break;
      case PICTURE: c.drawRoundRect(3, 5, 21, 19, 2.5f, 2.5f, p); q.moveTo(4, 17); q.lineTo(9.5f, 11.5f); q.lineTo(13, 15); q.lineTo(15.5f, 12.5f); q.lineTo(20, 17); c.drawPath(q, p); c.drawCircle(15.7f, 9, .8f, p); break;
      case GEAR: for (int i = 0; i < 8; i++) { c.save(); c.rotate(i * 45, 12, 12); c.drawRoundRect(10.2f, 2.4f, 13.8f, 7, 1, 1, p); c.restore(); } q.addCircle(12, 12, 7, Path.Direction.CW); q.addCircle(12, 12, 3, Path.Direction.CCW); c.drawPath(q, p); break;
      case RIGHT: q.moveTo(9, 5.5f); q.lineTo(15.5f, 12); q.lineTo(9, 18.5f); c.drawPath(q, p); break;
      case WAVE: for (int i = 0; i < 5; i++) { float h = new float[]{3, 6.5f, 9, 5, 2.5f}[i]; c.drawLine(4 + i * 4, 12 - h, 4 + i * 4, 12 + h, p); } break;
      case KEYS: c.drawRoundRect(2.5f, 6, 21.5f, 18, 2.5f, 2.5f, p); c.drawLine(8, 15, 16, 15, p); for (int i = 0; i < 4; i++) c.drawPoint(6.5f + i * 3.7f, 10.5f, p); break;
      case EARS: p.setStyle(Paint.Style.STROKE); c.drawArc(4, 4, 20, 20, 180, 180, false, p); p.setStyle(Paint.Style.FILL); c.drawRoundRect(2.8f, 11.5f, 7.6f, 20, 2, 2, p); c.drawRoundRect(16.4f, 11.5f, 21.2f, 20, 2, 2, p); break;
      case PAD: c.drawRoundRect(2.5f, 7, 21.5f, 18, 5.5f, 5.5f, p); c.drawLine(6, 12.5f, 10, 12.5f, p); c.drawLine(8, 10.5f, 8, 14.5f, p); c.drawPoint(15, 13.8f, p); c.drawPoint(17.3f, 11.2f, p); break;
      case CLOCK: c.drawCircle(12, 13, 8.2f, p); c.drawLine(12, 13, 12, 8.6f, p); c.drawLine(12, 13, 15, 14.8f, p); c.drawLine(9.6f, 2.4f, 14.4f, 2.4f, p); break;
      case BACKSPACE: q.moveTo(8.5f, 5.5f); q.lineTo(21, 5.5f); q.lineTo(21, 18.5f); q.lineTo(8.5f, 18.5f); q.lineTo(2.8f, 12); q.close(); c.drawPath(q, p); c.drawLine(12, 9.5f, 17, 14.5f, p); c.drawLine(17, 9.5f, 12, 14.5f, p); break;
      case HDMI: q.moveTo(3, 7.5f); q.lineTo(21, 7.5f); q.lineTo(21, 12); q.lineTo(17.5f, 16.5f); q.lineTo(6.5f, 16.5f); q.lineTo(3, 12); q.close(); c.drawPath(q, p); c.drawLine(7.5f, 11.5f, 16.5f, 11.5f, p); break;
      case PLUG: c.drawCircle(12, 12, 8.5f, p); c.drawCircle(12, 12, 3, p); break;
      case AERIAL: c.drawRoundRect(3, 8.5f, 21, 20.5f, 2.5f, 2.5f, p); q.moveTo(7.5f, 3.5f); q.lineTo(12, 8.5f); q.lineTo(16.5f, 3.5f); c.drawPath(q, p); break;
      case WIFI: case WIFI2: case WIFI1: case NOWIFI: for (int i = 0; i < 3; i++) { float r = 5.2f + i * 5; p.setAlpha(k == NOWIFI || k == WIFI1 && i > 0 || k == WIFI2 && i > 1 ? 85 : 255); c.drawArc(12 - r, 19 - r, 12 + r, 19 + r, 225, 90, false, p); } p.setAlpha(k == NOWIFI ? 85 : 255); p.setStyle(Paint.Style.FILL); c.drawCircle(12, 19, 1.7f, p); if (k == NOWIFI) { p.setAlpha(255); p.setStyle(Paint.Style.STROKE); c.drawLine(4.5f, 4, 19.5f, 21, p); } break;
      case CABLE: c.drawRoundRect(8.5f, 3, 15.5f, 9, 1.4f, 1.4f, p); c.drawRoundRect(2.5f, 15, 9.5f, 21, 1.4f, 1.4f, p); c.drawRoundRect(14.5f, 15, 21.5f, 21, 1.4f, 1.4f, p); q.moveTo(6, 15); q.lineTo(6, 12); q.lineTo(18, 12); q.lineTo(18, 15); q.moveTo(12, 9); q.lineTo(12, 12); c.drawPath(q, p); break;
      case MASK: c.drawLine(3, 10.5f, 21, 10.5f, p); q.moveTo(6.5f, 10.5f); q.lineTo(8.2f, 4.5f); q.lineTo(15.8f, 4.5f); q.lineTo(17.5f, 10.5f); c.drawPath(q, p); c.drawCircle(7.8f, 16.6f, 3, p); c.drawCircle(16.2f, 16.6f, 3, p); c.drawLine(10.8f, 16, 13.2f, 16, p); break;
      case SUN: c.drawCircle(12, 12, 4, p); for (int i = 0; i < 8; i++) { c.save(); c.rotate(i * 45, 12, 12); c.drawLine(12, 2.6f, 12, 4.8f, p); c.restore(); } break;
      default:
    }
  }
}
