package mix;
import java.nio.file.Files;
import java.util.Map;

final class Flames {
 private static final String[] BASE={Catalog.BLOCK+"fire_",Catalog.BLOCK+"soul_fire_"};
 static boolean is(String key){
  for(String base:BASE)if((base+"0.png").equals(key)||(base+"1.png").equals(key))return true;
  return false;
 }
 static String other(String key){return key.substring(0,key.length()-5)+(key.endsWith("0.png")?"1.png":"0.png");}
 static boolean needsRepair(Library lib){
  if(!lib.art)return false;
  for(String base:BASE)for(int n=0;n<2;n++){
   String k=base+n+".png";
   if(lib.saved.contains(k)&&!lib.off.contains(k)&&Files.isRegularFile(lib.out.resolve(k))&&!Files.exists(lib.out.resolve(other(k))))return true;
  }
  return false;
 }
 static void complete(Map<String,byte[]> data){
  for(String base:BASE)for(int n=0;n<2;n++){
   String k=base+n+".png",pair=other(k);
   if(data.containsKey(k)&&!data.containsKey(pair)){
    data.put(pair,data.get(k));
    if(data.containsKey(k+".mcmeta"))data.put(pair+".mcmeta",data.get(k+".mcmeta"));
   }
  }
 }
}
