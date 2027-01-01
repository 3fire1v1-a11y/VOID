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
 private static final int W=640,H=456,N=2048;
 private static final Identifier ID=Identifier.of("weaponmixer","sky_view");
 private final BufferedImage screen=new BufferedImage(W,H,2);
 private Panel.Smooth texture;
 private Library.Source pack;
 private CompletableFuture<int[]> job;
 private int[] panorama;
 private long last;
 private boolean night;
 void select(Library.Source next){
  var world=MinecraftClient.getInstance().world;
  boolean dark=world!=null&&Math.floorMod(world.getTimeOfDay(),24000L)>=13000;
  if(next==pack&&night==dark)return;
  pack=next;night=dark;panorama=null;last=0;
  if(job!=null)job.cancel(false);
  job=null;
  if(next==null)return;
  String key=next.sky[dark?1:0];
  String path=key!=null?key:next.sky[dark?0:1];
  if(path!=null)job=CompletableFuture.supplyAsync(()->project(next,path));
 }
 String message(){return pack==null?"Add a sky pack to resourcepacks":job==null?"No skybox preview available":"Loading panorama…";}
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
  if(job==null||!job.isDone())return;
  panorama=job.getNow(null);
  if(panorama==null){job=null;return;}
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(W,H);MinecraftClient.getInstance().getTextureManager().registerTexture(ID,texture);last=0;
  }
  if(now-last>16666666L){
   int[] pixels=((DataBufferInt)screen.getRaster().getDataBuffer()).getData();
   double angle=now%24000000000L*N/24000000000.;
   for(int i=0;i<W;i++){
    double dx=(i-W*.5)*2.1/W,k=1/Math.sqrt(1+dx*dx);
    int column=(int)(N+angle+Math.atan(dx)*N/(2*Math.PI))%N;
    for(int j=0;j<H;j++){
     int row=(int)(H*.84+(j-H*.84)*k);
     pixels[j*W+i]=panorama[row*N+column];
    }
   }
   Panel.copy(screen,texture);last=now;
  }
  c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,x+422*w/960,y+118*h/600,0f,0f,388*w/960,288*h/600,W,H,W,H,alpha<<24|0xffffff);
 }
}
