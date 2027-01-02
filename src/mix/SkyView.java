package mix;

import java.awt.image.*;
import java.io.*;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;

// Use the same six faces as Dome, looking slightly above the horizon.
final class SkyView {
 private static final int W=320,H=230,N=1024;
 private static final Identifier ID=Identifier.of("weaponmixer","sky_view");
 // Decode at most two sky packs at once. Only visible cards have GPU slots.
 private static final java.util.concurrent.ExecutorService LOAD=java.util.concurrent.Executors.newFixedThreadPool(2,
  Thread.ofPlatform().daemon().name("Helium sky preview ",0).factory());
 private record Key(Library.Source pack,String path){}
 private record Card(int x,int y,CompletableFuture<int[]> job,float scale,float opacity){}
 private final java.util.LinkedHashMap<Key,CompletableFuture<int[]>> cache=new java.util.LinkedHashMap<>(16,.75f,true);
 private final java.util.ArrayList<Card> visible=new java.util.ArrayList<>();
 private final BufferedImage screen=new BufferedImage(W*3,H*3,2);
 private Panel.Smooth texture;
 private long last;
 private int baked;
 void begin(){visible.clear();}
 String add(Library.Source source,int x,int y,float scale,float dy,float opacity,UiMotion motion){
  var world=MinecraftClient.getInstance().world;
  int phase=world!=null&&Math.floorMod(world.getTimeOfDay(),24000L)>=13000?1:0;
  String path=source.sky[phase]!=null?source.sky[phase]:source.sky[1-phase];
  if(path==null)return "Preview unavailable";
  var job=cache.computeIfAbsent(new Key(source,path),key->CompletableFuture.supplyAsync(()->project(key.pack(),key.path()),LOAD));
  while(cache.size()>15)cache.pollFirstEntry().getValue().cancel(false);
  if(!job.isDone()){motion.redraw=true;return "Loading sky…";}
  if(job.getNow(null)==null)return "Preview unavailable";
  float fade=motion.fade("skyIcon"+source.path+path,true,UiMotion.QUICK);
  visible.add(new Card(Math.round(x-105+102*(1-scale)),Math.round(y+dy+98*(1-scale)),job,scale,opacity*fade));
  return null;
 }
 private static int[] project(Library.Source pack,String key){
  try(var stream=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(pack.read(key)))){
   var reader=ImageIO.getImageReadersByFormatName("png").next();
   BufferedImage sky;
   try{
    reader.setInput(stream);int dim=reader.getWidth(0)/3;
    if(dim<1||dim>8192||reader.getHeight(0)!=dim*2)return null;
    var params=reader.getDefaultReadParam();
    int step=Math.max(1,dim/512);
    params.setSourceSubsampling(step,step,0,0);sky=reader.read(0,params);
   }finally{reader.dispose();}
   int[] data=new int[N*H];
   for(int i=0;i<N;i++){
    double yaw=i*2*Math.PI/N,x=Math.sin(yaw),z=-Math.cos(yaw);
    for(int j=0;j<H;j++){
     double y=(H*.84-j)*2.1/W;
     double ax=Math.abs(x),az=Math.abs(z),ay=Math.abs(y),d=Math.max(ay,Math.max(ax,az));
     int face;double u,v;
     if(ay==d){face=y>0?1:0;u=x;v=y>0?-z:z;}
     else if(az>=ax){face=z>0?2:4;u=z>0?-x:x;v=-y;}
     else{face=x>0?5:3;u=x>0?z:-z;v=-y;}
     int sx=(int)((face%3+.5+.49999*u/d)*sky.getWidth()/3);
     int sy=(int)((face/3+.5+.49999*v/d)*sky.getHeight()/2);
     data[j*N+i]=sky.getRGB(sx,sy);
    }
   }
   return data;
  }catch(Exception e){return null;}
 }
 void draw(DrawContext c,int x,int y,int w,int h,long now,int alpha){
  if(visible.isEmpty())return;
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(W*3,H*3);MinecraftClient.getInstance().getTextureManager().registerTexture(ID,texture);last=0;
  }
  int signature=1;
  for(var card:visible)signature=31*signature+System.identityHashCode(card.job.getNow(null));
  if(now-last>33333333L||baked!=signature){
   var pixels=((DataBufferInt)screen.getRaster().getDataBuffer()).getData();
   double angle=now%24000000000L*N/24000000000.;
   for(int i=0;i<W;i++){
    double dx=(i-W*.5)*2.1/W,k=1/Math.sqrt(1+dx*dx);
    int column=(int)(N+angle+Math.atan(dx)*N/(2*Math.PI))%N;
    for(int n=0;n<visible.size();n++){
     int[] panorama=visible.get(n).job.getNow(null);if(panorama==null)continue;
     int out=n/3*H*3*W+n%3*W+i;
     for(int j=0;j<H;j++,out+=3*W){
      int row=(int)(H*.84+(j-H*.84)*k);
      int dxEdge=Math.max(0,19-Math.min(i,W-1-i)),dyEdge=Math.max(0,19-Math.min(j,H-1-j));
      pixels[out]=dxEdge*dxEdge+dyEdge*dyEdge>361?0:panorama[row*N+column]|0xff000000;
     }
    }
   }
   Panel.copy(screen,texture);last=now;baked=signature;
  }
  c.enableScissor(x,y+96*h/600,x+w,y+532*h/600);
  for(int n=0;n<visible.size();n++){
   Card card=visible.get(n);
   if(card.job.getNow(null)!=null)
    c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,x+card.x*w/960,y+card.y*h/600,n%3*W+1f,n/3*H+1f,
     Math.round(204*card.scale*w/960),Math.round(146*card.scale*h/600),W-2,H-2,W*3,H*3,Math.round(alpha*card.opacity)<<24|0xffffff);
  }
  c.disableScissor();
 }
}
