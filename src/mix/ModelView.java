package mix;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

// Orthographic textured quads. Sprite thickness follows the opaque pixel outline.
final class ModelView {
 final Graphics2D g;
 final double c,s,p,q,scale;
 double X(double x,double z){return scale*(c*x-s*z);}
 double Y(double x,double y,double z){return scale*(p*y+q*(s*x+c*z));}
 ModelView(Graphics2D graphics,int x,int y,int w,int h,double yaw,double pitch,double zoom,boolean cube){
  g=(Graphics2D)graphics.create();g.clipRect(x,y,w,h);g.translate(x+w*.5,y+h*.5);
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  c=Math.cos(yaw);s=Math.sin(yaw);p=Math.cos(pitch);q=Math.sin(pitch);scale=zoom*Math.min(w,h)*(cube?.55:.82);
 }
 void plane(BufferedImage image,double x,double y,double z,double ux,double uy,double uz,double vx,double vy,double vz,float shade){
  if(Math.abs(X(ux,uz)*Y(vx,vy,vz)-X(vx,vz)*Y(ux,uy,uz))<.05)return;
  var m=new AffineTransform(X(ux,uz),Y(ux,uy,uz),X(vx,vz),Y(vx,vy,vz),X(x,z),Y(x,y,z));
  int w=image.getWidth(),h=image.getHeight();
  var t=new AffineTransform(m);t.scale(1./w,1./h);
  if(shade>0){
   var shaded=new BufferedImage(w,h,2);
   var p=shaded.createGraphics();p.drawImage(image,0,0,null);
   p.setComposite(AlphaComposite.SrcAtop);p.setColor(new Color(0,0,0,shade));p.fillRect(0,0,w,h);p.dispose();
   image=shaded;
  }
  g.drawImage(image,t,null);
 }
 // Cast a ray from the preview plane through the unit cube in local coordinates.
 static int pick(double u,double v,double yaw,double pitch,double zoom){
  u/=384*.55*zoom;v/=384*.55*zoom;
  double c=Math.cos(yaw),s=Math.sin(yaw),p=Math.cos(pitch),q=Math.sin(pitch);
  double[] origin={c*u+s*q*v,p*v,-s*u+c*q*v},dir={s*p,-q,c*p};
  int[] positive={1,5,0},negative={3,4,2};
  double near=Double.POSITIVE_INFINITY,far=Double.NEGATIVE_INFINITY;
  int result=-1;
  for(int i=0;i<3;i++){
   if(Math.abs(dir[i])<1e-8){if(Math.abs(origin[i])>.5)return -1;continue;}
   double a=(.5-origin[i])/dir[i],b=(-.5-origin[i])/dir[i];
   far=Math.max(far,Math.min(a,b));
   if(Math.max(a,b)<near){near=Math.max(a,b);result=dir[i]>0?positive[i]:negative[i];}
  }
  return near>=far?result:-1;
 }
 static boolean web(String key){return key.equals(Catalog.BLOCK+"cobweb.png");}
 void renderTexture(String key,BufferedImage texture,BufferedImage[] sides){
  if(!key.startsWith(Catalog.BLOCK)){draw(sides!=null&&sides.length==2?sides[0]:texture,sides,false);return;}
  if(Flames.is(key)){
   if(texture.getHeight()>texture.getWidth()&&texture.getHeight()%texture.getWidth()==0)
    texture=texture.getSubimage(0,0,texture.getWidth(),texture.getWidth());
   // Ground fire has upright perimeter sheets and crossed, tilted inner flames.
   g.scale(.91,.91);
   double slope=Math.tan(Math.PI/8);
   for(int pass=0;pass<3;pass++)for(int sign:new int[]{-1,1}){
    if(pass==1){
     double top=sign*(.05-.9*slope),run=sign*1.4*slope;
     if(sign*c*p-q*slope>0)plane(texture,-.5,-.7,top,1,0,0,0,1.4,run,0);
     if(sign*s*p+q*slope<0)plane(texture,-top,-.7,-.5,0,0,1,-run,1.4,0,0);
    }else{
     if((sign*c*p>0)==(pass==2))plane(texture,-.5,-.7,sign*.499,1,0,0,0,1.4,0,0);
     if((sign*s*p>0)==(pass==2))plane(texture,sign*.499,-.7,-.5,0,0,1,0,1.4,0,0);
    }
   }
   g.dispose();return;
  }
  if(sides!=null){draw(texture,sides,true);return;}
  String n=Faces.name(key);
  if(n.contains("rail")||n.startsWith("redstone_dust")||n.startsWith("repeater")){
   plane(texture,-.68,0,-.68,1.36,0,0,0,0,1.36,0);g.dispose();return;
  }
  if(n.equals("ladder")||n.contains("torch")){
   plane(texture,-.66,-.66,0,1.32,0,0,0,1.32,0,0);g.dispose();return;
  }
  if(n.startsWith("anvil")){
   if(q<0)top(texture);
   cuboid(texture,.68,.38,.16,.68);
   cuboid(texture,.32,.10,.41,.42);
   cuboid(texture,.52,-.092,.10,.53);
   if(q>=0)top(texture);
   g.dispose();return;
  }
  if(n.endsWith("_leaves")||n.startsWith("water_")||n.equals("grass_block_top")){
   boolean water=n.startsWith("water_");
   var foliage=new BufferedImage(texture.getWidth(),texture.getHeight(),2);
   for(int y=0;y<texture.getHeight();y++)for(int x=0;x<texture.getWidth();x++){
    int argb=texture.getRGB(x,y),r=(argb>>16)&255,green=(argb>>8)&255,b=argb&255;
    if(Math.max(r,Math.max(green,b))-Math.min(r,Math.min(green,b))<8)
     argb=water?(argb&0xff000000)|((r*63/255)<<16)|((green*118/255)<<8)|(b*228/255):(argb&0xff000000)|((r*107/255)<<16)|((green*186/255)<<8)|(b*55/255);
    foliage.setRGB(x,y,argb);
   }
   texture=foliage;
  }
  if(!web(key)){draw(texture,sides,true);return;}
  // Crossed, double-sided cutouts. A shaded cube would fill transparent texels.
  double d=.45;
  plane(texture,-d,-.5,-d,2*d,0,2*d,0,1,0,0);
  plane(texture,-d,-.5,d,2*d,0,-2*d,0,1,0,0);
  g.dispose();
 }
 void top(BufferedImage texture){cuboid(texture,1,-.28,.38,.63);}
 void cuboid(BufferedImage t,double w,double y,double h,double d){
  double left=-w/2,back=-d/2,up=y-h/2;
  plane(t,c>0?left:-left,up,c>0?-back:back,c>0?w:-w,0,0,0,h,0,.1f);
  plane(t,s>0?-left:left,up,s>0?-back:back,0,0,s>0?-d:d,0,h,0,.31f);
  plane(t,left,q>0?up:up+h,back,w,0,0,0,0,d,q>0?0:.4f);
 }
 void draw(BufferedImage texture,BufferedImage[] faces,boolean cube){
  if(texture==null){g.dispose();return;}
  if(texture.getHeight()>texture.getWidth()&&texture.getHeight()%texture.getWidth()==0)texture=texture.getSubimage(0,0,texture.getWidth(),texture.getWidth());
  if(cube){
   if(faces==null){faces=new BufferedImage[6];java.util.Arrays.fill(faces,texture);}
   if(c>0)plane(faces[0],-.5,-.5,.5,1,0,0,0,1,0,.09f);
   else plane(faces[2],.5,-.5,-.5,-1,0,0,0,1,0,.09f);
   if(s>0)plane(faces[1],.5,-.5,.5,0,0,-1,0,1,0,.28f);
   else plane(faces[3],-.5,-.5,-.5,0,0,1,0,1,0,.28f);
   if(q>0)plane(faces[4],-.5,-.5,-.5,1,0,0,0,0,1,0);
   else plane(faces[5],-.5,.5,.5,1,0,0,0,0,-1,.38f);
  }else{
   int w=texture.getWidth(),h=texture.getHeight();
   double a=1./Math.max(w,h),dx=-w*a/2,dy=-h*a/2,depth=1./32;
   // For large pack images simplify the silhouette only. The front quad stays at source resolution.
   BufferedImage mask=texture;
   if(faces==null&&Math.max(w,h)>128){
    mask=new BufferedImage(Math.max(1,(int)Math.round(w*a*128)),Math.max(1,(int)Math.round(h*a*128)),2);
    var gg=mask.createGraphics();gg.drawImage(texture,0,0,mask.getWidth(),mask.getHeight(),null);gg.dispose();
   }
   int mw=mask.getWidth(),mh=mask.getHeight();
   double du=w*a/mw,dv=h*a/mh;
   int sx=s>0?1:-1,sy=q>0?-1:1;
   var aa=g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
   for(int yi=0;yi<mh;yi++)for(int xi=0;xi<mw;xi++){
    int u=sx==1?xi:mw-1-xi,v=sy==1?yi:mh-1-yi;
    int col=mask.getRGB(u,v);if((col>>>24)==0)continue;
    if(faces!=null&&faces.length==2)col=Edges.color(faces,u,v);
    double x=dx+u*du,y=dy+v*dv;
    if(u+sx<0||u+sx>=mw||mask.getRGB(u+sx,v)>>>24==0)
     edge(x+(sx>0?du:0),y,0,dv,depth,col,.55);
    if(v+sy<0||v+sy>=mh||mask.getRGB(u,v+sy)>>>24==0)
     edge(x,y+(sy>0?dv:0),du,0,depth,col,sy>0?.48:.89);
   }
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,aa);
   plane(texture,dx,dy,c<0?-depth:depth,w*a,0,0,0,h*a,0,0);
  }
  g.dispose();
 }
 void edge(double x,double y,double dx,double dy,double depth,int col,double light){
  var poly=new Path2D.Double();
  poly.moveTo(X(x,-depth),Y(x,y,-depth));poly.lineTo(X(x+dx,-depth),Y(x+dx,y+dy,-depth));
  poly.lineTo(X(x+dx,depth),Y(x+dx,y+dy,depth));poly.lineTo(X(x,depth),Y(x,y,depth));poly.closePath();
  g.setColor(new Color((int)((col>>16&255)*light),(int)((col>>8&255)*light),(int)((col&255)*light),col>>>24));g.fill(poly);
 }
}
