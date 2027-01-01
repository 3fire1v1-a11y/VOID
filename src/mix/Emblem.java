package mix;
import java.awt.image.BufferedImage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import mix.hooks.Layers;

final class Emblem {
 private static final Identifier ID=Identifier.of("weaponmixer","emblem");
 private static Panel.Smooth texture;
 private static boolean prepare(){
  if(Menu.logo==null)return false;
  if(texture!=null&&texture.getImage()!=null)return true;
  BufferedImage src=Menu.logo;
  int w=src.getWidth(),h=(int)(src.getHeight()*.54),off=src.getHeight()/4;
  BufferedImage mask=new BufferedImage(w,h,2);
  // Fade black into transparency in the renderer. The original logo stays untouched.
  for(int j=0;j<h;j++)for(int i=0;i<w;i++){
   int pixel=src.getRGB(i,j+off);
   int light=Math.max((pixel>>16)&255,Math.max((pixel>>8)&255,pixel&255));
   int alpha=Math.min(255,Math.max(0,light-6)*4)*(pixel>>>24)/255;
   mask.setRGB(i,j,(pixel&0xffffff)|(alpha<<24));
  }
  texture=new Panel.Smooth(w,h);
  MinecraftClient.getInstance().getTextureManager().registerTexture(ID,texture);
  Panel.copy(mask,texture);
  return true;
 }
 static void gui(DrawContext ctx,float x,float y,float width,float height,long now,int light){
  if(!prepare())return;
  float t=(float)((now%6000000000L)/6e9*Math.PI*2);
  float angle=t;
  float c=Math.max(.025f,Math.abs((float)Math.cos(angle))),s=(float)Math.sin(angle);
  var m=ctx.getMatrices();
  m.pushMatrix();m.translate(x+width/2,y+height*(.5f+.027f*(float)Math.cos(t)));
  m.scale(width/512f,height/276f);
  m.rotate(.037f*(float)Math.sin(t));
  m.m10=.025f*s*m.m00();m.m01=.13f*s*m.m11();
  for(int i=0;i<=6;i++){
   m.pushMatrix();m.translate((i-3)*s*5f,0);m.scale(c,1);
   int v=(i==6?255:85+i*14)*light/255;
   ctx.drawTexture(RenderPipelines.GUI_TEXTURED,ID,-256,-138,0,0,512,276,512,276,0xff000000|v*0x010101);
   m.popMatrix();
  }
  m.popMatrix();
 }
}
