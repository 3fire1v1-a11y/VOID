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
 private final BufferedImage image=new BufferedImage(1080,252,2);
 private Panel.Smooth texture;
 private String previous="";
 void draw(DrawContext c,int x,int y,int w,int h,long elapsed,boolean greet,boolean clock,int text,int dim,int alpha,DiscordMenu.Profile profile){
  if(!greet&&!clock)return;
  var client=MinecraftClient.getInstance();
  var time=LocalDateTime.now();
  int hour=time.getHour();
  String message=(hour<12?"Good morning":hour<18?"Good afternoon":"Good evening")+", "+(profile==null?client.getSession().getUsername():profile.name());
  int count=message.codePointCount(0,message.length());
  String title=greet?message.substring(0,message.offsetByCodePoints(0,(int)Math.clamp(elapsed/48000000L,0,count))):"";
  var avatar=greet&&profile!=null?profile.image():null;
  int left=avatar==null?0:194;
  String date=clock?STAMP.format(time):"";
  String key=title+"|"+date+"|"+text+"|"+dim+"|"+System.identityHashCode(avatar);
  if(texture==null||texture.getImage()==null){
   texture=new Panel.Smooth(1080,252);client.getTextureManager().registerTexture(ID,texture);previous="";
  }
  if(!key.equals(previous)){
   var g=image.createGraphics();
   g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,1080,252);g.setComposite(AlphaComposite.SrcOver);
   g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
   if(avatar!=null){
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    g.setClip(new java.awt.geom.Ellipse2D.Double(0,44,164,164));
    g.drawImage(avatar,0,44,164,164,null);g.setClip(null);
   }
   g.setFont(Type.forText(message,Font.BOLD,68));
   double scale=Math.min(1,(1060.-left)/Math.max(1,g.getFontMetrics().stringWidth(message)));
   g.setFont(g.getFont().deriveFont((float)(68*scale)));g.setColor(new Color(text,true));g.drawString(title,left,clock?98:150);
   g.setFont(Type.face(Font.PLAIN,55));g.setColor(new Color(dim,true));Type.draw(g,date,left,greet?204:145);
   g.dispose();Panel.copy(image,texture);previous=key;
  }
  c.drawTexture(RenderPipelines.GUI_TEXTURED,ID,x+w*24/960,y+h*12/600,0f,0f,w*270/960,h*63/600,1080,252,1080,252,alpha<<24|0xffffff);
 }
}
