package mix;

import java.util.HashMap;

public class FlamesTest {
 public static void main(String[] args){
  for(String name:new String[]{"fire_","soul_fire_"})for(int i=0;i<2;i++){
   String first=Catalog.BLOCK+name+i+".png",second=Catalog.BLOCK+name+(1-i)+".png";
   if(!Flames.is(first)||!Flames.other(first).equals(second))throw new AssertionError(first);
   var data=new HashMap<String,byte[]>();
   byte[] image={1},meta={2},other={3};
   data.put(first,image);data.put(first+".mcmeta",meta);
   Flames.complete(data);
   if(data.size()!=4||data.get(second)!=image||data.get(second+".mcmeta")!=meta)throw new AssertionError("Incomplete pair");
   data.put(second,other);data.remove(second+".mcmeta");
   Flames.complete(data);
   if(data.get(second)!=other||data.containsKey(second+".mcmeta"))throw new AssertionError("Replaced pack art");
  }
  if(Flames.is(Catalog.BLOCK+"fire_coral.png"))throw new AssertionError("Fire coral");
 }
}
