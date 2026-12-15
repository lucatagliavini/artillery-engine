import java.awt.*; import java.awt.event.*; import java.awt.geom.*; import java.awt.image.*; import java.io.File; import javax.imageio.ImageIO; import javax.swing.*; import java.util.*;
/** Prototipo usa e getta: marionetta di pezzi animata dal codice. */
public class Puppet {
 record Part(BufferedImage img,double px,double py,double sx,double sy){}   // perno nel ritaglio, scala
 record Pose(double lean,double head,double nU,double nE,double fU,double fE,double nT,double nK,double fT,double fK,double breath,double rot,boolean gun){}
 Part head,torso,upper,fore,thigh,shin,upperF,foreF,thighF,shinF;
 static final double LT=.80,LS=.80; // scala gambe
 static BufferedImage key(BufferedImage s){ int W=s.getWidth(),H=s.getHeight(); BufferedImage o=new BufferedImage(W,H,2); for(int y=0;y<H;y++)for(int x=0;x<W;x++){int p=s.getRGB(x,y),r=p>>16&255,g=p>>8&255,b=p&255; double m=Math.min(r,b)-g; double a=1-Math.max(0,Math.min(1,(m-25)/175.0)); if(a<=0.02)continue; if(a<1){ r=(int)Math.max(0,Math.min(255,(r-252*(1-a))/a)); g=(int)Math.max(0,Math.min(255,(g-3*(1-a))/a)); b=(int)Math.max(0,Math.min(255,(b-250*(1-a))/a)); int c=Math.min(Math.min(r,b),g+12); r=Math.min(r,Math.max(c,g+25)); b=Math.min(b,c);} o.setRGB(x,y,(int)(a*255)<<24|r<<16|g<<8|b);} return o; }
 static BufferedImage dark(BufferedImage i){BufferedImage o=new BufferedImage(i.getWidth(),i.getHeight(),2); for(int y=0;y<i.getHeight();y++)for(int x=0;x<i.getWidth();x++){int p=i.getRGB(x,y); o.setRGB(x,y,(p&0xff000000)|(int)((p>>16&255)*.74)<<16|(int)((p>>8&255)*.74)<<8|(int)((p&255)*.78));} return o;}
 static Part cut(BufferedImage k,int x0,int y0,int x1,int y1,double px,double py,double sx,double sy){ BufferedImage c=new BufferedImage(x1-x0,y1-y0,2); Graphics2D g=c.createGraphics(); g.drawImage(k,-x0,-y0,null); return new Part(c,px-x0,py-y0,sx,sy);} 
 static void ball(BufferedImage k,double cx,double cy,double w,double h,int rgb){Graphics2D g=k.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); g.setColor(new Color(rgb)); g.fill(new Ellipse2D.Double(cx-w/2,cy-h/2,w,h));}
 double wide=1; 
 Puppet(String f,String hf,int skin,double wide,int shirt,int pants) throws Exception { this.wide=wide; BufferedImage k=key(ImageIO.read(new File(f))), hk=hf==null?k:key(ImageIO.read(new File(hf)));
  head=hf==null?cut(hk,60,40,480,480,275,432,1,1):cut(hk,60,40,480,480,278,432,1,1); if(hf==null&&skin!=0)head=tint(head,skin);
  torso=tint(cut(k,560,40,980,490,770,440,wide,1),shirt);
  upper=tint(cut(k,1150,70,1390,460,1270,172,.9*Math.sqrt(wide),.92),shirt); BufferedImage fk=new BufferedImage(k.getWidth(),k.getHeight(),2); Graphics2D g=fk.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); g.drawImage(k,0,0,null); 
  BufferedImage hand=new BufferedImage(k.getWidth(),k.getHeight(),2); Graphics2D h=hand.createGraphics(); h.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); int sk=skin==0?0xCBCBCB:skin; h.setColor(new Color(0x4A2008)); h.fill(new Ellipse2D.Double(262-64,880-62,128,124)); h.setColor(sh(sk,.86)); h.fill(new Ellipse2D.Double(262-54,880-52,108,104)); h.setColor(new Color(sk)); h.fill(new Ellipse2D.Double(262-54,880-52,96,92));
  Part fp=cut(fk,180,570,360,930,264,668,.9*Math.sqrt(wide),.88); fp=tint(fp,skin); Graphics2D z=fp.img.createGraphics(); z.drawImage(hand,-180,-570,null); fore=new Part(fp.img,fp.px,fp.py,fp.sx,fp.sy);
  thigh=tint(cut(k,650,560,880,960,766,668,.86*wide,.88),pants); shin=tint(cut(k,1140,550,1420,960,1233,638,.88*Math.sqrt(wide),.82),pants);
  upperF=d(upper);foreF=d(fore);thighF=d(thigh);shinF=d(shin); }
 static Color sh(int c,double k){return new Color((int)((c>>16&255)*k),(int)((c>>8&255)*k),(int)((c&255)*k));}
 static Part tint(Part p,int c){ if(c==0)return p; BufferedImage i=p.img,o=new BufferedImage(i.getWidth(),i.getHeight(),2); for(int y=0;y<i.getHeight();y++)for(int x=0;x<i.getWidth();x++){int q=i.getRGB(x,y),r=q>>16&255,g=q>>8&255,b=q&255; if(Math.abs(r-b)<40&&g>90){double k=Math.min(1.1,g/203.0); r=(int)Math.min(255,(c>>16&255)*k);g=(int)Math.min(255,(c>>8&255)*k);b=(int)Math.min(255,(c&255)*k);} o.setRGB(x,y,(q&0xff000000)|r<<16|g<<8|b);} return new Part(o,p.px,p.py,p.sx,p.sy);}
 static Part d(Part p){return new Part(dark(p.img),p.px,p.py,p.sx,p.sy);} 
 static void put(Graphics2D g,Part p,AffineTransform at){ AffineTransform o=g.getTransform(); g.transform(at); g.scale(p.sx,p.sy); g.drawImage(p.img,AffineTransform.getTranslateInstance(-p.px,-p.py),null); g.setTransform(o);} 
 static AffineTransform tr(AffineTransform b,double x,double y,double deg){AffineTransform t=new AffineTransform(b); t.translate(x,y); t.rotate(-Math.toRadians(deg)); return t;}
 static final double TH=(880-668)*.88, SH=(945-638)*.82, UA=(378-172)*.92;
 /** Origine = anca, unita' = pixel del foglio. Restituisce la distanza anca-suolo. */
 double ground(Pose p){ return -18+Math.max(foot(p.nT,p.nK),foot(p.fT,p.fK)); }
 static double foot(double t,double k){double s=Math.toRadians(t-k); return TH*Math.cos(Math.toRadians(t))+Math.max(SH*Math.cos(s)-(-40)*0, SH*Math.cos(s)+(s>0?-30*Math.sin(s)*-1:-90*Math.sin(s)*1));}
 void draw(Graphics2D g,Pose p){ AffineTransform b=new AffineTransform(); 
  AffineTransform T=tr(b,0,0,-p.lean); T.scale(1-p.breath*.4,1+p.breath);
  AffineTransform fs=tr(T,98*wide,-256,p.fU+p.lean); AffineTransform fe=tr(fs,-12,UA,p.fE);
  put(g,foreF,fe); put(g,upperF,fs);
  leg(g,b,44*wide,p.fT,p.fK,thighF,shinF); leg(g,b,-42*wide,p.nT,p.nK,thigh,shin);
  put(g,torso,T); put(g,head,tr(T,12,-322,p.head));
  AffineTransform ns=tr(T,-100*wide,-250,p.nU+p.lean); AffineTransform ne=tr(ns,-12,UA,p.nE);
  if(p.gun){AffineTransform o=g.getTransform(); g.transform(ne); g.translate(0,195); g.setColor(new Color(0x2A2523)); g.fill(new RoundRectangle2D.Double(-34,-120,62,400,20,20)); g.setColor(new Color(0x9AA4AD)); g.fill(new RoundRectangle2D.Double(-22,-20,34,290,14,14)); g.setColor(new Color(0x8A5A32)); g.fill(new RoundRectangle2D.Double(-26,-108,46,100,14,14)); g.setTransform(o);} 
  put(g,fore,ne); put(g,upper,ns); }
 void leg(Graphics2D g,AffineTransform b,double x,double t,double k,Part th,Part sh){AffineTransform h=tr(b,x,-18,t); put(g,sh,tr(h,-10,TH,-k)); put(g,th,h);} 
 static double H=0; // altezza da fermo
 double height(){ return ground(idle(0))+322+358; }
 /** Disegna coi piedi in (x,y), altezza h px. */
 void at(Graphics2D g,double x,double y,double h,Pose p,boolean left,double lift){ double s=h/height(); int q=4; int w=(int)Math.ceil(h*2.4)*q; // supersampling
  BufferedImage im=new BufferedImage(w,w,BufferedImage.TYPE_INT_ARGB_PRE); Graphics2D c=im.createGraphics(); c.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR); c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  c.translate(w/2.0,w*.75); c.scale(s*q*(left?-1:1),s*q); double gr=ground(p); if(p.rot!=0){c.translate(0,-gr-60);c.rotate(Math.toRadians(p.rot));c.translate(0,60);} else c.translate(0,-gr); draw(c,p); c.dispose();
  BufferedImage z=im; while(z.getWidth()>w/q){BufferedImage n=new BufferedImage(z.getWidth()/2,z.getHeight()/2,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D r=n.createGraphics();r.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);r.drawImage(z,0,0,n.getWidth(),n.getHeight(),null);r.dispose();z=n;}
  g.drawImage(z,(int)Math.round(x-z.getWidth()/2.0),(int)Math.round(y-lift-z.getHeight()*.75),null); }
 static double sin(double a){return Math.sin(a);} 
 static Pose idle(double t){double s=sin(t*2.4); return new Pose(0,s*1.5,4+s*2,14,6-s*2,14,-4,3,8,5,.012*s,0,false);} 
 static Pose walk(double t){double p=t*8.5,a=sin(p); return new Pose(5,-a*1.5,-26*a,24,26*a,24,30*a,8+46*Math.max(0,Math.cos(p)),-30*a,8+46*Math.max(0,-Math.cos(p)),.01*sin(2*p),0,false);} 
 static Pose crouch(double t){double s=sin(t*2.4); return new Pose(16,10,30+s,60,30,60,74,118,58,112,0,0,false);} 
 static Pose aim(double t,double ang,boolean cr){Pose b=cr?crouch(t):idle(t); double w=sin(t*1.7)*(cr?1:4); return new Pose(b.lean,b.head+(ang-90)*.25,ang+w-12,12,ang+w-30,42,b.nT,b.nK,b.fT,b.fK,b.breath,0,true);} 
 static Pose jump(double t){double s=sin(t*10)*4; return new Pose(8,12,140+s,20,150-s,20,48,70,-12,38,0,0,false);} 
 static Pose blown(double t){ return new Pose(-12,-18+10*sin(t*9),150+35*sin(t*11),25+25*sin(t*13),110+40*sin(t*9+1),30,50+25*sin(t*10),35+25*sin(t*12),-30+25*sin(t*8+2),45,0,t*420%360+.01,false);} 
 static Pose cast(double u){double a=u<.45?lerp(10,-150,u/.45):u<.65?lerp(-150+360,80,(u-.45)/.2):lerp(80,10,(u-.65)/.35); double e=u<.45?lerp(14,70,u/.45):u<.65?lerp(70,8,(u-.45)/.2):14; return new Pose(u<.45?-10*u/.45:u<.65?14:14*(1-u)/.35,0,a,e,60,30,u<.45?-18:24,14,u<.45?20:-18,12,0,0,false);} 
 static Pose win(double t){double s=Math.abs(sin(t*6)); return new Pose(-3,10,165-12*s,20+20*s,160-12*s,20+20*s,6+26*s,8+50*s,10+26*s,10+50*s,0,0,false);} 
 static double lerp(double a,double b,double u){return a+(b-a)*Math.max(0,Math.min(1,u));}
 public static void main(String[] a) throws Exception { String M="resources/characters/base/mannequin.png",K="resources/characters/sistemisti_1/parts.png"; int sk=0xFDB27F; Puppet[] v={new Puppet(M,null,0,1,0,0),new Puppet(M,K,sk,1,0x7F9C6C,0x5B7FA8),new Puppet(M,K,sk,1.18,0x3F73C4,0x3F73C4),new Puppet(M,K,sk,.86,0xF08A2C,0x8C6A48)}; if(a[0].equals("sheet")) multi(v,a[1]); else window(v[Integer.parseInt(a[1])]); }
 static void multi(Puppet[] v,String out) throws Exception { BufferedImage o=new BufferedImage(1600,1120,1); Graphics2D g=o.createGraphics(); g.setColor(new Color(0x6FA3C8)); g.fillRect(0,0,1600,1120); Pose[] ps={idle(0),walk(.185),walk(0),aim(0,70,false),aim(0,125,false),crouch(0),win(.26),blown(.22)}; for(int r=0;r<v.length;r++)for(int i=0;i<ps.length;i++){int x=95+i*198,y=260+r*278; g.setColor(new Color(0x4C3A2A)); g.fillRect(x-90,y,185,4); v[r].at(g,x-8,y,225,ps[i],false,0); v[r].at(g,x+78,y,36,ps[i],false,0);} ImageIO.write(o,"png",new File(out)); }
 static void sheet(Puppet m,String out) throws Exception { BufferedImage o=new BufferedImage(1500,1000,1); Graphics2D g=o.createGraphics(); g.setColor(new Color(0x6FA3C8)); g.fillRect(0,0,1500,1000); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  Pose[] ps={idle(0),walk(0.185),walk(.0),walk(.28),aim(0,70,false),aim(0,125,false),crouch(0),aim(0,95,true),jump(0),cast(.42),cast(.62),win(0),win(.26),blown(.22)}; String[] ns={"fermo","passo A","passo B","passo C","mira giu'","mira su","abbassato","abbassato+mira","salto","lancio 1","lancio 2","esulta 1","esulta 2","sbalzato"};
  for(int i=0;i<ps.length;i++){int x=110+(i%7)*212,y=330+(i/7)*340; g.setColor(new Color(0x4C3A2A)); g.fillRect(x-100,y,200,4); m.at(g,x,y,230,ps[i],false,0); m.at(g,x+75,y,36,ps[i],false,0); g.setColor(Color.WHITE); g.drawString(ns[i],x-90,y+20);} 
  BufferedImage sh=ImageIO.read(new File(a0)); g.drawImage(sh.getSubimage(0,0,1280,720),0,700,1500,1000,500,100,1280,256,null); ImageIO.write(o,"png",new File(out)); }
 static String a0="logs/shots/rev.png";
 static void window(Puppet m) throws Exception { JFrame f=new JFrame("Prototipo marionetta"); Point mouse=new Point(900,300); double[] hit={-9}; BufferedImage bg=ImageIO.read(new File("resources/backgrounds/06_volcanic.png")),tx=null; long t0=System.nanoTime();
  JPanel p=new JPanel(){ protected void paintComponent(Graphics gg){ Graphics2D g=(Graphics2D)gg; g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); double t=(System.nanoTime()-t0)/1e9; int W=getWidth(),H=getHeight(),G=H-90; g.drawImage(bg,0,0,W,H,null); g.setColor(new Color(0x2B2420)); g.fillRect(0,G,W,90);
    String[] nm={"fermo","cammina","mira col mouse","abbassato","salto","lancio","esulta"}; int n=(int)(t/2.5)%nm.length; Pose[] seq={idle(t),walk(t),null,crouch(t),jump(t),cast((t%1.1)/1.1),win(t)};
    double hs=t-hit[0]; boolean air=hs<1.4; double lift=air?hs*(1.4-hs)*2.2:0;
    // grande
    int bx=230; boolean l=mouse.x<bx; m.at(g,bx,G,330,air?blown(hs):n==2?aim(t,ang(mouse,bx,G-215),false):seq[n],n==2&&l,lift*120); g.setColor(Color.WHITE); g.setFont(g.getFont().deriveFont(18f)); g.drawString(air?"sbalzato":nm[n],30,40); g.setFont(g.getFont().deriveFont(13f)); g.drawString("Mouse = mira   |   click = esplosione   |   a destra: dimensione di gioco (36 px) e zoom massimo (72 px)",30,H-20);
    for(int i=0;i<2;i++){int hh=i==0?36:72; double span=220,u=(t*(i==0?55:100))%(2*span); boolean left=u>span; double x=480+i*0+(left?2*span-u:u); int yy=G-(i==0?0:0); if(i==0){m.at(g,x,yy,hh,air?blown(hs):walk(t*1.1),left,lift*40);} else {double x2=800+(left?2*span-u:u); m.at(g,x2,yy,hh,air?blown(hs):walk(t*1.1),left,lift*70);} }
    int ax=1090; m.at(g,ax,G,36,air?blown(hs):aim(t,ang(mouse,ax,G-24),false),mouse.x<ax,lift*40); int cx=1180; m.at(g,cx,G,72,air?blown(hs):aim(t,ang(mouse,cx,G-48),true),mouse.x<cx,lift*70); } };
  p.setPreferredSize(new Dimension(1280,720)); MouseAdapter ma=new MouseAdapter(){public void mouseMoved(MouseEvent e){mouse.setLocation(e.getPoint());} public void mouseDragged(MouseEvent e){mouse.setLocation(e.getPoint());} public void mousePressed(MouseEvent e){hit[0]=(System.nanoTime()-t0)/1e9;}}; p.addMouseListener(ma);p.addMouseMotionListener(ma); f.add(p);f.pack();f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);f.setLocationRelativeTo(null);f.setVisible(true);f.toFront(); new javax.swing.Timer(16,e->p.repaint()).start(); }
 static double ang(Point m,double x,double y){ return Math.max(5,Math.min(175,Math.toDegrees(Math.atan2(Math.abs(m.x-x),m.y-y)))); }
}
