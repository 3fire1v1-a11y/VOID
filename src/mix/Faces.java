package mix;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

// A cube_all block can use six independent face textures without modifying any blockstates.
final class Faces {
 static final String[] LABEL={"Front","Right","Back","Left","Up","Down"};
 static final String[] DIR={"south","east","north","west","up","down"};
 static final Set<String> CUBES;
 static final Map<String,Boolean> columns=new HashMap<>();
 static {
  try(var stream=Faces.class.getResourceAsStream("/void-columns.txt")){
   for(String line:new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().toList())
    columns.put(line.split(" ")[0],line.endsWith(" horizontal"));
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static {
  try(var stream=Faces.class.getResourceAsStream("/void-cubes.txt")){
   CUBES=Set.copyOf(new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().toList());
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 static String name(String key){return key.substring(key.lastIndexOf('/')+1,key.length()-4);}
 static boolean supports(String k){return k.startsWith(Catalog.BLOCK)&&(CUBES.contains(name(k))||columns.containsKey(name(k)));}
 static Path path(Library l,String key){return l.config.resolve(Edges.supports(key)?"edges":"sides").resolve(name(key)+".png");}
 static void save(Library l,String key,BufferedImage[] faces)throws IOException{
  if(!supports(key)&&!Edges.supports(key))return;
  Path file=path(l,key);
  if(faces==null||Edges.supports(key)&&!Edges.painted(faces)){Files.deleteIfExists(file);return;}
  int size=faces[0].getWidth();
  if(size>1024)throw new IOException("Faces support up to 1024 px");
  var sheet=new BufferedImage(size,size*faces.length,2);
  var g=sheet.createGraphics();
  for(int i=0;i<faces.length;i++)g.drawImage(faces[i],0,i*size,null);
  g.dispose();Files.createDirectories(file.getParent());
  Path tmp=Files.createTempFile(l.config,"faces",".tmp");
  try{
   if(!ImageIO.write(sheet,"png",tmp.toFile()))throw new IOException("Cannot encode faces");
   Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
  }finally{Files.deleteIfExists(tmp);}
 }
 static BufferedImage[] load(Library l,String key)throws IOException{
  if(!supports(key)&&!Edges.supports(key)||!Files.isRegularFile(path(l,key)))return null;
  BufferedImage sheet=Library.decode(Files.readAllBytes(path(l,key)));
  int size=sheet.getWidth(),count=Edges.supports(key)?2:6;
  if(size>1024||sheet.getHeight()!=count*size)throw new IOException("Invalid cube sheet");
  BufferedImage[] faces=new BufferedImage[count];
  for(int i=0;i<count;i++)faces[i]=sheet.getSubimage(0,i*size,size,size);
  return faces;
 }
 static void build(Library lib,String key,Map<String,byte[]> data)throws IOException{
  var faces=load(lib,key);if(faces==null)return;
  if(Edges.supports(key)){Edges.build(lib,key,faces,data);return;}
  String n=name(key);
  var model=new com.google.gson.JsonObject();model.addProperty("parent","minecraft:block/cube");
  var textures=new com.google.gson.JsonObject();textures.addProperty("particle","minecraft:block/"+n);
  for(int i=0;i<6;i++){
   String f="block/void_faces/"+n+"_"+DIR[i];
   textures.addProperty(DIR[i],"minecraft:"+f);
   var buf=new ByteArrayOutputStream();ImageIO.write(faces[i],"png",buf);
   data.put(Catalog.ROOT+f+".png",buf.toByteArray());
  }
  model.add("textures",textures);
  if(Boolean.TRUE.equals(columns.get(n))){
   model.addProperty("parent","minecraft:block/cube_column_horizontal");
   data.put("assets/minecraft/models/block/"+n+"_horizontal.json",model.toString().getBytes(StandardCharsets.UTF_8));
   model.addProperty("parent","minecraft:block/cube");
  }
  data.put("assets/minecraft/models/block/"+n+".json",model.toString().getBytes(StandardCharsets.UTF_8));
 }
}
