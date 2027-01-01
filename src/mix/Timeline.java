package mix;

import java.awt.image.BufferedImage;
import java.awt.AlphaComposite;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import java.util.*;

// Uses the same 20 Hz clock and row-major texture tiles as resource pack animations.
final class Timeline {
 final BufferedImage sheet;
 final int w,h,columns,count;
 final int[] order;
 final long[] ends;
 final boolean interpolate;
 final long duration;
 int step;
 private long offset,start;
 boolean playing;
 private BufferedImage blend;
 private Timeline(BufferedImage sheet,JsonObject a,int sw,int sh){
  this.sheet=sheet;

  w=a.has("width")?a.get("width").getAsInt():a.has("height")?sw:Math.min(sw,sh);
  h=a.has("height")?a.get("height").getAsInt():a.has("width")?sh:Math.min(sw,sh);
  if(w<=0||h<=0||sw%w!=0||sh%h!=0)throw new IllegalArgumentException("Invalid frame dimensions");
  columns=sw/w;count=columns*(sh/h);
  int time=a.has("frametime")?a.get("frametime").getAsInt():1;
  interpolate=a.has("interpolate")&&a.get("interpolate").getAsBoolean();
  JsonArray list=a.getAsJsonArray("frames");
  boolean auto=list==null||list.isEmpty();
  int n=auto?count:list.size();
  if(n<1||n>65536||time<1)throw new IllegalArgumentException("Invalid playback sequence");
  order=new int[n];ends=new long[n];long ticks=0;
  for(int i=0;i<n;i++){
   int frame=i,delay=time;
   if(!auto){
    var entry=list.get(i);
    if(entry.isJsonObject()){
     var f=entry.getAsJsonObject();frame=f.get("index").getAsInt();
     if(f.has("time"))delay=f.get("time").getAsInt();
    }else frame=entry.getAsInt();
   }
   if(frame<0||frame>=count||delay<1)throw new IllegalArgumentException("Invalid animation step");
   order[i]=frame;ends[i]=ticks+=delay;
  }
  duration=ticks;
 }
 static boolean animated(int w,int h,byte[] meta){
  if(w<=0||h<=0||w>16384||h>16384||(long)w*h>16777216)return false;
  try{
   var json=JsonParser.parseString(new String(meta,StandardCharsets.UTF_8)).getAsJsonObject();
   if(!json.has("animation"))return false;
   return new Timeline(null,json.getAsJsonObject("animation"),w,h).order.length>1;
  }catch(RuntimeException malformed){return false;}
 }
 static Timeline parse(BufferedImage im,byte[] meta){
  if(meta==null)return null;
  try{
   var json=JsonParser.parseString(new String(meta,StandardCharsets.UTF_8)).getAsJsonObject();
   if(!json.has("animation"))return null;
   var timeline=new Timeline(im,json.getAsJsonObject("animation"),im.getWidth(),im.getHeight());
   return timeline.count>1?timeline:null;
  }catch(RuntimeException malformed){return null;}
 }
 int tile(){return order[step];}
 BufferedImage frame(int id){return sheet.getSubimage(id%columns*w,id/columns*h,w,h);}
 void seek(int i){step=Math.floorMod(i,order.length);offset=step==0?0:ends[step-1];start=System.nanoTime();playing=false;}
 void toggle(){start=System.nanoTime();playing=!playing;}
 boolean advance(long now){
  if(!playing)return false;
  long dt=(now-start)/50000000L;
  if(dt<=0)return false;
  start+=dt*50000000L;offset=(offset+dt)%duration;
  int old=step,idx=Arrays.binarySearch(ends,offset+1);
  step=idx<0?-idx-1:idx;
  return step!=old||interpolate;
 }
 BufferedImage current(){
  var f=frame(tile());
  if(!interpolate)return f;
  long from=step==0?0:ends[step-1];
  float fraction=(offset-from)/(float)(ends[step]-from);
  if(fraction<=0)return f;
  if(blend==null)blend=new BufferedImage(w,h,2);
  var g=blend.createGraphics();g.setComposite(AlphaComposite.Src);g.drawImage(f,0,0,null);
  g.setComposite(AlphaComposite.SrcOver.derive(fraction));g.drawImage(frame(order[(step+1)%order.length]),0,0,null);g.dispose();
  return blend;
 }
}
