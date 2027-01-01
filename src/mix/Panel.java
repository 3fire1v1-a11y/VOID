package mix;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import java.awt.image.*;


public final class Panel {
 static final Identifier ID=Identifier.of("weaponmixer","void_panel");
 static NativeImageBackedTexture tex;
 static final class Smooth extends NativeImageBackedTexture {
  Smooth(int w,int h){
   super("Pack mixer",w,h,true);
   sampler=com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.LINEAR);
  }
 }
 static void copy(BufferedImage b,NativeImageBackedTexture target){
  var image=target.getImage();int[] pix=((DataBufferInt)b.getRaster().getDataBuffer()).getData();
  int h=b.getHeight(),w=b.getWidth();
  for(int j=0,k=0;j<h;j++)for(int i=0;i<w;i++)image.setColorArgb(i,j,pix[k++]);
  target.upload();
 }
 private static int[] previous;
 static long uploads,area;
 static void upload(BufferedImage b){
  int w=b.getWidth(),h=b.getHeight();
  int[] pix=((DataBufferInt)b.getRaster().getDataBuffer()).getData();
  if(tex==null||tex.getImage()==null||tex.getImage().getWidth()!=w){
   tex=new Smooth(w,h);
   MinecraftClient.getInstance().getTextureManager().registerTexture(ID,tex);
   previous=pix.clone();copy(b,tex);uploads++;area+=(long)w*h;return;
  }
  update(b,0,0,960,660);
 }
 static void update(BufferedImage b,int x,int y,int width,int height){
  int w=b.getWidth(),h=b.getHeight();
  int[] pix=((DataBufferInt)b.getRaster().getDataBuffer()).getData();
  int left=x*w/960,right=Math.min(w,((x+width)*w+959)/960);
  int top=y*h/660,bottom=Math.min(h,((y+height)*h+659)/660);
  int x1=w,x2=-1,y1=h,y2=-1;
  var img=tex.getImage();
  for(int j=top;j<bottom;j++){
   int a=j*w,bound=a+right;
   int first=java.util.Arrays.mismatch(previous,a+left,bound,pix,a+left,bound);
   if(first<0)continue;
   first+=left;int last=right-1;while(last>first&&pix[a+last]==previous[a+last])last--;
   for(int i=first;i<=last;i++)if(previous[a+i]!=pix[a+i])img.setColorArgb(i,j,pix[a+i]);
   System.arraycopy(pix,a+first,previous,a+first,last-first+1);
   x1=Math.min(x1,first);x2=Math.max(x2,last);y1=Math.min(y1,j);y2=j;
  }
  if(y2<0)return;
  com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(tex.getGlTexture(),img,0,0,x1,y1,x2-x1+1,y2-y1+1,x1,y1);
  uploads++;area+=(long)(x2-x1+1)*(y2-y1+1);
 }
}
