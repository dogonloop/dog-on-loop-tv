package com.dogonloop.playerone;
import java.nio.*;
import java.util.*;
/** The highlight around the selected app. Every world has its own: lightning, flames, ink, ice and so on. Drawn once per frame. */
final class Rings {
  static final int SOFT = 0, ELECTRIC = 1, FLAME = 2, CHAKRA = 3, GLITCH = 4, INK = 5, NEON = 6, MAGIC = 7, CARDS = 8, TECH = 9, FROST = 10, WEB = 11, WAVE = 12, VINE = 13, MOON = 14, SAW = 15;
  static final String[] NAMES = {"soft", "electric", "flame", "chakra", "glitch", "ink", "neon", "magic", "cards", "tech", "frost", "web", "wave", "vine", "moon", "saw"};
  /** How far a highlight reaches past the box of RING, in layout units. */
  static final float REACH = 27;
  static int at(String name) { return Math.max(0, Arrays.asList(NAMES).indexOf(name)); }

  static final String V = "attribute vec3 p;attribute vec4 uv;uniform vec2 res;varying highp vec2 q;void main(){q=uv.xy;gl_Position=vec4((p.x*res.x-1.)*p.z,(1.-p.y*res.y)*p.z,0.,p.z);}";

  /** For all: s is the distance from the edge and n the way around it, both in layout units; v goes around from 0 to 1, f fades out before the box ends, z keeps the place of the app's name calm. */
  private static final String TOP = "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n"
    + "uniform sampler2D a;uniform vec3 c,c2;uniform float al,r,px,t;uniform vec2 hs;varying vec2 q;float s,v,n,f,z;"
    + "void edge(float o){vec2 p=abs(q),i=hs-r,b=max(p-i,0.);s=(length(b)-r)/px;float k=1.5708*(r+o*px),w=min(p.x,i.x)+k*b.x/(b.x+b.y+.01)+i.y-min(p.y,i.y),l=i.x+i.y+k;w=q.y<0.?w:2.*l-w;v=(q.x<0.?4.*l-w:w)/(4.*l);n=4.*l/px;f=clamp(1.-s/27.,0.,1.);z=q.y<0.?smoothstep(34.,62.,p.x/px):1.;}"
    + "float line(float m,float h){return clamp(.5+(h-abs(s-m))*px,0.,1.);}";

  private static final String SOFT_F = "void main(){edge(0.);float l=line(-1.15,1.15),m=.5+.5*cos(6.2832*(v-t*.045));m*=m;m*=m;float g=s>0.?exp(-s*.28)*.42+f*f*f*(.10+.18*m):0.;"
    + "vec3 k=mix(c,c2,.5-.5*cos(6.2832*(v+t*.02)));gl_FragColor=vec4(k*(l+g*(1.-l))+l*m*.45,l)*al;}";

  /** Two bolts crawl around the edge. The second look at the noise gives their slope, so steep parts stay as thin as flat ones. */
  private static final String ELECTRIC_F = "void main(){edge(3.);vec2 u=vec2(v*3.+t*.02,t*.11);vec4 x=texture2D(a,u),y=texture2D(a,u+vec2(.0156,0.));"
    + "vec2 h=vec2(x.b*13.-2.5,x.r*9.+x.a*4.-2.),e=(vec2(y.b*13.-2.5,y.r*9.+y.a*4.-2.)-h)*192./n,d=abs(s-h)/sqrt(1.+e*e);"
    + "vec2 m=clamp(vec2(sin(6.2832*v*2.-t*.8)+sin(6.2832*v*3.+t*.5),sin(6.2832*v*2.+t*.6+2.)+sin(6.2832*v*5.-t*.9))+.1,0.,1.)*(.3+.7*z);"
    + "vec2 b=clamp(1.2-d*px*.7,0.,1.)*m,g=m*.6/(1.+d*d*1.1)*f;float l=line(-1.15,1.15),o=s>0.?1.:0.,w=s>0.?exp(-s*.22)*.4*f:0.;"
    + "vec3 k=c*(g.x+w)+c2*g.y*1.3+b.x*mix(c,vec3(1.),.7)+b.y*mix(c2,vec3(1.),.45);gl_FragColor=vec4(k*o*(1.-l)+(c+.5*(m.x*exp(-abs(h.x))+m.y*exp(-abs(h.y))))*l,l)*al;}";

  /** Flat painted tongues of fire in three colours, as in old Japanese prints. They always rise. */
  private static final String FLAME_F = "void main(){edge(0.);vec2 p=q/px;float up=clamp(.5-.5*q.y/hs.y,0.,1.),h=(3.5+13.5*up)*(.45+.55*z)*(.3+.7*al);"
    + "float x=texture2D(a,p*vec2(.0155,.0068)+vec2(.02*sin(p.y*.06+t*1.3),t*.15)).r*.6+texture2D(a,p*vec2(.027,.0135)+vec2(.37,t*.28)).g*.4;x=x*1.9-.55-s/h;"
    + "vec3 k=mix(c2,c,smoothstep(.13,.21,x));k=mix(k,mix(c,vec3(1.,.98,.9),.55),smoothstep(.50,.58,x));float l=line(-1.15,1.15),o=s>0.?1.:0.,m=smoothstep(0.,.07,x)*o,g=o*(exp(-s*.13)*.5*f)*(.35+.65*up);"
    + "gl_FragColor=vec4(mix(c2*g*(1.-m)+k*m,mix(c,vec3(1.),.35),l),max(m*.94,l))*al;}";

  /** Three ribbons of light wound into a rope that keeps turning. The ones in front are bright, the ones behind take the second colour. */
  private static final String CHAKRA_F = "void main(){edge(6.);vec4 x=texture2D(a,vec2(v*2.-t*.02,t*.015)),y=texture2D(a,vec2(v*4.-t*.09,s*.022-t*.02));float o=6.2832*v*7.-t*1.1+x.r*4.,w=(2.6+4.*x.g)*(.45+.55*z);vec3 k=vec3(0.);float m=0.;"
    + "for(int i=0;i<3;i++){float e=o+float(i)*2.0944,d=.5+.5*cos(e),h=abs(s-6.-w*sin(e)-1.2*sin(e*2.)),b=clamp((.5+1.1*d-h)*px*.6+.4,0.,1.)*(.35+.65*d);k=mix(k,mix(c2,mix(c,vec3(1.),.45*d),d),b);k+=mix(c2,c,d)*exp(-h*.75)*.28*(.3+.7*d);m=max(m,b);}"
    + "float l=line(-1.15,1.15),o1=s>0.?1.:0.,g=exp(-s*.16)*(.12+.8*smoothstep(.5,.95,y.g))*f;gl_FragColor=vec4(mix((k+c*g*(1.-m))*o1,c,l),max(m*.75*o1,l))*al;}";

  /** The two colours slip apart, and now and then a few slices jump. */
  private static final String GLITCH_F = "float sd(vec2 p){vec2 e=abs(p)-hs+r;return(length(max(e,0.))+min(max(e.x,e.y),0.)-r)/px;}"
    + "void main(){vec2 p=q/px;float k=floor(t*11.),on=step(1.2,sin(t*.9)+sin(t*2.3)),z=q.y<0.?smoothstep(34.,62.,abs(p.x)):1.;vec4 x=texture2D(a,(vec2(floor(p.y/6.),k)+.5)/64.),y=texture2D(a,(floor(p/vec2(13.,3.))+vec2(k*7.,k*3.)+.5)/64.);"
    + "float dx=on*step(.62,x.a)*(fract(x.a*9.)-.5)*22.,s1=sd(q+px*vec2(dx+1.1,0.)),s2=sd(q+px*vec2(dx-1.1,0.)),l1=clamp(.5+(1.15-abs(s1+1.15))*px,0.,1.),l2=clamp(.5+(1.15-abs(s2+1.15))*px,0.,1.);"
    + "float s0=min(s1,s2),g=s0>0.?exp(-s0*.2)*.5*clamp(1.-s0/27.,0.,1.)*(.55+.45*step(.5,fract(p.y*.5))):0.,j=step(.962-.05*on,y.a)*step(1.5,s0)*step(s0,16.)*step(.5,z);"
    + "vec3 h=mix(c,c2,step(.5,fract(y.a*40.)));gl_FragColor=vec4((c*l1+c2*l2)+(mix(c,c2,.5+.5*sin(p.x*.02+t))*g+h*j*.75)*(1.-max(l1,l2)),max(l1,l2))*al;}";

  /** One long brush stroke that is always being painted again: wet at the brush, dry and streaky where it began. Signed with a small seal. */
  private static final String INK_F = "void main(){edge(2.);float b=fract(t/28.-v),u=smoothstep(0.,.022,b);vec4 x=texture2D(a,vec2(v*4.,.3)),y=texture2D(a,vec2(v,s*.0156+.2));float k=y.a*.55+y.b*.45,j=x.r-.5;"
    + "float h=(2.+6.5*(1.-.5*b)*smoothstep(1.,.85,b)*(.5+.5*z)+3.2*j+1.6*(x.b-.5)+2.5*exp(-b*30.))*u,m=clamp(.5+(h-s)*px*.6,0.,1.),d=smoothstep(b*.72-.12,b*.72+.10,k+(1.-s/max(h,.1))*.25);m*=mix(1.,d,smoothstep(.06,.4,b));"
    + "float w=clamp(.5+(h*.8+1.6+3.*(y.g-.5)-s)*px*.5,0.,1.)*u*.85,l=line(-.9,.9),o=s>-2.3?1.:0.;m*=o;w*=o*smoothstep(1.,.9,b);"
    + "vec2 p=q/px-vec2(hs.x/px-26.,hs.y/px+7.5),e=abs(p)-4.6;float g=clamp(.5-(length(max(e,0.))+min(max(e.x,e.y),0.)-.9+(x.r-.5)*1.2)*px,0.,1.),i=abs(p.x)<2.6&&(abs(p.y+1.6)<.45||abs(p.y-.2)<.45||abs(p.y-2.)<.45&&p.x<.8)||abs(p.x-.8)<.45&&abs(p.y)<2.4?.0:1.;"
    + "vec3 y1=mix(mix(c2*.75*w,c*(.80+.28*k),m),mix(c,vec3(1.),.15),l);float a1=max(max(w*.8,m),l);gl_FragColor=vec4(mix(y1,mix(vec3(1.,.95,.88),c2,i),g),max(a1,g))*al;}";

  /** Two glass tubes, a thick one and a thin one, with a loose contact somewhere. */
  private static final String NEON_F = "void main(){edge(2.);float k=.5+.25*(q.x/hs.x+q.y/hs.y)+.25*sin(t*.35),d=abs(s-2.4),e=abs(s-8.5);vec3 a1=mix(c,c2,smoothstep(.25,.75,k)),a2=mix(c2,c,smoothstep(.25,.75,k));"
    + "float w=abs(fract(v-.13)-.5)*n,z1=smoothstep(1.2,2.4,w),fl=1.-.6*step(.965,fract(t/13.))*step(.5,fract(t*11.))*step(abs(v-.3),.1);"
    + "float b=clamp(1.7-d,0.,1.)*z1*fl,i=clamp(1.-d/1.5,0.,1.)*z1*fl,g=(exp(-d*.24)*.55+f*f*.12)*fl,h=clamp(.9-e,0.,1.),u=exp(-e*.5)*.3,m=.45+.55*pow(.5+.5*cos(6.2832*(v+t*.08)),3.),l=line(-1.6,.7);"
    + "vec3 o=a1*(b+g*(1.-b))+vec3(1.)*i*.75+a2*(h+u)*m*(.4+.6*z)*f;gl_FragColor=vec4(mix(o*step(-2.3,s),a1*.75,l),max(l,b*.8))*al;}";

  /** A spark flies around the card and leaves golden dust behind that twinkles, drifts away and goes out. */
  private static final String MAGIC_F = "void main(){edge(4.);float b=fract(t/8.-v),u=(b>.5?b-1.:b)*n,h=4.5+2.5*sin(6.2832*v*3.+t*.5),e=s-h,k=floor(n/5.+.5);vec2 g=vec2(v*k,(s-b*9.)/5.),i=floor(g);"
    + "float x=texture2D(a,(i+.5)/64.).a;vec2 p=(fract(g)-.5-.55*(vec2(fract(x*7.13),fract(x*23.7))-.5))*5.;float w=.5+.5*sin(t*(1.5+4.*fract(x*51.))+x*60.),o=s>0.?1.:0.;"
    + "float d=clamp(1.3-length(p)*(.75+1.1*x),0.,1.)*w*w*(exp(-b*2.6)*1.4+.12)*f*step(.3,x)*(.3+.7*z);"
    + "float a1=exp(-b*7.)*exp(-e*e/(1.5+50.*b))*.75,a2=1.6/(1.+(u*u+e*e)*.7)+exp(-abs(u)*.35-e*e*3.)+exp(-abs(e)*.35-u*u*3.),l=line(-1.15,1.15),m=u<0.?exp(u*.12):exp(-b*4.);"
    + "vec3 y=c*(a1+d*1.2+exp(-s*.25)*(.18+.5*m)*f)+c2*a1*.3+(a2+d*.6)*mix(c,vec3(1.),.7)*f;gl_FragColor=vec4(y*o*(1.-l)+mix(c,vec3(1.),m*.7)*(.72+.28*m)*l,l)*al;}";

  /** Hearts, spades, diamonds and clubs march around the table; a light runs over them. */
  private static final String CARDS_F = "float hd(vec2 p){p.x=abs(p.x);vec2 e=p-vec2(.25,.75),g=p-vec2(0.,1.),h=p-.5*max(p.x+p.y,0.);return p.x+p.y>1.?length(e)-.3536:sqrt(min(dot(g,g),dot(h,h)))*sign(p.x-p.y);}"
    + "void main(){edge(7.);float k=4.*floor(n/84.+.5),x=v*k-t*.18,i=mod(floor(x),4.);vec2 p=vec2((fract(x)-.5)*n/k,s-7.)/4.2,b=abs(p);float st=max(b.x-.10-.22*max(0.,-p.y-.45),abs(p.y+.65)-.36);"
    + "float d1=hd(vec2(p.x*.6,p.y*.6+.55))/.6,d2=min(hd(vec2(p.x*.6,.62-p.y*.6))/.6,st),d3=(b.x*1.3+b.y-1.)*.61,d4=min(min(length(p-vec2(0.,.45)),length(vec2(b.x-.46,p.y+.18)))-.42,st);"
    + "float d=i<.5?d1:i<1.5?d2:i<2.5?d3:d4,m=clamp(.5-d*4.2*px,0.,1.),w=pow(.5+.5*cos(6.2832*(v-t*.07)),4.),l=line(-1.15,1.15),o=s>0.?1.:0.;vec3 h=mod(i,2.)<.5?c:c2;"
    + "float g=o*(exp(-s*.2)*.5+f*f*f*.25*w);m*=o*z;vec3 y=c*(g+line(1.6,.3)*.6*o)+c*.35*exp(-max(d,0.)*3.)*z*o*(.25+w);gl_FragColor=vec4(mix(mix(y,h*(.68+.32*w)+w*.2,m),mix(c,vec3(1.),w*.5),l),max(m,l))*al;}";

  /** A thin instrument dial: long marks, a scale, corner brackets and one mark that travels. */
  private static final String TECH_F = "float dash(float k,float w,float o){return clamp(.5+(w-abs(fract(v*k+o)-.5)*n/k)*px,0.,1.);}"
    + "void main(){edge(4.);vec2 p=(hs-abs(q))/px,y=abs(q)/px;float o=s>0.?1.:0.,l=line(-1.5,.75),w=smoothstep(-.1,.7,sin(6.2832*(v*2.-t*.05)));"
    + "float m1=line(3.4,.4)*dash(12.,19.,t*.01)*(.55+.45*w),m2=line(7.,1.1)*dash(96.,.35,.5)*w*z,m3=line(7.7,1.8)*dash(16.,.45,.5)*w*z,m4=line(3.4,1.)*step(max(p.x,p.y),13.),m5=line(3.4,1.)*dash(1.,8.,-t*.06);"
    + "float m6=step(y.y,(s-5.5)*.8)*step(s,9.)*step(p.x,0.);vec3 k=c*(max(m1,m4)+m2*.7+m3)+c2*(m5+m6*.9)+c*(exp(-s*.25)*.3*f);float m=clamp(max(max(m1,m4),max(m5,m6)),0.,1.)*o;"
    + "gl_FragColor=vec4(mix(k*o,c,l),max(l,m*.9))*al;}";

  /** Snow lies on top, icicles hang below, and now and then a drop falls. */
  private static final String FROST_F = "void main(){edge(0.);vec2 p=q/px,h=hs/px;float w=abs(p.x),o=s>0.?1.:0.,l=line(-1.15,1.15),nx=smoothstep(h.x+1.,h.x-13.,w),m=.5+.5*cos(6.2832*(v-t*.05));m*=m*m;"
    + "float top=(3.6+1.5*sin(p.x*.121+1.)+1.1*sin(p.x*.273+2.)+.5*sin(p.x*.61))*nx*(.55+.45*z)*(.2+.8*al),y=-p.y-h.y+2.2*(1.-nx),a1=p.y<0.?clamp(.5+(top-y)*px*.7,0.,1.)*step(-1.5,y)*step(w,h.x):0.;"
    + "float u=p.x/8.5+37.,i=floor(u),k=texture2D(a,(vec2(i,11.)+.5)/64.).a,j=fract(k*17.3),x=(fract(u)-.5-.35*(j-.5))*8.5,d=p.y-h.y,g=(3.+18.*k*k)*nx*(.2+.8*al),e=1.-d/g,b=(1.1+1.5*j+.7*k)*sqrt(max(e,0.))*(.35+.65*e)+.3*smoothstep(2.,0.,d);"
    + "float a2=p.y>0.&&nx>.02?clamp(.5+(b-abs(x))*px*.8,0.,1.)*step(-1.5,d)*step(0.,e):0.,c1=clamp(1.-abs(x/b+.35)*2.6,0.,1.),fall=fract(t*(.05+.05*j)+k*7.),y2=d-g-60.*max(fall-.8,0.);"
    + "float dr=p.y>0.?clamp(.5+(.85*smoothstep(.5,.8,fall)-length(vec2(x,y2*(fall>.8?.75:1.))))*px,0.,1.)*step(.45,k)*f*nx:0.,fr=o*exp(-s*.55)*(.55+.45*texture2D(a,p*.031).b);"
    + "vec3 ic=mix(mix(c*.62,vec3(1.),.18),vec3(1.),clamp(c1*.85+m*.35+.35*e,0.,1.)),sn=mix(mix(c,vec3(1.),.35),vec3(1.),smoothstep(-.5,2.6,y));vec3 g1=c*(exp(-s*.16)*.30+f*f*f*.12*m)*o+mix(c,vec3(1.),.4)*fr*.45;"
    + "vec3 y1=mix(mix(g1,ic,a2*.86),sn,a1)+dr*mix(c,vec3(1.),.6);gl_FragColor=vec4(mix(y1,mix(mix(c,vec3(1.),.45),vec3(1.),m),l*(1.-a1)),max(max(a1,a2*.80),max(dr*.7,l)))*al;}";

  /** Fine threads stretched over the four corners, with drops of light sliding along them. */
  private static final String WEB_F = "void main(){edge(0.);vec2 p=(abs(q)-hs+r)/px;float d=length(p),g=atan(p.y,p.x),k=(g+.35)/.38,e=abs(fract(k)-.5),w=smoothstep(-.62,-.2,g)*smoothstep(2.19,1.77,g),o=s>0.?1.:0.;"
    + "float x=(.5-e)*.38*d,sag=.5-.5*cos(6.2832*k),y=(d-r/px+sag*(.8+.12*s)+.25*sin(t*.9+q.x*.01))/5.2,h=(.5-abs(fract(y)-.5))*5.2,i=.5+.5*cos(6.2832*(v-t*.05));i*=i*i;"
    + "float m=max(clamp(.5+(.34-x)*px,0.,1.),clamp(.5+(.3-h)*px,0.,1.)*step(.6,y))*w*f*o*(.4+.6*smoothstep(26.,8.,s))*(.25+.75*al);"
    + "float l=line(-1.15,1.15),b=o*(exp(-s*.25)*.4*f+f*f*f*.12*i);gl_FragColor=vec4(mix(mix(c*b,mix(vec3(1.),c2,.3),m*(.6+.4*i)),c+i*.3,l),max(m*.6,l))*al;}";

  /** Water as on old woodcuts: three rows of leaning waves with white, clawed crests roll around the card. */
  private static final String WAVE_F = "vec3 cr(vec3 o){o+=.75*sin(o);o=.5+.5*cos(o);return o*o;}"
    + "void main(){edge(4.);float o=6.2832*v,i=s>0.?1.:0.,y=(.42+.58*z)*(.4+.6*al);vec3 k=cr(vec3(15.,12.,9.)*o+t*vec3(-.8,-.62,-.45)+vec3(0.,1.,2.)),h=(vec3(1.8,3.6,5.6)+vec3(4.2,6.,8.)*k+k*1.5*abs(sin(vec3(62.,50.,41.)*o-t*.4)))*y;"
    + "vec3 m=clamp(.5+(h-s)*px*.7,0.,1.)*i,e=clamp(.5+((.35+.75*k)-abs(s-h+.4))*px*.7,0.,1.)*i;float l=line(-1.15,1.15);vec3 w=mix(c,vec3(1.),.82),g=c2*exp(-s*.15)*.45*f*i;"
    + "g=mix(g,c2*.42,m.z*.85);g=mix(g,w*.8,e.z*.8);g=mix(g,mix(c,c2,.72)*.85,m.y*.95);g=mix(g,w*.92,e.y);g=mix(g,mix(c,c2,.18),m.x);g=mix(g,vec3(1.),e.x);vec3 j=max(m*vec3(1.,.95,.85),e);gl_FragColor=vec4(mix(g,w,l),max(max(j.x,j.y),max(j.z,l)))*al;}";

  /** A climbing plant grows along the edge; its leaves move a little in the wind. */
  private static final String VINE_F = "void main(){edge(4.);float k=2.*floor(n/24.+.5),st=2.6+1.5*sin(6.2832*v*k*.25),u=v*k,i=floor(u),o=s>0.?1.:0.,w=.5+.5*cos(6.2832*(v-t*.05));w*=w*w;vec4 x=texture2D(a,(vec2(i,21.)+.5)/64.);"
    + "float od=mod(i,2.),g=.45+.75*od+.35*(x.a-.5)+.09*sin(t*1.1+i*1.7),L=(8.+7.*x.a)*(.35+.65*z)*(.3+.7*al),cs=cos(g),sn=sin(g);vec2 p=vec2((fract(u)-.12)*n/k,s-2.2),d=vec2(p.x*cs+p.y*sn,p.y*cs-p.x*sn);"
    + "float h=d.x/L,b=.30*L*4.*h*(1.-h)*(1.25-.5*h),m=clamp(.5+(b-abs(d.y+.6*sin(h*3.)))*px*.8,0.,1.)*step(0.,h)*step(h,1.)*o,rb=clamp(.5+(.22-abs(d.y+.6*sin(h*3.)))*px,0.,1.)*step(h,.85);"
    + "float bu=clamp(.5+(1.5+.6*x.a-length(vec2((fract(u)-.62)*n/k,s-5.5-3.*od)))*px,0.,1.)*step(.62,fract(x.a*5.3))*z*o,ls=line(st,.42)*o,l=line(-1.15,1.15);"
    + "vec3 y=c*(exp(-s*.2)*.32*f+f*f*f*.12*w)*o,lf=c2*(d.y>-.6*sin(h*3.)?1.:.72)*(.75+.35*h)+w*.22;y=mix(y,mix(c2,c,.25)*.8,ls);y=mix(y,mix(lf,mix(c2,vec3(1.),.45),rb*.7),m);y=mix(y,mix(c,vec3(1.),.2),bu);"
    + "gl_FragColor=vec4(mix(y,c+w*.25,l),max(max(m,ls),max(bu,l)))*al;}";

  /** The phases of the moon travel around the card on a thin orbit. */
  private static final String MOON_F = "void main(){edge(9.);float k=8.*floor(n/192.+.5),x=v*k-t*.05,i=mod(floor(x),8.),o=s>0.?1.:0.,l=line(-1.15,1.15),w=.5+.5*cos(6.2832*(v-t*.035));w*=w*w;vec2 p=vec2((fract(x)-.5)*n/k,s-10.);"
    + "float R=4.9,d=length(p),e=sqrt(max(R*R-p.y*p.y,0.)),h=cos(i*.7854)*e,b=(i<4.5?p.x-h:-h-p.x),m=clamp(.5+(R-d)*px,0.,1.)*z*o,u=clamp(.5+b*px*.6,0.,1.),g=texture2D(a,p*.022+i*.13).g,rm=clamp(.5+(.35-abs(d-R+.3))*px,0.,1.)*z*o;"
    + "float ob=line(10.,.25)*o*smoothstep(R+1.5,R+4.,d)*(.18+.5*w)*z;vec3 y=c*((exp(-s*.22)*.42+f*f*f*(.1+.16*w))*o+ob)+c*exp(-max(d-R,0.)*.45)*.22*z*o*f*(.5-.5*cos(i*.7854));"
    + "vec3 li=mix(c,vec3(1.),.45)*(.72+.36*g)+w*.12,dk=mix(c,c2,.5)*.13;y=mix(y,mix(dk,li,u),m);y=mix(y,mix(c,c2,.3)*.6,rm*(1.-u));gl_FragColor=vec4(mix(y,mix(c,vec3(1.),w*.4),l),max(m*.96,l))*al;}";

  /** The chain of a saw runs around the edge. */
  private static final String SAW_F = "void main(){edge(4.);float k=2.*floor(n/36.+.5),x=v*k-t*.22,i=floor(x),o=s>0.?1.:0.,l=line(-1.15,1.15),w=.5+.5*cos(6.2832*(v*2.-t*.06));w*=w*w;vec2 p=vec2((fract(x)-.5)*n/k,s);"
    + "float y=(.45+.55*z)*(.4+.6*al),h=9.5*y,tp=p.x+5.4,b=min(h*clamp(tp/5.2,0.,1.),h*clamp((5.8-tp)*1.6,0.,1.)),th=clamp(.5+(b-s)*px*.6,0.,1.)*o*step(0.,tp),q1=abs(p.x)-6.3;"
    + "float pl=clamp(.5+(2.1-length(vec2(max(abs(p.x)-4.6,0.),s-2.6)))*px,0.,1.)*o,rv=clamp(.5+(.8-length(vec2(abs(p.x)-4.6,s-2.6)))*px,0.,1.)*o,br=line(2.6,.7)*o;"
    + "vec3 st=mix(c2,vec3(1.),.55),g=c*(exp(-s*.18)*.45*f+f*f*f*.14*w)*o;g=mix(g,st*.35,br);g=mix(g,mix(st*.55,vec3(1.),clamp((s-h*.45)/h,0.,1.)*.8+w*.3),th);g=mix(g,st*(.5+.3*w),pl);g=mix(g,vec3(.06),rv);"
    + "gl_FragColor=vec4(mix(g,c+w*.2,l),max(max(th,pl),max(br,l)))*al;}";

  /** The fragment shader of a style. Same names as RING_F, plus t (seconds), c2 (second colour) and a (the noise). */
  static String f(int style) { return TOP + new String[]{SOFT_F, ELECTRIC_F, FLAME_F, CHAKRA_F, GLITCH_F, INK_F, NEON_F, MAGIC_F, CARDS_F, TECH_F, FROST_F, WEB_F, WAVE_F, VINE_F, MOON_F, SAW_F}[style]; }

  /** 64 by 64 noise that repeats without a seam. Red: big soft clouds, green: smaller ones, blue: jagged, alpha: pure chance. */
  static ByteBuffer noise() {
    int n = 64; byte[] o = new byte[n * n * 4]; float[] co = new float[n], f = new float[n * n]; for (int i = 0; i < n; i++) co[i] = (float) Math.cos(i * 2 * Math.PI / n); Random r = new Random(5);
    for (int k = 0; k < 3; k++) {
      Arrays.fill(f, 0); int top = new int[]{4, 9, 30}[k]; float fall = new float[]{1.2f, 1.1f, .8f}[k], sum = 0;
      for (int w = 0; w < 48; w++) { int x = r.nextInt(2 * top + 1) - top, y = r.nextInt(2 * top + 1) - top, p = r.nextInt(n); if (x == 0 && y == 0) continue; float m = (float) Math.pow(x * x + y * y, -fall / 2); sum += m * m / 2; for (int i = 0; i < n * n; i++) f[i] += m * co[(x * (i % n) + y * (i / n) + p) & 63]; }
      sum = (float) Math.sqrt(sum); for (int i = 0; i < n * n; i++) o[i * 4 + k] = (byte) Math.round(255 / (1 + Math.exp(-1.7 * f[i] / sum)));
    }
    for (int i = 0; i < n * n; i++) o[i * 4 + 3] = (byte) r.nextInt(256); ByteBuffer b = ByteBuffer.allocateDirect(o.length); b.put(o); b.position(0); return b;
  }
}
