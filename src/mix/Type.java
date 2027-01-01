package mix;

import java.awt.Font;
import java.io.InputStream;

final class Type {
 private static final Font REGULAR=load("Regular",Font.PLAIN);
 private static final Font STRONG=load("SemiBold",Font.BOLD);
 private static Font load(String weight,int style){
  try(InputStream in=Type.class.getResourceAsStream("/fonts/Poppins-"+weight+".ttf")){
   return Font.createFont(Font.TRUETYPE_FONT,in);
  }catch(Exception unavailable){return new Font(Font.SANS_SERIF,style,12);}
 }
 // Keep Poppins punctuation and letters proportional while aligning counters and clocks.
 static int width(java.awt.FontMetrics fm,String s){
  int w=fm.stringWidth(s),cell=0;
  if(!s.startsWith("#"))for(int i=0;i<s.length();i++){
   char c=s.charAt(i);
   if(c<'0'||c>'9')continue;
   if(cell==0)for(char digit='0';digit<='9';digit++)cell=Math.max(cell,fm.charWidth(digit));
   w+=cell-fm.charWidth(c);
  }
  return w;
 }
 static void draw(java.awt.Graphics2D g,String s,int x,int y){
  if(s.startsWith("#")){g.drawString(s,x,y);return;}
  var fm=g.getFontMetrics();
  int start=0,cell=0;
  for(int i=0;i<s.length();i++){
   char c=s.charAt(i);
   if(c<'0'||c>'9')continue;
   if(cell==0)for(char digit='0';digit<='9';digit++)cell=Math.max(cell,fm.charWidth(digit));
   if(i>start){String run=s.substring(start,i);g.drawString(run,x,y);x+=fm.stringWidth(run);}
   g.drawString(String.valueOf(c),x+(cell-fm.charWidth(c))/2f,y);
   x+=cell;start=i+1;
  }
  if(start<s.length())g.drawString(s.substring(start),x,y);
 }
 static Font face(int style,int size){
  return (style==Font.BOLD?STRONG:REGULAR).deriveFont((float)size);
 }
 static Font forText(String s,int style,int size){
  Font font=face(style,size);
  return font.canDisplayUpTo(s)<0?font:new Font(Font.SANS_SERIF,style,size);
 }
}
