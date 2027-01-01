package mix;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import java.awt.image.BufferedImage;
import java.awt.*;

// The animated layer is independent of the full resolution menu.
final class DotField {
 private static final Identifier ID=Identifier.of("weaponmixer","helium_dots");
 private static Panel.Smooth texture;
 private static final BufferedImage layer=new BufferedImage(960,600,2);
 private final long[] times=new long[5];
 private final double[] xs=new double[5],ys=new double[5];
 private final int[] levels=new int[60*37];
 private int next,lastColor;
 private long last;
 private double px=-1,py=-1;
 private boolean moving=true;
 void pulse(double x,double y){
  times[next]=System.nanoTime();xs[next]=x;ys[next]=y;next=(next+1)%5;moving=true;
 }
 void draw(DrawContext c,int w,int h,double mouseX,double mouseY,int color,long now,int opacity){
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(960,600);MinecraftClient.getInstance().getTextureManager().registerTexture(ID,texture);last=0;
  }
  if(last==0||color!=lastColor||(now-last>22500000L&&(moving||px!=mouseX||py!=mouseY))){
   boolean full=last==0||color!=lastColor;
   last=now;lastColor=color;px=mouseX;py=mouseY;moving=false;
   var g=layer.createGraphics();
   int l=960,right=0,top=600,bottom=0;
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   double step=Math.max(w/60.,h/37.);
   for(int j=0;j<37;j++)for(int i=0;i<60;i++){
    int x=i*16+8,y=j*16+12;
    double u=w*x/960.,v=h*y/600.;
    double power=.55*Math.max(0,1-Math.hypot(u-px,v-py)/(step*4));
    for(int k=0;k<times.length;k++){
     double t=(now-times[k])/560000000.;
     if(times[k]==0||t>=1)continue;
     moving=true;
     double dist=Math.hypot(u-xs[k],v-ys[k])/step;
     power+=Math.max(0,1-Math.abs(dist-5*t)/.85)*(1-t*t);
    }
    power=Math.min(power,1);
    int index=j*60+i,level=(int)(power*226);
    if(!full&&levels[index]==level)continue;
    levels[index]=level;
    l=Math.min(l,x-6);right=Math.max(right,x+6);top=Math.min(top,y-6);bottom=Math.max(bottom,y+6);
    g.setComposite(AlphaComposite.Clear);g.fillRect(x-6,y-6,12,12);g.setComposite(AlphaComposite.SrcOver);
    int rgb=color&0xffffff;
    if(power>.05){g.setColor(new Color(rgb|((int)(power*29)<<24),true));g.fillOval(x-5,y-5,10,10);}
    int r=power>.32?2:1;
    g.setColor(new Color(rgb|((int)(15+226*power)<<24),true));g.fillOval(x-r,y-r,r*2,r*2);
   }
   g.dispose();
   if(full)Panel.copy(layer,texture);
   else if(right>l){
    var img=texture.getImage();
    int[] pix=((java.awt.image.DataBufferInt)layer.getRaster().getDataBuffer()).getData();
    for(int row=top;row<bottom;row++)for(int col=l;col<right;col++)img.setColorArgb(col,row,pix[row*960+col]);
    com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getGlTexture(),img,0,0,l,top,right-l,bottom-top,l,top);
   }
  }
  c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,0,0,0f,0f,w,h,960,600,960,600,opacity<<24|0xffffff);
 }
}
