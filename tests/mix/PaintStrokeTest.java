package mix;

import java.awt.image.BufferedImage;

public class PaintStrokeTest {
 public static void main(String[] args){
  var blank=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
  var dest=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
  for(int id=0;id<=PaintStroke.STAR;id++){
   for(boolean fill:new boolean[]{false,true}){
    var stroke=new PaintStroke(blank,id,3,0x80ffffff,true,fill,false,4,8,8);
    stroke.move(56,56,false);
    stroke.paint(dest);
    stroke.paint(dest);
    int max=0;
    for(int y=0;y<64;y++)for(int x=0;x<64;x++)max=Math.max(max,dest.getRGB(x,y)>>>24);
    if(max!=128)throw new AssertionError("Opacity "+max+" tool "+id);
   }
  }
  var pen=new PaintStroke(blank,0,0,-1,true,false,false,5,20,20);
  pen.paint(dest);
  if(dest.getRGB(20,20)!=-1)throw new AssertionError("Single click");
  var eraser=new PaintStroke(dest,0,0,-1,true,false,true,5,20,20);
  eraser.paint(blank);
  if(blank.getRGB(20,20)!=0)throw new AssertionError("Erase");
 }
}
