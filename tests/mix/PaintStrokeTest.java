package mix;

import java.awt.image.BufferedImage;

public class PaintStrokeTest {
 public static void main(String[] args){
  var blank=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
  var dest=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
  var stroke=new PaintStroke(blank,3,0x80ffffff,false,4,8,8);
  stroke.move(56,56);
  stroke.paint(dest);
  stroke.paint(dest);
  if((dest.getRGB(32,32)>>>24)!=128)throw new AssertionError("Mirrored opacity");
  var pen=new PaintStroke(blank,0,-1,false,5,20,20);
  pen.paint(dest);
  if(dest.getRGB(20,20)!=-1)throw new AssertionError("Single click");
  var eraser=new PaintStroke(dest,0,-1,true,5,20,20);
  eraser.paint(blank);
  if(blank.getRGB(20,20)!=0)throw new AssertionError("Erase");
 }
}
