package mix;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;

// Update only the small header texture when a letter or second changes.
final class Welcome {
 private static final Identifier ID=Identifier.of("weaponmixer","welcome");
 private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy",Locale.ROOT);
 private final BufferedImage image=new BufferedImage(600,180,2);
 private Panel.Smooth texture;
 private String previous="";
 void draw(DrawContext c,int x,int y,int w,int h,long elapsed,boolean greet,boolean clock,int text,int dim){
  if(!greet&&!clock)return;
  var client=MinecraftClient.getInstance();
  var time=LocalDateTime.now();
  int hour=time.getHour();
  String message=(hour<12?"Good morning":hour<18?"Good afternoon":"Good evening")+", "+client.getSession().getUsername();
  String title=greet?message.substring(0,(int)Math.clamp(elapsed/48000000L,0,message.length())):"";
  String date=clock?STAMP.format(time):"";
  String key=title+"|"+date+"|"+text+"|"+dim;
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(600,180);client.getTextureManager().registerTexture(ID,texture);previous="";
  }
  if(!key.equals(previous)){
   var g=image.createGraphics();
   g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,600,180);g.setComposite(AlphaComposite.SrcOver);
   g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
   g.setFont(new Font("Segoe UI",Font.BOLD,43));
   double scale=Math.min(1,556./Math.max(1,g.getFontMetrics().stringWidth(message)));
   g.scale(scale,1);g.setColor(new Color(text,true));g.drawString(title,0,clock?78:106);g.scale(1/scale,1);
   g.setFont(new Font("Segoe UI",Font.PLAIN,38));g.setColor(new Color(dim,true));g.drawString(date,0,greet?137:106);
   g.dispose();Panel.copy(image,texture);previous=key;
  }
  c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,x,y,0f,0f,w*150/960,h,600,180,600,180,0xffffffff);
 }
}
