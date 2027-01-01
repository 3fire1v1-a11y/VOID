package mix;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import com.google.gson.*;

/** Sparse paint on the exposed walls of a flat sprite. Transparent paint inherits the sprite. */
final class Edges {
 static final Map<String,String> parents=new HashMap<>();
 static {
  try(var stream=Edges.class.getResourceAsStream("/void-tools.txt")){
   for(String line:new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().toList()){
    var fields=line.split(" ");parents.put(Library.ITEM+fields[0]+".png",fields[1]);
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static boolean supports(String k){return parents.containsKey(k);}
 static boolean solid(BufferedImage im,int x,int y){
  return x>=0&&y>=0&&x<im.getWidth()&&y<im.getHeight()&&(im.getRGB(x,y)>>>24)!=0;
 }
 static boolean exposed(BufferedImage im,int x,int y){
  return solid(im,x,y)&&(!solid(im,x-1,y)||!solid(im,x+1,y)||!solid(im,x,y-1)||!solid(im,x,y+1));
 }
 static int color(BufferedImage[] layers,int x,int y){
  int paint=layers[1].getRGB(x,y);
  return paint>>>24==0?layers[0].getRGB(x,y):paint;
 }
 static BufferedImage preview(BufferedImage[] layers,boolean ghost){
  var base=layers[0];int n=base.getWidth();
  var out=new BufferedImage(n,n,2);
  for(int y=0;y<n;y++)for(int x=0;x<n;x++){
   if(exposed(base,x,y))out.setRGB(x,y,color(layers,x,y));
   else if(ghost&&solid(base,x,y))out.setRGB(x,y,0x35000000|(base.getRGB(x,y)&0xffffff));
  }
  return out;
 }
 static boolean painted(BufferedImage[] layers){
  for(int y=0;y<layers[0].getHeight();y++)for(int x=0;x<layers[0].getWidth();x++)
   if(solid(layers[1],x,y)&&exposed(layers[0],x,y))return true;
  return false;
 }
 static JsonArray vec(float... v){var a=new JsonArray();for(float f:v)a.add(f);return a;}
 static JsonObject side(String texture,float... uv){
  var f=new JsonObject();f.addProperty("texture","#"+texture);f.add("uv",vec(uv));return f;
 }
 static JsonObject element(JsonArray elements,float x,float y,float x2,float y2){
  var e=new JsonObject();e.add("from",vec(x,y,7.5f));e.add("to",vec(x2,y2,8.5f));
  var faces=new JsonObject();e.add("faces",faces);elements.add(e);return faces;
 }
 static void build(Library lib,String key,BufferedImage[] layers,Map<String,byte[]> data)throws IOException{
  if(!painted(layers))return;
  var base=layers[0];int n=base.getWidth();float step=16f/n;
  String id=Faces.name(key),edge="item/void_edges/"+id;
  var model=new JsonObject();model.addProperty("gui_light","front");
  var display=new JsonObject();
  for(String template:List.of("generated","handheld",parents.get(key))){
   byte[] b=Catalog.read("assets/minecraft/models/item/"+template+".json",new Catalog.Choice("",null,0),lib);
   var props=JsonParser.parseString(new String(b,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("display");
   if(props!=null)props.entrySet().forEach(e->display.add(e.getKey(),e.getValue()));
  }
  model.add("display",display);
  var textures=new JsonObject();textures.addProperty("sprite","minecraft:item/"+id);
  textures.addProperty("particle","#sprite");textures.addProperty("edge","minecraft:"+edge);model.add("textures",textures);
  var elements=new JsonArray();model.add("elements",elements);
  var main=element(elements,0,0,16,16);
  main.add("south",side("sprite",0,0,16,16));main.add("north",side("sprite",16,0,0,16));
  for(int y=0;y<n;y++)for(int x=0;x<n;x++){
   if(!exposed(base,x,y))continue;
   if(elements.size()>8192)throw new IOException("Too many edge pixels. Try a smaller canvas.");
   float u=x*step,v=y*step;
   var f=element(elements,u,16-v-step,u+step,16-v);
   var pixel=side("edge",u+step*.25f,v+step*.25f,u+step*.75f,v+step*.75f);
   if(!solid(base,x+1,y))f.add("east",pixel);
   if(!solid(base,x-1,y))f.add("west",pixel);
   if(!solid(base,x,y-1))f.add("up",pixel);
   if(!solid(base,x,y+1))f.add("down",pixel);
  }
  var out=new ByteArrayOutputStream();ImageIO.write(preview(layers,false),"png",out);
  data.put(Catalog.ROOT+edge+".png",out.toByteArray());
  data.put("assets/minecraft/models/item/"+id+".json",model.toString().getBytes(StandardCharsets.UTF_8));
 }
}
