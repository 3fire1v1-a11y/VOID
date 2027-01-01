package mix;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;

record FrameStrip(BufferedImage image,byte[] meta,int selected) {
 static int delay(Timeline clip,int step){
  return (int)(clip.ends[step]-(step==0?0:clip.ends[step-1]));
 }
 // Move one occurrence, keeping the original tile sheet and per-step timing.
 static byte[] move(Timeline clip,byte[] meta,int from,int to){
  var root=JsonParser.parseString(new String(meta,StandardCharsets.UTF_8)).getAsJsonObject();
  var frames=new JsonArray();
  var order=new java.util.ArrayList<Integer>();
  for(int i=0;i<clip.order.length;i++)order.add(i);
  order.add(to,order.remove(from));
  for(int step:order)append(frames,clip.order[step],delay(clip,step));
  root.getAsJsonObject("animation").add("frames",frames);
  return root.toString().getBytes(StandardCharsets.UTF_8);
 }
 static int ticks(Timeline clip,int tile){
  if(clip!=null)for(int i=0;i<clip.order.length;i++)
   if(clip.order[i]==tile)return (int)(clip.ends[i]-(i==0?0:clip.ends[i-1]));
  return 4;
 }
 // Duplicate after the selected tile, drop it, or retime it without losing other steps.
 static FrameStrip edit(BufferedImage sheet,byte[] meta,int tile,int delta,int delay){
  Timeline old=Timeline.parse(sheet,meta);
  int n=old==null?1:old.count,w=old==null?sheet.getWidth():old.w,h=old==null?sheet.getHeight():old.h;
  int count=n+delta;
  if(count<1||count*h>16384||(long)count*w*h>4194304||count>512)
   throw new IllegalArgumentException("Frame limit reached for this resolution.");
  var root=meta==null?new JsonObject():JsonParser.parseString(new String(meta,StandardCharsets.UTF_8)).getAsJsonObject();
  var out=new BufferedImage(w,h*count,BufferedImage.TYPE_INT_ARGB);
  for(int i=0;i<count;i++){
   int src=i-(i>tile||delta<0&&i==tile?delta:0);
   var frame=old==null?sheet:old.frame(src);
   out.setRGB(0,h*i,w,h,frame.getRGB(0,0,w,h,null,0,w),0,w);
  }
  if(count==1)root.remove("animation");
  else{
   var anim=old==null?new JsonObject():root.getAsJsonObject("animation");
   anim.addProperty("width",w);anim.addProperty("height",h);
   var frames=new JsonArray();
   boolean found=false;
   for(int i=0;i<(old==null?1:old.order.length);i++){
    int id=old==null?0:old.order[i];
    if(id==tile&&delta<0)continue;
    int time=old==null?4:(int)(old.ends[i]-(i==0?0:old.ends[i-1]));
    append(frames,id>tile?id+delta:id,id==tile&&delta==0?delay:time);
    if(id==tile&&!found){
     if(delta>0)append(frames,tile+1,time);
     found=true;
    }
   }
   if(!found&&delta>=0)append(frames,tile+delta,delay);
   if(frames.isEmpty())for(int i=0;i<count;i++)append(frames,i,4);
   if(frames.size()>65536)throw new IllegalArgumentException("Playback sequence too long.");
   anim.add("frames",frames);root.add("animation",anim);
  }
  return new FrameStrip(out,root.size()==0?null:root.toString().getBytes(StandardCharsets.UTF_8),Math.min(count-1,tile+Math.max(0,delta)));
 }
 private static void append(JsonArray frames,int id,int time){
  var step=new JsonObject();step.addProperty("index",id);step.addProperty("time",time);frames.add(step);
 }
}
