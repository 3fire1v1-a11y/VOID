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
 static Font face(int style,int size){
  return (style==Font.BOLD?STRONG:REGULAR).deriveFont((float)size);
 }
 static Font forText(String s,int style,int size){
  Font font=face(style,size);
  return font.canDisplayUpTo(s)<0?font:new Font(Font.SANS_SERIF,style,size);
 }
}
