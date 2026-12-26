package com.dogonloop.playerone;
import android.content.Context;
import java.io.*;
import java.util.*;
/** What lives in the wallpapers: windows and stars that twinkle, fires that flicker, eyes that glow, mist, and now and then a shooting star. Each is one soft dot fixed to its place in the picture. */
final class Life {
  static final int N = 10; private static Map<String, float[]> all;
  /** Ten numbers per light: place, depth, size, colour, chance, kind, strength. */
  static synchronized float[] of(Context c, String name, int[] deep, int w, int h) {
    if (all == null) { all = new HashMap<>(); try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("life.txt"), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) { int i = l.indexOf('|'); if (i < 0) continue; String[] p = l.substring(i + 1).split(";"); float[] f = new float[p.length * N]; for (int k = 0; k < p.length; k++) { String[] x = p[k].split(","); int o = k * N, col = Integer.parseInt(x[3], 16); f[o] = Float.parseFloat(x[0]); f[o + 1] = Float.parseFloat(x[1]); f[o + 3] = Float.parseFloat(x[2]); f[o + 4] = (col >> 16) / 255f; f[o + 5] = (col >> 8 & 255) / 255f; f[o + 6] = (col & 255) / 255f; f[o + 7] = (k * 37 % 101) / 101f * 40; f[o + 8] = Integer.parseInt(x[4]); f[o + 9] = Float.parseFloat(x[5]); } all.put(l.substring(0, i), f); } } catch (IOException | RuntimeException e) { android.util.Log.w("Life", e); } }
    float[] f = all.get(name); if (f == null) return null; for (int o = 0; o < f.length; o += N) f[o + 2] = (deep[Math.min(h - 1, (int) (f[o + 1] * h)) * w + Math.min(w - 1, (int) (f[o] * w))] >> 16 & 255) / 255f; return f;
  }
  static final String V = "attribute vec4 a;attribute vec4 c;attribute vec2 e;uniform vec4 zo;uniform vec2 off;uniform float t,fade,al,wide;varying vec4 col;varying vec2 g;"
    + "void main(){float h=c.a,kind=e.x,n;vec2 s=(a.xy-off*(a.z-.5)-.5-zo.zw)/zo.xy+.5;float size=a.w/zo.x;g=vec2(kind,0.);"
    + "if(kind<.5){float w=.5+.5*sin(t*(.35+fract(h*3.7)*1.3)+h);n=.12+.88*w*w*(.8+.2*sin(t*5.+h*3.));}else if(kind<1.5)n=.62+.2*sin(t*7.3+h)+.12*sin(t*17.+h*2.)+.1*sin(t*2.1+h);"
    + "else if(kind<2.5){float w=.5+.5*sin(t*.85+h*.02);n=.18+.82*w*w*w;}else if(kind<3.5){s.x=fract(s.x+t*.0045*(1.+fract(h)*.5)+.25)*1.5-.25;s.y+=.012*sin(t*.2+h);n=(.7+.3*sin(t*.17+h))*smoothstep(-.25,.1,s.x)*smoothstep(1.25,.9,s.x);}"
    + "else if(kind<4.5){float z=t/9.+h,i=floor(z),p=fract(z)*9.;s=vec2(.16+.68*fract(sin(i*12.9898)*437.58),.10+.22*fract(sin(i*78.233)*437.58));g.y=p/.9;n=p<.9?sin(p/.9*3.1416):0.;}"
    + "else{float z=floor(t*14.);n=.35+.65*fract(sin(z*12.9898+h)*437.58);n*=.55+.45*sin(t*.9+h);}"
    + "float v=s.y<.42?mix(.16,.22,s.y/.42):mix(.22,.90,(s.y-.42)/.58),d=.52*max(0.,1.-s.x/.56)*(1.-.35*s.y);n*=mix(1.,(1.-v)*(1.-d),fade)*al*e.y;col=vec4(c.rgb,n);"
    + "gl_Position=n<.004?vec4(3.,3.,0.,1.):vec4(s.x*2.-1.,1.-s.y*2.,0.,1.);gl_PointSize=size*wide;}";
  static final String F = "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying vec4 col;varying vec2 g;void main(){vec2 q=gl_PointCoord-.5;float d=max(0.,1.-length(q)*2.),k;"
    + "if(g.x>2.5&&g.x<3.5){k=d*d*(3.-2.*d)*col.a;gl_FragColor=vec4(col.rgb*k,k);return;}if(g.x>3.5&&g.x<4.5){vec2 r=vec2(q.x*.9+q.y*.436,q.y*.9-q.x*.436);float z=(mix(-.42,.46,g.y)-r.x)*3.4;k=step(0.,z)*max(0.,1.-z);k*=k*max(0.,1.-abs(r.y)*230.);gl_FragColor=vec4(col.rgb*k*col.a,0.);return;}"
    + "k=d*d*d;if(g.x>1.5&&g.x<2.5)k=k*.75+pow(d,10.)*.5+max(0.,1.-abs(q.y)*44.)*pow(max(0.,1.-abs(q.x)*2.),3.)*.4;else k+=pow(d,12.)*.6;gl_FragColor=vec4(mix(col.rgb,vec3(1.),pow(d,14.)*.6)*k*col.a,0.);}";
}
