package mix;
import java.io.*;
import java.util.*;
import com.google.gson.*;
import java.nio.charset.StandardCharsets;

// Resolve only names within the chosen pack. JSON and property references are never filesystem paths.
final class SkyIndex {
 final Map<String,String> png=new HashMap<>(),defs=new TreeMap<>();
 void accept(String key,String entry){
  if(key.endsWith(".png"))png.putIfAbsent(key,entry);
  else if((key.endsWith(".properties")||key.endsWith(".json"))&&
    (key.contains("/sky/world0/")||key.startsWith("assets/fabricskyboxes/sky/")||key.contains("/skyboxes/")))defs.putIfAbsent(key,entry);
 }
 private record Ref(String key,int slot,int rank){}
 private Ref resolve(String name,byte[] buf){
  String texture;int slot=0,rank=80;
  try{
   if(name.endsWith(".json")){
    var data=JsonParser.parseString(new String(buf,StandardCharsets.UTF_8)).getAsJsonObject();
    if(!data.has("texture")||name.contains("invisible"))return null;
    texture=data.get("texture").getAsString();
    var props=data.getAsJsonObject("properties");
    var fade=props==null?null:props.getAsJsonObject("fade");
    if(fade!=null&&fade.has("startFadeIn")){
     double start=fade.get("startFadeIn").getAsDouble();
     if(start>=11800&&start<=21000)slot=1;
     if(fade.has("endFadeOut")){
      double span=(24000+fade.get("endFadeOut").getAsDouble()-start)%24000;
      rank+=span>7000?40:-40;
     }
    }
   }else{
    Properties p=new Properties();p.load(new ByteArrayInputStream(buf));
    texture=p.getProperty("source","./"+name.substring(name.lastIndexOf('/')+1).replace(".properties",".png"));
    int hour=Integer.parseInt(p.getProperty("startFadeIn","6:00").strip().split(":")[0]);
    if(hour>=18||hour<4)slot=1;
    if(hour>=17&&hour<=18&&p.getProperty("endFadeOut","").startsWith("19"))rank-=50;
   }
   String ref=texture.trim().toLowerCase(Locale.ROOT);
   if(ref.contains("..")||ref.contains("\\"))return null;
   if(ref.contains(":"))ref="assets/"+ref.replace(':','/');
   else if(ref.startsWith("~/"))ref="assets/minecraft/optifine/"+ref.substring(2);
   else if(ref.startsWith("/"))ref="assets/minecraft/"+ref.substring(1);
   else if(ref.startsWith("optifine/")||ref.startsWith("textures/"))ref="assets/minecraft/"+ref;
   else ref=name.substring(0,name.lastIndexOf('/')+1)+(ref.startsWith("./")?ref.substring(2):ref);
   if(!ref.endsWith(".png"))ref+=".png";
   if(!png.containsKey(ref))return null;
   return new Ref(ref,slot,rank);
  }catch(Exception e){return null;}
 }
 void finish(Library.Source pack){
  var refs=new ArrayList<Ref>();int limit=96;
  for(var def:defs.entrySet()){
   if(--limit<0)break;
   try{var ref=resolve(def.getKey(),pack.rawBytes(def.getValue(),131072,false));if(ref!=null)refs.add(ref);}catch(Exception ignored){}
  }
  for(String name:pack.names.keySet()){
   if(name.endsWith(".png")&&!name.startsWith(Library.ITEM)&&!name.startsWith(Library.ENV))refs.add(new Ref(name,0,10));
  }
  int[] best={0,0};
  var sizes=new HashMap<String,Integer>();
  for(var r:refs){
   String key=r.key,base=key.substring(key.lastIndexOf('/')+1);int idx=r.slot,score=r.rank;
   if(base.matches(".*(sunflare|mask|sunrise|sunset|moon|stars[.]|sun[.]|rainbow|lightning).*"))continue;
   if(base.equals("day.png")){idx=0;score+=180;}
   if(base.contains("night")||base.contains("starfield")){idx=1;score+=base.contains("night")?160:28;}
   if(base.equals("cloud1.png"))score+=20;
   if(base.equals("cloud2.png"))score-=28;
   if(key.contains("/day/"))score-=10;
   if(score<=best[idx]||sizes.size()>100)continue;
   try{
    if(!sizes.containsKey(key)){
     var bin=new DataInputStream(new ByteArrayInputStream(pack.rawBytes(png.get(key),24,true)));
     bin.skipNBytes(16);int w=bin.readInt(),h=bin.readInt();
     sizes.put(key,w>=3&&w<=8192&&w*2L==h*3L?w:0);
    }
    int w=sizes.get(key);if(w==0)continue;
    if(w>4096)score-=9;
    if(score>best[idx]){
     pack.names.putIfAbsent(key,png.get(key));best[idx]=score;
     pack.sky[idx]=key;pack.has[2]=true;
    }
   }catch(IOException ignored){}
  }
  if(Objects.equals(pack.sky[1],pack.sky[0]))pack.sky[1]=null;
  png.clear();defs.clear();
 }
}
