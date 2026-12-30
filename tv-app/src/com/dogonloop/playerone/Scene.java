package com.dogonloop.playerone;
import android.graphics.*;
import android.opengl.*;
import android.os.SystemClock;
import android.util.Log;
import android.view.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import static android.opengl.GLES20.*;
/**
 * Draws the whole screen on its own thread: the 3D wallpaper, album colours, particles and every piece of the menus.
 * Each wallpaper comes with a depth map, so near things move more than far things, and with a mask of the character,
 * so the clock and the particles can pass behind them.
 */
final class Scene implements SurfaceHolder.Callback2, Runnable {
  static final int MOTE = 0, EMBER = 1, SNOW = 2, RAIN = 3, PETAL = 4;
  private static final int DOTS = 120, FW = 192, FH = 108, BW = 160, BH = 90, STRIP = 90;

  // ---- shaders
  private static final String HP = "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n";
  /** The picture is a net of points with a depth each (see Mesh). The points move, the picture sticks to them, and light and shade are worked out per point. */
  private static final String WALL_V = "attribute vec2 p;attribute vec4 a;uniform vec4 zo;uniform vec2 off;uniform float t,fade,dim,rays,bolt,open,live;uniform vec3 tint;uniform vec4 haze,lt;varying highp vec2 uv;varying vec4 sh;varying float z;"
    + "void main(){uv=p;float g=a.x,far=(1.-g)*(1.-g);z=g;vec2 m=live*(far*.0042*vec2(sin(t*.5+p.x*6.+p.y*4.),cos(t*.4+p.y*7.-p.x*3.))+a.y*g*vec2(.0008*sin(t*.8+p.y*5.),.0026*sin(t*1.15))*(1.15-p.y));"
    + "vec2 s=(p-off*(g-.5)-m-.5-zo.zw)/zo.xy+.5;s=mix(s,min(s,vec2(-.002)),step(p,vec2(.0001)));s=mix(s,max(s,vec2(1.002)),step(vec2(.9999),p));"
    + "vec3 N=vec3(a.zw*2.-1.,0.);N.z=sqrt(max(0.,1.-dot(N.xy,N.xy)));vec2 to=(lt.xy-s)*vec2(1.78,1.);vec3 L=normalize(vec3(to,.42));float lit=(max(0.,dot(N,L))-L.z*.72)*exp(-dot(to,to)*lt.w)*lt.z*(.35+.65*g);"
    + "float v=s.y<.42?mix(.16,.22,s.y/.42):mix(.22,.90,(s.y-.42)/.58);float h=.52*max(0.,1.-s.x/.56)*(1.-.35*s.y);float k=mix(1.,(1.-v)*(1.-h),fade);vec3 base=vec3(.026,.031,.045)*(1.-k);"
    + "float r=max(0.,sin(s.x*5.+s.y*3.-t*.21)*sin(s.x*9.-s.y*4.+t*.13))*(1.-s.y)*rays;float f=haze.a*(.55+.45*sin(s.x*5.+s.y*3.-t*.16))*smoothstep(.1,.7,s.y);"
    + "k*=(1.-f)*(1.+.04*sin(t*.5+s.x*3.)+bolt);float o=smoothstep(0.,.35,open*1.5-length((s-.5)*vec2(1.,.62)));sh=vec4(base+tint*(r+max(0.,lit)*.16)+haze.rgb*f*mix(1.,.45,fade),k*(1.+lit*.95))*dim*o;gl_Position=vec4(s.x*2.-1.,1.-s.y*2.,0.,1.);}";
  private static final String MP = "precision mediump float;uniform sampler2D a;varying highp vec2 uv;varying vec4 sh;";
  private static final String WALL_F = "#ifdef GL_FRAGMENT_PRECISION_HIGH\n#define H highp\n#else\n#define H mediump\n#endif\n" + MP + "void main(){H float n=fract(dot(gl_FragCoord.xy,vec2(.7548777,.5698403)));gl_FragColor=vec4(texture2D(a,uv).rgb*sh.a+sh.rgb+(n-.5)*.0042,1.);}";
  /** The same for a picture that moves. */
  private static final String FILM_V = WALL_V.replace("uniform vec4 zo;", "uniform mat4 st;uniform vec4 zo;").replace("uv=p;", "uv=(st*vec4(p.x,1.-p.y,0.,1.)).xy;"), FILM_F = "#extension GL_OES_EGL_image_external : require\n" + WALL_F.replace("uniform sampler2D a;", "uniform samplerExternalOES a;");
  /** The next picture arrives in depth order over the old one: the character steps forward first, then the world behind. */
  private static final String SWAP_F = MP + "varying float z;uniform float k;void main(){vec3 n=texture2D(a,uv).rgb;float q=(1.-z)*.5+(1.-dot(n,vec3(.3,.6,.1)))*.14,m=smoothstep(q,q+.32,k);gl_FragColor=vec4((n*(m+m*(1.-m)*.8))*sh.a+sh.rgb*m,m);}";
  /** Only the character, drawn again over whatever should be behind them. */
  private static final String CUT_F = MP + "uniform sampler2D d;uniform float al;void main(){float m=smoothstep(.38,.72,texture2D(d,uv).g)*al;if(m<.004)discard;gl_FragColor=vec4(texture2D(a,uv).rgb*sh.a+sh.rgb,1.)*m;}";
  private static final String FLOW_V = "attribute vec2 p;varying vec2 v;void main(){v=p;gl_Position=vec4(p*2.-1.,0.,1.);}";
  /** Silk in the light of the album cover, worked out on a tiny picture. la: the album's light, ha: its soft cover, w: three slow waves, k: the folds, o: the cover, f: a ring of light, a darker side for the words, and brightness. Alpha is a random number that becomes the grain. */
  private static final String FLOW_F = HP + "uniform sampler2D la,ha;uniform vec4 w[3],k,o,f;uniform float s;varying vec2 v;"
    + "void main(){vec2 p=v*vec2(1.7778,1.),q=p,X=vec2(1.,0.),Y=vec2(0.,1.);for(int i=0;i<3;i++){vec2 a=q.yx*w[i].z+w[i].xy,c=cos(a)*w[i].w;q+=sin(a)*w[i].w/w[i].z;X+=c*X.yx;Y+=c*Y.yx;}"
    + "vec2 e=p-o.xy;float r=length(e),z=(r-f.x)*5.,ring=f.y*exp(-z*z);float a=dot(q,k.xy)+k.z+ring*.9,h=.5+.5*sin(a);vec2 g=cos(a)*vec2(dot(k.xy,X),dot(k.xy,Y));vec3 n=normalize(vec3(-g*.34,1.)),l=normalize(vec3(-e,.62));"
    + "float d=max(0.,dot(n,l)),t=max(0.,dot(n,normalize(l+vec3(0.,0.,1.))));t*=t;t*=t;t*=t;t*=t;float y=.09+(d*(.16+.42*h)+.5*t*d)/(1.+r*r*.55)+ring*.16;y*=1.-f.z*smoothstep(.45,.95,p.x);float u=.5+.5*sin(q.x*1.1-q.y*.8+k.w);"
    + "vec3 m=texture2D(la,vec2(u,y)).rgb;vec2 b=max(abs(e)-o.z*.96,0.);float j=dot(b,b);vec3 c=texture2D(ha,e/o.z*.5+.5).rgb;m+=c*(o.w*(.25+.75*d)/(1.+j*26.));m*=1.-.6*min(1.,o.w*2.5)*exp(-j*130.);gl_FragColor=vec4(m*f.w,fract(dot(q,vec2(917.,613.))+s));}";
  /** The tiny picture on the whole screen, with film grain so no steps show in the dark. */
  private static final String SCREEN_V = "attribute vec2 p;uniform vec3 g;varying highp vec4 v;void main(){float z=dot(p*g.xy,vec2(.7548777,.5698403))+g.z;v=vec4(p,z*5.3,z*2.57);gl_Position=vec4(p.x*2.-1.,1.-p.y*2.,0.,1.);}";
  private static final String SCREEN_F = "precision mediump float;uniform sampler2D a;uniform vec2 m;varying highp vec4 v;void main(){vec4 c=texture2D(a,v.xy);gl_FragColor=vec4(c.rgb*m.x+fract(c.a*v.z+v.w)*.016-.008,1.)*m.y;}";
  /** Small blurred copy of the background. All frosted glass looks at this one picture. */
  private static final String SOFT_F = HP + "uniform sampler2D a;uniform float al;uniform vec2 st;varying vec2 v;void main(){vec3 c=texture2D(a,v+st).rgb+texture2D(a,v-st).rgb+texture2D(a,v+vec2(st.x,-st.y)).rgb+texture2D(a,v+vec2(-st.x,st.y)).rgb;gl_FragColor=vec4(c*.25*al,al);}";
  private static final String PIC_V = "attribute vec2 p;uniform vec4 box;uniform vec2 rot;uniform vec2 res;varying vec2 v;"
    + "void main(){v=p;vec2 l=(p-.5)*box.zw;float sa=sin(rot.x),ca=cos(rot.x),sb=sin(rot.y),cb=cos(rot.y);float x=l.x*ca,z=l.x*sa,y=l.y*cb-z*sb;z=l.y*sb+z*cb;float w=1.+z/2200.;vec2 c=box.xy/res*2.-1.,o=vec2(x,y)/res*2.;vec2 q=c*w+o;gl_Position=vec4(q.x,-q.y,0.,w);}";
  private static final String PIC_F = HP + "uniform sampler2D a;uniform vec4 mul;varying vec2 v;void main(){vec4 c=texture2D(a,v);gl_FragColor=vec4(c.rgb*mul.rgb,c.a)*mul.a;}";
  private static final String DOT_V = "attribute vec4 a;attribute float h;uniform sampler2D d;uniform vec4 zo;uniform float t,size,sway,al,px,deep;uniform vec2 vel,par;varying float f,g;"
    + "void main(){float big=step(.94,fract(h*7.7));float s=mix(a.w,2.6+a.w,big);vec2 q=a.xy+vec2(vel.x*t*a.z+sway*sin(t*.7+h),vel.y*t*a.z)+par*s;q=fract(q)*1.12-.06;gl_Position=vec4(q.x*2.-1.,1.-q.y*2.,0.,1.);gl_PointSize=size*s*px;g=h+t*a.z;"
    + "float z=texture2DLod(d,(q-.5)*zo.xy+.5+zo.zw,0.).r;float see=mix(1.,smoothstep(-.12,.05,(a.w-.4)*1.05-z+.02),deep*(1.-big));f=al*see*mix(1.,.3,big)*(.28+.6*(.5+.5*sin(t*a.z*1.8+h)));}";
  private static final String DOT_F = HP + "uniform vec3 col;uniform float kind;varying float f,g;void main(){vec2 q=gl_PointCoord-.5;float k;if(kind<.5){float d=max(0.,1.-length(q)*2.);k=d*d*(.35+.65*d);}else if(kind<1.5)k=max(0.,1.-abs(q.x+q.y*.09)*26.)*(.5+q.y)*.55;"
    + "else{float s=sin(g*1.7),c=cos(g*1.7);q=vec2(q.x*c-q.y*s,q.x*s+q.y*c);q.x*=1.5+1.1*sin(g*2.3);k=smoothstep(.34,.26,length(q)+.12*q.y)*.8;}k*=f;gl_FragColor=vec4(col*k,k*step(1.5,kind));}";
  /** The opening: a galaxy that turns in space (k: how far it has opened), whose sparks leave it one after another to write the name (wr: how far the pen is), and burst at the end. */
  private static final String SPARK_V = "attribute vec4 a;attribute float h;uniform float k,wr,out_,t,size;varying float f,c;"
    + "void main(){float n=sqrt(fract(h*7.13)),r=.05+1.12*n,an=floor(h*3.)*2.0944+n*4.6+fract(h*91.7)*.85*(1.-.45*n)-t*(.30+.42/(r+.22)),o=1.-pow(1.-k,3.);r*=o;vec3 s=vec3(cos(an)*r,(fract(h*37.1)-.5)*.20*(1.25-n),sin(an)*r);"
    + "float tl=.50+.08*sin(t*.5),cs=cos(tl),sn=sin(tl);s.yz=vec2(s.y*cs-s.z*sn,s.y*sn+s.z*cs);float z=1.75/(1.75+s.z);vec2 g=vec2(s.x*.98,s.y*1.55)*z;"
    + "float e=clamp((wr*1.24-a.w)/.22,0.,1.);e=e*e*(3.-2.*e);vec2 q=mix(g,a.xy,e);q+=sin(e*3.14159)*.13*vec2(cos(h*40.),sin(h*57.));q+=e*.0022*vec2(sin(t*5.+h*60.),cos(t*4.+h*70.));"
    + "vec2 w=normalize(q+vec2(.0001));q+=(w*vec2(1.15,.8)*(.2+h)+vec2(-w.y,w.x)*.35*(h-.3))*out_*(1.6-.6*out_);f=mix(.62+.75*(1.-n),1.,e)*(1.-step(5.,a.w)*smoothstep(.55,.98,wr))*(.7+.3*sin(t*8.+h*90.))*pow(1.-out_,1.6)*smoothstep(0.,.25,k)*(1.-.75*step(1.,wr)*step(.55,fract(h*13.7)));c=mix(fract(h*3.3),.15,e);gl_Position=vec4(q.x,-q.y,0.,1.);gl_PointSize=size*mix((1.05+a.z*1.15)*z*1.45,1.05+a.z*.6,e)*(1.+1.2*out_);}";
  private static final String SPARK_F = HP + "uniform vec3 col,col2;varying float f,c;void main(){float d=max(0.,1.-length(gl_PointCoord-.5)*2.);float g=d*d;gl_FragColor=vec4(mix(mix(col,col2,c),vec3(1.),g*g*.8)*g*f*1.5,0.);}";

  /** A shader with its settings looked up once. */
  private static final class Prog { int id; final Map<String, Integer> at = new HashMap<>(); int u(String n) { Integer i = at.get(n); if (i == null) at.put(n, i = glGetUniformLocation(id, n)); return i; }
    void f(String n, float v) { glUniform1f(u(n), v); } void f(String n, float a, float b) { glUniform2f(u(n), a, b); } void f(String n, float a, float b, float c) { glUniform3f(u(n), a, b, c); } void f(String n, float a, float b, float c, float e) { glUniform4f(u(n), a, b, c, e); } void i(String n, int v) { glUniform1i(u(n), v); } }
  private static Prog program(String v, String f) {
    if (flat3d && v.contains("texture2DLod")) v = v.replaceAll("texture2DLod\\([de],", "flatd(").replaceFirst("void main\\(\\)", "vec4 flatd(vec2 q,float l){return vec4(.5,0.,0.,1.);}void main()");
    Prog g = new Prog(); int p = g.id = glCreateProgram(); for (int i = 0; i < 2; i++) { int s = glCreateShader(i == 0 ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER); glShaderSource(s, i == 0 ? v : f); glCompileShader(s); int[] ok = new int[1]; glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0); if (ok[0] == 0) Log.e("Scene", glGetShaderInfoLog(s) + "\n" + (i == 0 ? v : f)); glAttachShader(p, s); }
    boolean own = v.contains("attribute vec2 p"); glBindAttribLocation(p, 0, own ? "p" : "a"); glBindAttribLocation(p, 1, own ? "a" : v.contains("attribute vec4 c") ? "c" : "h"); glBindAttribLocation(p, 2, "e"); glLinkProgram(p); return g;
  }
  private Prog wall, filmed, swapping, cut, flow, screen, soft, pic, dot, spark, live; private float lifeA; private final Batch batch;

  // ---- one wallpaper on the graphics chip
  /** A picture made ready on a worker thread. */
  static final class Wall { ByteBuffer pix; int w, h, format; Bitmap deep, blur; boolean cut, /** only a sharper version of what is there */ same; float cx = .5f; Mesh mesh; float[] life; }
  private static final class Slot { int tex, deep, blur, points, index, count, life, lights; boolean cut, has; }
  private final Slot[] slot = {new Slot(), new Slot()}; private int cur = -1, next, row = -1; private Wall going; private float mix = 1, cutA; private volatile Wall wallIn;

  private final float d; private final Runnable lost; private int quad, dots, sparks, sparkN, fbo, flowTex, softFbo, softTex, flat, W = 1920, H = 1080, vw = 1920, vh = 1080;
  private final int[] art = new int[2]; private int artCur = -1; private float flip = 1; private volatile Bitmap coverIn; private volatile Album albumIn; private int lut, halo; private final byte[] lutNow = new byte[Album.TW * Album.TH * 4], lutTo = new byte[lutNow.length], haloNow = new byte[Album.HALO * Album.HALO * 4], haloTo = new byte[haloNow.length]; private float shift = 1; private final ByteBuffer small = ByteBuffer.allocateDirect(Album.TW * Album.TH * 4); private float glide, speed = 1, ringAt = 9, ringOn; private final float[] waves = new float[12], where = new float[3]; private volatile float[] sparkIn;
  private final float[] tint = {.9f, .7f, .35f}, tintTo = {.9f, .7f, .35f}, haze = new float[4], hazeTo = new float[4], zo = {1, 1, 0, 0};
  private volatile int kindTo, accent = 0xFFF2B45A, hazeIn; private volatile boolean rain, plain, musicOn, full, words, playing; private volatile float dimTo = 1, panTo, tiltTo, pop, flash, beatIn, depthTo = 1, openTo = 1, sparkK = -1, sparkW, sparkOut; private volatile int second = 0xFF7FB6FF; private float open = 1, beat, depth = 1, offX, offY;
  private int kind; private float kindA = 1, fade = 1, mus, fu, ly, dim = 1, pan, tilt, coverA, bolt; private double clock; private long last, fpsAt, cpu, wait; private int frames, late; private float worst; private double boltAt = 9; private final Random rnd = new Random(7);
  /** Average milliseconds per frame lately; the opening waits for this to settle after power-on. */
  volatile float pace = 40;

  Scene(float d, Runnable lost) { this.d = d; this.lost = lost; batch = new Batch(d); Thread t = new Thread(this, "Scene"); t.setPriority(Thread.MAX_PRIORITY - 1); t.start(); }

  // ---- the window belongs to this class: one surface, one thread, nothing for the TV to merge
  private final Object lock = new Object(); private SurfaceHolder holder; private boolean on, held, over;
  void onResume() { synchronized (lock) { on = true; lock.notifyAll(); } }
  void onPause() { synchronized (lock) { on = false; lock.notifyAll(); } }
  void end() { synchronized (lock) { over = true; lock.notifyAll(); } }
  @Override public void surfaceCreated(SurfaceHolder h) { synchronized (lock) { holder = h; lock.notifyAll(); } }
  @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) { synchronized (lock) { vw = w; vh = hh; } }
  @Override public void surfaceRedrawNeeded(SurfaceHolder h) { } /** What it draws on, for a picture of the screen. */ Surface surface() { SurfaceHolder h = holder; return h == null ? null : h.getSurface(); }
  @Override public void surfaceDestroyed(SurfaceHolder h) { synchronized (lock) { holder = null; lock.notifyAll(); while (held) try { lock.wait(1000); } catch (InterruptedException e) { return; } } }
  @Override public void run() {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY);
    EGLDisplay dp = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); int[] v = new int[2]; EGL14.eglInitialize(dp, v, 0, v, 1); EGLConfig[] c = new EGLConfig[1]; int[] n = new int[1];
    EGL14.eglChooseConfig(dp, new int[]{EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE}, 0, c, 0, 1, n, 0);
    EGLContext x = null; EGLSurface s = null; EGLSurface none = EGL14.EGL_NO_SURFACE;
    while (true) {
      SurfaceHolder h; synchronized (lock) {
        while (!over && (holder == null || !on)) { if (s != null && holder == null) { EGL14.eglMakeCurrent(dp, none, none, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(dp, s); s = null; held = false; lock.notifyAll(); } try { lock.wait(); } catch (InterruptedException e) { return; } last = 0; }
        if (over) { if (s != null) { EGL14.eglMakeCurrent(dp, none, none, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(dp, s); } if (x != null) EGL14.eglDestroyContext(dp, x); held = false; lock.notifyAll(); return; }
        h = holder; held = true;
      }
      if (s == null) {
        boolean fresh = x == null; if (fresh) { x = EGL14.eglCreateContext(dp, c[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0); if (x == null || x == EGL14.EGL_NO_CONTEXT) x = EGL14.eglCreateContext(dp, c[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0); }
        try { s = EGL14.eglCreateWindowSurface(dp, c[0], h, new int[]{EGL14.EGL_NONE}, 0); } catch (Exception e) { s = null; } if (s == null || s == none) { s = null; if (fresh) { EGL14.eglDestroyContext(dp, x); x = null; } SystemClock.sleep(30); continue; }
        EGL14.eglMakeCurrent(dp, s, s, x); if (fresh) made();
      }
      long q0 = System.nanoTime(); frame(); long q1 = System.nanoTime(); EGL14.eglSwapBuffers(dp, s); cpu += q1 - q0; wait += System.nanoTime() - q1;
    }
  }

  // ---- called by the interface
  private Layers.Frame pend, show = new Layers.Frame(), free = new Layers.Frame(); private final Object swap = new Object(); private final ConcurrentLinkedQueue<Layers.Tex> warm = new ConcurrentLinkedQueue<>(); private final ConcurrentLinkedQueue<Object> gone = new ConcurrentLinkedQueue<>();
  /** Hands over a finished menu frame and returns an empty one, so neither thread waits for the other. */
  Layers.Frame submit(Layers.Frame f) { synchronized (swap) { if (pend != null) free = pend; pend = f; Layers.Frame x = free; free = null; return x; } }
  void warm(Layers.Tex t) { warm.add(t); } /** A picture or a sheet that nobody needs any more. */ void drop(Object t) { gone.add(t); }
  void wall(Wall w) { wallIn = w; } boolean busy() { return wallIn != null || row >= 0 || mix < 1; }
  void plain(boolean on) { shade = on ? 0 : 1; } /** How dark the picture gets behind the menus, from 0 to 1. */ void shade(float k) { shade = k; } private volatile float shade = 1; void music(boolean on) { musicOn = on; } void full(boolean on) { full = on; } void words(boolean on) { words = on; } /** Karaoke has the whole screen for itself. */ void stage(boolean on) { stage = on; } private volatile boolean stage; void playing(boolean on) { playing = on; }
  void song(Album a, Bitmap cover) { albumIn = a; coverIn = cover; } /** A new line of the song sends a ring of light out from the cover. */ void wave(float k) { waveIn = Math.max(waveIn, k); } private volatile float waveIn;
  /** The highlight's style and second colour. */ void aura(int style, int c2) { batch.style = style; batch.second = c2; }
  void look(int k, int c) { kindTo = k; accent = c; } void sky(boolean r, int h) { rain = r; hazeIn = h; } void beat(float b) { beatIn = Math.max(beatIn, b); }
  void dim(float to) { dimTo = to; } void pan(float x, float y) { panTo = x; tiltTo = y; } void depth(float k) { depthTo = k; } void pop() { pop = 1; } void flash() { flash = 1; }
  private volatile float lxTo = .5f, lyTo = .6f, lsTo; private float lx = .5f, lyy = .6f, ls, lr = 2.2f; /** A lamp in front of the picture. It lights the side of the character that faces it. */ void light(float x, float y, float strength) { lxTo = x; lyTo = y; lsTo = strength; }
  /** 0 hides the wallpaper; 1 opens it from the middle of the screen outwards. */
  void open(float k, boolean now) { openTo = k; if (now) open = k; }
  void sparks(float[] points) { sparkIn = points; } void sparks(float k, float write, float out) { sparkK = k; sparkW = write; sparkOut = out; } void second(int c) { second = c; }

  // ---- a wallpaper that moves
  interface Ready { void on(SurfaceTexture t); } private volatile Ready filmFor; private volatile boolean filmAsk; private final java.util.concurrent.atomic.AtomicInteger fresh = new java.util.concurrent.atomic.AtomicInteger(); private SurfaceTexture filmIn, filmOld; /** The player of the picture on the screen has stopped. */ private boolean filmDone; private int filmTex, filmSlot = -1; private final float[] filmAt = new float[16];
  /** Asks for something to draw a film on, or ends it with null. Only while no wallpaper is changing. */ void film(Ready r) { filmFor = r; filmAsk = true; }
  /** The player has let go of it. */ void free(SurfaceTexture t) { gone.add(t); }
  private void noFilm() { filmSlot = -1; if (filmIn != null && filmDone) filmIn.release(); filmIn = null; filmDone = false; if (filmOld != null) filmOld.release(); filmOld = null; }
  private void films() {
    if (filmAsk) { filmAsk = false; Ready r = filmFor; if (r == null) noFilm(); else { if (filmTex == 0) { int[] x = new int[1]; glGenTextures(1, x, 0); filmTex = x[0]; int k = GLES11Ext.GL_TEXTURE_EXTERNAL_OES; glBindTexture(k, filmTex); glTexParameteri(k, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(k, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(k, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(k, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); } fresh.set(0); if (filmIn != null) { if (filmOld != null) filmOld.release(); filmOld = filmDone ? filmIn : null; /* its last picture stays until the new film has begun */ } filmDone = false; SurfaceTexture t = new SurfaceTexture(filmTex); t.setOnFrameAvailableListener(x -> fresh.incrementAndGet(), new android.os.Handler(android.os.Looper.getMainLooper())); filmIn = t; r.on(t); } }
    if (filmIn != null && fresh.get() > 0) try { fresh.set(0); glActiveTexture(GL_TEXTURE0); filmIn.updateTexImage(); filmIn.getTransformMatrix(filmAt); if (filmOld != null) { filmOld.release(); filmOld = null; } if (filmSlot < 0 && mix >= 1 && row < 0 && cur >= 0) filmSlot = cur; } catch (RuntimeException e) { noFilm(); }
    if (filmSlot >= 0 && filmSlot != cur) noFilm();
  }

  // ---- drawing thread
  private static int buffer(int kind, Buffer b, int bytes) { int[] x = new int[1]; glGenBuffers(1, x, 0); glBindBuffer(kind, x[0]); glBufferData(kind, bytes, b.position(0), GL_STATIC_DRAW); return x[0]; }
  private static FloatBuffer floats(float[] f) { FloatBuffer b = ByteBuffer.allocateDirect(f.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); b.put(f); return b; }
  private static void smooth(int t) { glBindTexture(GL_TEXTURE_2D, t); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); }
  private static int texture() { int[] x = new int[1]; glGenTextures(1, x, 0); smooth(x[0]); return x[0]; }
  private static int target(int tex, int w, int h) { int[] x = new int[1]; glBindTexture(GL_TEXTURE_2D, tex); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null); glGenFramebuffers(1, x, 0); glBindFramebuffer(GL_FRAMEBUFFER, x[0]); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0); glBindFramebuffer(GL_FRAMEBUFFER, 0); return x[0]; }
  private static void bind(int unit, int t) { glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, t); }

  /** Whether this chip can read the big wallpapers. */ static volatile boolean astc = true, known; private static boolean flat3d;
  private void made() {
    String able = glGetString(GL_EXTENSIONS); astc &= able == null || able.contains("texture_compression_astc"); known = true; int[] vt = new int[1]; glGetIntegerv(GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS, vt, 0); flat3d = vt[0] < 2;
    filmTex = 0; filmSlot = -1; filmIn = filmOld = null; filmDone = false; String ext = able == null ? "" : able; filmed = ext.contains("OES_EGL_image_external") ? program(FILM_V, FILM_F) : null; wall = program(WALL_V, WALL_F); swapping = program(WALL_V, SWAP_F); cut = program(WALL_V, CUT_F); flow = program(FLOW_V, FLOW_F); screen = program(SCREEN_V, SCREEN_F); glUseProgram(flow.id); flow.i("la", 0); flow.i("ha", 1); soft = program(FLOW_V, SOFT_F); pic = program(PIC_V, PIC_F); dot = program(DOT_V, DOT_F); spark = program(SPARK_V, SPARK_F); live = program(Life.V, Life.F);
    if (filmed != null) { glUseProgram(filmed.id); filmed.i("a", 0); } for (Prog p : new Prog[]{wall, swapping, cut}) { glUseProgram(p.id); p.i("a", 0); p.i("d", 1); } glUseProgram(dot.id); dot.i("d", 1);
    quad = buffer(GL_ARRAY_BUFFER, floats(new float[]{0, 0, 1, 0, 0, 1, 1, 1}), 32); Random q = new Random(11); float[] o = new float[DOTS * 5]; for (int i = 0; i < DOTS; i++) { o[i * 5] = q.nextFloat(); o[i * 5 + 1] = q.nextFloat(); o[i * 5 + 2] = .5f + q.nextFloat(); o[i * 5 + 3] = .4f + q.nextFloat(); o[i * 5 + 4] = q.nextFloat() * 6.28f; } dots = buffer(GL_ARRAY_BUFFER, floats(o), o.length * 4);
    for (Slot z : slot) { z.tex = texture(); z.deep = texture(); z.blur = texture(); z.points = z.index = z.count = z.life = z.lights = 0; z.has = false; } art[0] = texture(); art[1] = texture(); flowTex = texture(); fbo = target(flowTex, FW, FH); lut = texture(); halo = texture(); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_MIRRORED_REPEAT); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_MIRRORED_REPEAT); shift = Math.min(shift, .999f); softTex = texture(); softFbo = target(softTex, BW, BH);
    flat = texture(); ByteBuffer g = ByteBuffer.allocateDirect(4); g.put((byte) 128).put((byte) 0).put((byte) 0).put((byte) 255).position(0); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, g);
    glDisable(GL_DEPTH_TEST); glEnableVertexAttribArray(0); batch.made(); softWas = 0; cur = -1; row = -1; going = null; artCur = -1; mix = 1; flip = 1; sparkN = 0; lost.run();
  }
  private static float to(float a, float b, float k) { float r = a + (b - a) * k; return Math.abs(b - r) < .0005f ? b : r; }
  private static void rgb(int c, float[] o, int i) { o[i] = Color.red(c) / 255f; o[i + 1] = Color.green(c) / 255f; o[i + 2] = Color.blue(c) / 255f; }

  private void frame() {
    long now = System.nanoTime(); float dt = last == 0 ? .0167f : Math.min(.05f, (now - last) / 1e9f), real = last == 0 ? 0 : (now - last) / 1e6f; last = now; clock += dt; float t = (float) (clock % 7200);
    pace += (Math.min(100, real) - pace) * .12f; frames++; if (real > 25) late++; worst = Math.max(worst, real);
    if (now - fpsAt > 3_000_000_000L) { if (fpsAt > 0 && Log.isLoggable("Scene", Log.DEBUG)) Log.i("Scene", String.format(Locale.US, "%.1f fps, %d late, worst %.0f ms, work %.1f, swap %.1f, %d pieces in %d steps", frames * 1e9 / (now - fpsAt), late, worst, cpu / 1e6 / frames, wait / 1e6 / frames, show.n, batch.calls)); fpsAt = now; frames = late = 0; worst = 0; cpu = wait = 0; }
    ticks++; pull(dt); films(); float k2 = 1 - (float) Math.exp(-dt * 2.2), k3 = 1 - (float) Math.exp(-dt * 3), k7 = 1 - (float) Math.exp(-dt * 7);
    fade = to(fade, shade, k3); mus = to(mus, musicOn ? 1 : 0, k3); fu = to(fu, full ? 1 : 0, k7); ly = to(ly, words && full ? 1 : 0, k7); dim = to(dim, dimTo, k7); pan = to(pan, panTo, k3); tilt = to(tilt, tiltTo, k3); lx = to(lx, lxTo, k7); lyy = to(lyy, lyTo, k7); ls = to(ls, lsTo * Math.min(1, depth * 1.4f), k3); lr = to(lr, fade > .5f ? 2.2f : .9f, k3); pop = to(pop, 0, k2); flash = to(flash, 0, k7); depth = to(depth, depthTo, k3); open = to(open, openTo, k2);
    float hit = beatIn; beatIn = Math.max(0, hit - dt * 6); beat += (hit - beat) * (1 - (float) Math.exp(-dt * (hit > beat ? 34 : 7)));
    rgb(accent, tintTo, 0); for (int i = 0; i < 3; i++) tint[i] = to(tint[i], tintTo[i], k3); int hz = hazeIn; if (hz != 0) rgb(hz, hazeTo, 0); hazeTo[3] = hz == 0 ? 0 : .22f; for (int i = 0; i < 4; i++) haze[i] = to(haze[i], hazeTo[i], k3);
    int want = musicOn ? MOTE : rain ? RAIN : kindTo; if (want != kind) { kindA = to(kindA, 0, k7); if (kindA < .03f) kind = want; } else kindA = to(kindA, 1, k3);
    bolt = to(bolt, 0, k7); if (kind == RAIN && clock > boltAt) { bolt = .5f + rnd.nextFloat() * .5f; boltAt = clock + (rnd.nextInt(3) == 0 ? .18 : 14 + rnd.nextInt(26)); } // distant lightning, sometimes a double flash
    camera(t); if (mus > .001f) flow(t); soften(); glViewport(0, 0, vw, vh); boolean sees = mus < .999f && cur >= 0 && open > .003f; glDisable(GL_BLEND);
    glClearColor(0, 0, 0, 1); glClear(GL_COLOR_BUFFER_BIT); if (sees) { wallpaper(t); lifeA = to(lifeA, mix >= 1 && depth > .05f ? 1 : 0, k3); if (lifeA > .01f) life(t); }
    glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    if (mus > .001f) { if (mus >= .999f) glDisable(GL_BLEND); bind(0, flowTex); glUseProgram(screen.id); screen.f("g", vw, vh, ticks * 377.31f % 2000); screen.f("m", dim, mus); glBindBuffer(GL_ARRAY_BUFFER, quad); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); glEnable(GL_BLEND); cover(t, dt); }
    particles(t); synchronized (swap) { if (pend != null) { free = show; show = pend; pend = null; } } menus(t);
    if (flash > .01f) { glBlendFunc(GL_ONE, GL_ONE); bind(0, softTex); picture(W / 2f, H / 2f, W, H, 0, 0, 1, flash * .55f); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); }
  }

  /** Where the camera is right now. Near and far parts of the picture move by different amounts. */
  private void camera(float t) {
    float rest = 1 - fade, z = 1 / (1.05f + rest * (.05f + .035f * (float) Math.sin(t * .07f)) + .16f * pop * pop), room = (1 - z) / 2 - .009f;
    float sx = pan * .010f + (.003f + rest * .016f) * (float) Math.sin(t * .11f), sy = tilt * .008f + (.002f + rest * .010f) * (float) Math.cos(t * .09f);
    zo[0] = z; zo[1] = z; zo[2] = Math.max(-room, Math.min(room, sx)); zo[3] = Math.max(-room, Math.min(room, sy));
    float k = depth * (1 + rest * .5f); offX = Math.max(-.029f, Math.min(.029f, k * (pan * .016f + .009f * (float) Math.sin(t * .27f)))); offY = Math.max(-.02f, Math.min(.02f, k * (tilt * .014f + .006f * (float) Math.cos(t * .21f))));
  }
  /** Takes a new picture in small steps, so a wallpaper change never causes a hitch. */
  private void pull(float dt) {
    if (wallIn != null && row < 0 && mix >= 1) {
      going = wallIn; wallIn = null; next = cur == 0 ? 1 : 0; Slot s = slot[next]; row = 0; smooth(s.tex); if (going.format == 0) glTexImage2D(GL_TEXTURE_2D, 0, GL_RGB, going.w, going.h, 0, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, null);
    } else if (row >= 0) {
      Slot s = slot[next]; Wall g = going; glBindTexture(GL_TEXTURE_2D, s.tex);
      if (g.format != 0) { while (glGetError() != 0) { } glCompressedTexImage2D(GL_TEXTURE_2D, 0, g.format, g.w, g.h, 0, g.pix.remaining(), g.pix); int e = glGetError(); if (e != 0) { Log.e("Scene", "wallpaper upload error " + e); if (e == GL_INVALID_ENUM && astc) { astc = false; /* it says it can, but it can't: ordinary pictures from now on */ new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { Walls w = Walls.me; if (w != null) w.again(); }, 400); } } row = g.h; }
      else { int n = cur < 0 ? g.h - row : Math.min(STRIP, g.h - row); g.pix.position(row * g.w * 2); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, row, g.w, n, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, g.pix); row += n; }
      if (row >= g.h) {
        s.has = g.deep != null; s.cut = g.cut; if (s.has) { smooth(s.deep); GLUtils.texImage2D(GL_TEXTURE_2D, 0, g.deep, 0); } if (g.blur != null) { smooth(s.blur); GLUtils.texImage2D(GL_TEXTURE_2D, 0, g.blur, 0); }
        if (s.points != 0) glDeleteBuffers(2, new int[]{s.points, s.index}, 0); Mesh m = g.mesh == null ? new Mesh(null, 0, 0) : g.mesh; s.points = buffer(GL_ARRAY_BUFFER, m.points, m.size * 8); s.index = buffer(GL_ELEMENT_ARRAY_BUFFER, m.index, m.count * 2); s.count = m.count; if (s.life != 0) glDeleteBuffers(1, new int[]{s.life}, 0); s.life = 0; s.lights = 0; if (g.life != null) { s.life = buffer(GL_ARRAY_BUFFER, floats(g.life), g.life.length * 4); s.lights = g.life.length / Life.N; }
        row = -1; going = null; if (cur < 0 || g.same) { cur = next; mix = 1; } else mix = 0;
      }
    } else if (mix < 1) { mix = Math.min(1, mix + dt / 1.5f); if (mix >= 1) cur = next; }
    boolean cuts = cur >= 0 && slot[cur].cut && mix >= 1; cutA = to(cutA, cuts ? 1 : 0, 1 - (float) Math.exp(-dt * (cuts ? 3 : 9)));
    Album al = albumIn; if (al != null) { albumIn = null; System.arraycopy(al.table, 0, lutTo, 0, lutTo.length); System.arraycopy(al.halo, 0, haloTo, 0, haloTo.length); shift = mus < .01f ? .999f : 0; }
    Bitmap a = coverIn; if (a != null) { coverIn = null; int n = artCur == 0 ? 1 : 0; smooth(art[n]); GLUtils.texImage2D(GL_TEXTURE_2D, 0, a, 0); flip = artCur < 0 || mus < .5f ? 1 : 0; artCur = n; }
    if (flip < 1) flip = Math.min(1, flip + dt / .8f);
    float[] sp = sparkIn; if (sp != null) { sparkIn = null; if (sparks != 0) glDeleteBuffers(1, new int[]{sparks}, 0); sparks = buffer(GL_ARRAY_BUFFER, floats(sp), sp.length * 4); sparkN = sp.length / 5; }
  }
  private void set(Prog p, float t, float closer) { glUseProgram(p.id); p.f("zo", zo[0] * closer, zo[1] * closer, zo[2], zo[3]); p.f("t", t); p.f("fade", fade); p.f("dim", dim); p.f("rays", .10f); p.f("bolt", bolt); p.f("open", open); p.f("tint", tint[0], tint[1], tint[2]); p.f("haze", haze[0], haze[1], haze[2], haze[3]); p.f("off", offX, offY); p.f("lt", lx, lyy, ls, lr); p.f("live", Math.min(1, depth)); }
  private void net(Slot s) { bind(0, s.tex); mesh(s); } private void mesh(Slot s) { glBindBuffer(GL_ARRAY_BUFFER, s.points); glEnableVertexAttribArray(1); glVertexAttribPointer(0, 2, GL_UNSIGNED_SHORT, true, 8, 0); glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, 8, 4); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, s.index); glDrawElements(GL_TRIANGLES, s.count, GL_UNSIGNED_SHORT, 0); glDisableVertexAttribArray(1); }
  private int deep(Slot s) { return s.has ? s.deep : flat; }
  private void wallpaper(float t) {
    if (filmSlot == cur && filmed != null) { set(filmed, t, 1); glUniformMatrix4fv(filmed.u("st"), 1, false, filmAt, 0); glActiveTexture(GL_TEXTURE0); glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, filmTex); mesh(slot[cur]); } else { set(wall, t, 1); net(slot[cur]); } if (mix >= 1) return; set(swapping, t, 1 - .11f * (1 - mix) * (1 - mix)); swapping.f("k", mix * mix * (3 - 2 * mix)); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); net(slot[next]); glDisable(GL_BLEND);
  }
  /** The small lights and the mist that belong to this picture. */
  private void life(float t) {
    Slot s = slot[cur]; if (s.lights == 0) return; glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); glUseProgram(live.id); live.f("zo", zo[0], zo[1], zo[2], zo[3]); live.f("off", offX, offY); live.f("t", t); live.f("fade", fade); live.f("al", lifeA * dim * Math.min(1, open)); live.f("wide", vw);
    glBindBuffer(GL_ARRAY_BUFFER, s.life); glEnableVertexAttribArray(1); glEnableVertexAttribArray(2); glVertexAttribPointer(0, 4, GL_FLOAT, false, 40, 0); glVertexAttribPointer(1, 4, GL_FLOAT, false, 40, 16); glVertexAttribPointer(2, 2, GL_FLOAT, false, 40, 32); glDrawArrays(GL_POINTS, 0, s.lights); glDisableVertexAttribArray(1); glDisableVertexAttribArray(2); glDisable(GL_BLEND);
  }
  private void character(float t, float x, float y, float w, float h, float a) {
    if (cur < 0 || cutA * a < .01f || mus > .5f) return; float k = vw / (float) W; int sx = Math.max(0, (int) (x * k)), sy = Math.max(0, (int) (vh - (y + h) * k)); glEnable(GL_SCISSOR_TEST); glScissor(sx, sy, (int) Math.ceil(w * k), (int) Math.ceil(h * k));
    set(cut, t, 1); cut.f("al", cutA * a); bind(1, deep(slot[cur])); net(slot[cur]); glDisable(GL_SCISSOR_TEST);
  }
  private int softWas, ticks;
  /** Only when the background really looks different, because every change of target costs the chip time. */
  private void soften() {
    int now = ((Float.floatToIntBits(dim) * 31 + Float.floatToIntBits(open)) * 31 + Float.floatToIntBits(mix)) * 31 + Float.floatToIntBits(mus); now = (now * 31 + cur * 7 + (mix < 1 ? next : 9)) * 31 + (mus > .001f ? ticks / 3 : 0); if (now == softWas) return; softWas = now;
    glBindFramebuffer(GL_FRAMEBUFFER, softFbo); glViewport(0, 0, BW, BH); glClearColor(.02f, .024f, .035f, 1); glClear(GL_COLOR_BUFFER_BIT); glUseProgram(soft.id); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); glBindBuffer(GL_ARRAY_BUFFER, quad); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0); soft.f("st", .012f, .02f);
    float lit = Math.min(1, dim * 1.1f) * Math.min(1, open); if (cur >= 0 && mus < 1) { bind(0, slot[cur].blur); soft.f("al", lit); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); if (mix < 1) { bind(0, slot[next].blur); soft.f("al", mix * lit); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); } }
    if (mus > .001f) { bind(0, flowTex); soft.f("al", mus * .85f); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); } glBindFramebuffer(GL_FRAMEBUFFER, 0);
  }
  private void upload(int unit, int tex, int w, int h, byte[] now, byte[] to, float k) { bind(unit, tex); small.clear(); for (int i = 0; i < now.length; i++) { int a = now[i] & 255, b = to[i] & 255; int v = Math.round(a + (b - a) * k); small.put((byte) v); if (k >= 1) now[i] = to[i]; } small.position(0); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, small); }
  /** The silk. It drifts with the music, almost rests while it's paused, and a new song's colours pour in over a second. */
  private void flow(float t) {
    float dt = Math.min(.05f, t - flowAt); if (dt < 0) dt = .016f; flowAt = t; if (shift < 1) { shift = Math.min(1, shift + dt / 1.1f); float k = shift * shift * (3 - 2 * shift); upload(0, lut, Album.TW, Album.TH, lutNow, lutTo, k); upload(1, halo, Album.HALO, Album.HALO, haloNow, haloTo, k); }
    speed += ((playing ? 1 + 1.1f * beat : .16f) - speed) * (1 - (float) Math.exp(-dt * 2)); glide = (glide + dt * speed) % 7200; if (beat > .55f && ringAt > .5f) wave(beat * .7f); if (waveIn > 0 && ringAt > .35f) { ringAt = .12f; ringOn = waveIn; } waveIn = 0; ringAt += dt * 1.15f; ringOn *= (float) Math.exp(-dt * 1.9f);
    float g = glide, tau = 6.2831853f, ang = .68f + .3f * (float) Math.sin(g * .05f); for (int i = 0; i < 3; i++) { waves[i * 4] = (g * (.17f + .07f * i) + i * 2.1f) % tau; waves[i * 4 + 1] = (-g * (.14f + .06f * i) + i * 1.3f + .7f) % tau; waves[i * 4 + 2] = i == 0 ? 1.55f : i == 1 ? 2.9f : 5.1f; waves[i * 4 + 3] = (i == 0 ? .95f : i == 1 ? .8f : .5f) * (1 + .2f * beat); }
    place(t); glBindFramebuffer(GL_FRAMEBUFFER, fbo); glViewport(0, 0, FW, FH); glDisable(GL_BLEND); glUseProgram(flow.id); bind(1, halo); bind(0, lut); glUniform4fv(flow.u("w"), 3, waves, 0); flow.f("k", 2.4f * (float) Math.cos(ang), 2.4f * (float) Math.sin(ang), g * .26f % tau, g * .17f % tau); flow.f("o", where[0] / H, where[1] / H, where[2] / 2 / H, coverA * (.55f * (playing ? 1 : .75f) + .5f * beat)); flow.f("f", ringAt, ringOn, .42f * fu, (playing ? 1 : .8f) * (.58f + .36f * fu) * (1 + .14f * beat)); flow.f("s", ticks / 2 * .618034f % 1);
    glBindBuffer(GL_ARRAY_BUFFER, quad); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); glBindFramebuffer(GL_FRAMEBUFFER, 0);
  }
  private float flowAt;
  private void picture(float x, float y, float w, float h, float ry, float rx, float light, float alpha) {
    glUseProgram(pic.id); pic.f("box", x, y, w, h); pic.f("rot", ry, rx); pic.f("res", W, H); pic.f("mul", light, light, light, alpha); glBindBuffer(GL_ARRAY_BUFFER, quad); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
  }
  /** Where the cover is right now: middle and size. */
  private void place(float t) { float hx = W - 168 * d, hy = 206 * d; where[2] = (212 + 104 * fu - 76 * fu * ly) * d * (playing ? 1 + .006f * (float) Math.sin(t * 2.1f) + .03f * beat : .965f); where[0] = hx + ((222 - 46 * ly) * d - hx) * fu; where[1] = hy + ((270 - 58 * ly) * d - hy) * fu; }
  /** The cover glides between home and full screen, sways a little, and flips over when the song changes. */
  private void cover(float t, float dt) {
    if (artCur < 0) return; coverA = to(coverA, !stage && (dim > .9f || full) ? 1 : 0, 1 - (float) Math.exp(-dt * 9)); place(t); float s = where[2] * (370f / 290f), x = where[0], y = where[1];
    float e = flip * flip * (3 - 2 * flip), turn = (float) Math.PI * e; boolean old = turn < Math.PI / 2; float ry = (old ? turn : turn - (float) Math.PI) + (.05f + .05f * fu) * (float) Math.sin(t * .55f), rx = (.03f + .02f * fu) * (float) Math.cos(t * .43f);
    bind(0, art[flip < 1 && old ? 1 - artCur : artCur]); picture(x, y, s, s, ry, rx, 1, mus * coverA);
  }
  private void particles(float t) {
    float a = kindA * (.35f + .65f * dim) * Math.min(1, dim * 8) * (1 + .5f * beat) * Math.min(1, open); if (a < .02f) return; glUseProgram(dot.id); dot.f("t", t); dot.f("px", vw / (float) W); dot.f("al", a); dot.f("kind", kind == RAIN ? 1 : kind == PETAL ? 2 : 0); dot.f("par", -pan * .014f, -tilt * .01f); dot.f("zo", zo[0], zo[1], zo[2], zo[3]); dot.f("deep", mus > .5f ? 0 : depth > 0 ? 1 : 0); bind(1, cur >= 0 ? deep(slot[cur]) : flat); glActiveTexture(GL_TEXTURE0);
    glBlendFunc(GL_ONE, kind == PETAL ? GL_ONE_MINUS_SRC_ALPHA : GL_ONE);
    if (kind == EMBER) { dot.f("vel", .02f, -.085f); dot.f("sway", .018f); dot.f("size", 11 * d); dot.f("col", 1, .55f, .2f); }
    else if (kind == SNOW) { dot.f("vel", .008f, .07f); dot.f("sway", .02f); dot.f("size", 10 * d); dot.f("col", .95f, .97f, 1); }
    else if (kind == RAIN) { dot.f("vel", -.05f, 1.15f); dot.f("sway", 0); dot.f("size", 26 * d); dot.f("col", .75f, .87f, 1); }
    else if (kind == PETAL) { dot.f("vel", .035f, .055f); dot.f("sway", .035f); dot.f("size", 13 * d); dot.f("col", 1, .72f, .80f); }
    else { dot.f("vel", .003f, -.014f); dot.f("sway", .025f); dot.f("size", 13 * d * (1 + .5f * beat)); dot.f("col", tint[0], tint[1], tint[2]); }
    points(dots, kind == PETAL ? 44 : DOTS); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
  }
  private void points(int buf, int n) { glBindBuffer(GL_ARRAY_BUFFER, buf); glEnableVertexAttribArray(1); glVertexAttribPointer(0, 4, GL_FLOAT, false, 20, 0); glVertexAttribPointer(1, 1, GL_FLOAT, false, 20, 16); glDrawArrays(GL_POINTS, 0, n); glDisableVertexAttribArray(1); }

  // ---- the menus
  private final int[] del = new int[1]; private float time; private final Batch.Stop stop = this::between;
  /** Hands one picture or shape to the graphics chip. Returns how big it was. */
  private int send(Layers.Tex x) {
    Bitmap b = x.up; if (b == null) return 0; Layers.Sheet s = x.sheet; int n = b.getByteCount();
    if (s == null) { int id = texture(); GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); x.id = id; } else { if (s.id == 0) { int id = texture(); glTexImage2D(GL_TEXTURE_2D, 0, GL_ALPHA, s.w, s.h, 0, GL_ALPHA, GL_UNSIGNED_BYTE, null); s.id = id; } else glBindTexture(GL_TEXTURE_2D, s.id); GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, x.x - 1, x.y - 1, b); }
    x.up = null; if (x.own) b.recycle(); return n;
  }
  private void menus(float t) {
    for (Object o; (o = gone.poll()) != null; ) { if (o instanceof SurfaceTexture) { if (o == filmIn) filmDone = true; else ((SurfaceTexture) o).release(); continue; } if (o instanceof Layers.Sheet) { Layers.Sheet s = (Layers.Sheet) o; del[0] = s.id; s.id = 0; } else { Layers.Tex x = (Layers.Tex) o; x.up = null; del[0] = x.id; x.id = 0; } if (del[0] != 0) glDeleteTextures(1, del, 0); }
    glActiveTexture(GL_TEXTURE0); int budget = 1_600_000; boolean ready = true; Layers.Frame f = show; for (int i = 0, n = f.n * 3; i < n; i++) { Layers.Tex x = f.tex[i]; if (x == null || x.up == null) continue; if (budget > 0) budget -= send(x); else ready = false; }
    while (budget > 700_000) { Layers.Tex x = warm.poll(); if (x == null) break; if (x.up != null) budget -= send(x); } time = t; batch.draw(f, t, softTex, ready, W, H, stop);
  }
  /** Things that are not flat menu pieces but have to be drawn between them. */
  private void between(Layers.Frame f, int i) {
    int k = i * Layers.F; if (f.kind[i] == Layers.CUT) { character(time, f.f[k], f.f[k + 1], f.f[k + 2], f.f[k + 3], f.f[k + 4]); return; } if (sparkN == 0 || sparkK < 0) return;
    glUseProgram(spark.id); spark.f("k", sparkK); spark.f("wr", sparkW); spark.f("out_", sparkOut); int c2 = second; spark.f("col2", (c2 >> 16 & 255) / 255f, (c2 >> 8 & 255) / 255f, (c2 & 255) / 255f); spark.f("t", time); spark.f("size", 3.4f * d); spark.f("col", tint[0], tint[1], tint[2]); glBlendFunc(GL_ONE, GL_ONE); points(sparks, sparkN); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
  }
}
