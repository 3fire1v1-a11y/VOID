package mix;

import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;

// One shared, bounded texture for the visible cards, independent of the menu resolution.
final class Turntable {
 private static final int CELL=152, W=4*CELL, H=4*CELL+180;
 private static final Identifier ID=Identifier.of("weaponmixer","turntable");
 private static final BufferedImage atlas=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
 private static Panel.Smooth texture;
 private final float[] depth=new float[224*171];
 private record Tile(PreviewMesh.Bound mesh,String key,BufferedImage image,BufferedImage[] sides,int x,int y,int w,int h,int top,int bottom,int u,int v,int sw,int sh,float opacity){}
 private float opacity=1;
 private int offset;
 void overlay(float alpha,int dx){opacity=alpha;offset=dx;}
 private final ArrayList<Tile> tiles=new ArrayList<>();
 private Tile detail;
 private long last;
 private int baked;
 void clear(){tiles.clear();detail=null;}
 void add(PreviewMesh.Bound mesh,String key,BufferedImage image,BufferedImage[] sides,int x,int y,int size,int top,int bottom){
  int i=tiles.size();
  if(image!=null&&i<16)tiles.add(new Tile(mesh,key,image,sides,x+offset,y,size,size,top,bottom,i%4*CELL+1,i/4*CELL+1,CELL-2,CELL-2,opacity));
 }
 void large(PreviewMesh.Bound mesh,String key,BufferedImage image,BufferedImage[] sides){
  detail=new Tile(mesh,key,image,sides,711+offset,129,224,171,129,300,1,4*CELL+1,224,171,opacity);
 }
 void draw(DrawContext c,int x,int y,int w,int h,long now,int opacity){
  if(detail!=null)tiles.add(detail);
  if(tiles.isEmpty())return;
  int signature=1;
  for(var t:tiles)signature=31*signature+t.image.hashCode()+t.key.hashCode()+(t.mesh==null?0:t.mesh.model().hashCode());
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(W,H);
   MinecraftClient.getInstance().getTextureManager().registerTexture(ID,texture);
   last=0;
  }
  if(now-last>=16666666L||baked!=signature){
   var g=atlas.createGraphics();
   g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,H);g.setComposite(AlphaComposite.SrcOver);
   double angle=now%7200000000L*(2*Math.PI/7200000000L);
   for(var t:tiles){
    if(t.mesh!=null){
     t.mesh.model().draw(atlas,depth,t.mesh.images(),t.u,t.v,t.sw,t.sh,angle);
     continue;
    }
    boolean cube=t.key.startsWith(Catalog.BLOCK);
    new ModelView(g,t.u,t.v,t.sw,t.sh,angle,cube?.42:.18,1.04,cube).renderTexture(t.key,t.image,t.sides);
   }
   g.dispose();Panel.copy(atlas,texture);last=now;baked=signature;
  }
  int top=-1,bottom=-1;
  for(var t:tiles){
   if(t.top!=top||t.bottom!=bottom){
    if(top>=0)c.disableScissor();
    top=t.top;bottom=t.bottom;c.enableScissor(x,y+h*top/600,x+w,y+h*bottom/600);
   }
   c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,x+w*t.x/960,y+h*t.y/600,(float)t.u,(float)t.v,
    Math.max(1,w*t.w/960),Math.max(1,h*t.h/600),t.sw,t.sh,W,H,Math.round(opacity*t.opacity)<<24|0xffffff);
  }
  c.disableScissor();
  if(detail!=null)tiles.removeLast();
 }
}
