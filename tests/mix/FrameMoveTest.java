package mix;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class FrameMoveTest {
 public static void main(String[] args) {
  var sheet=new BufferedImage(16,48,2);
  byte[] meta="""
   {"animation":{"interpolate":true,"frametime":3,"frames":[0,1,{"index":0,"time":7},2]},"texture":{"blur":true}}
   """.getBytes(StandardCharsets.UTF_8);
  var clip=Timeline.parse(sheet,meta);
  var moved=FrameStrip.move(clip,meta,2,0);
  var next=Timeline.parse(sheet,moved);
  if(!Arrays.equals(next.order,new int[]{0,0,1,2})||FrameStrip.delay(next,0)!=7||
     FrameStrip.delay(next,1)!=3||!next.interpolate||!new String(moved,StandardCharsets.UTF_8).contains("blur"))
   throw new AssertionError("Lost a repeated frame, timing or metadata");
  var back=Timeline.parse(sheet,FrameStrip.move(next,moved,0,2));
  if(!Arrays.equals(back.order,clip.order)||!Arrays.equals(back.ends,clip.ends))
   throw new AssertionError("Reordering was not reversible");
 }
}
