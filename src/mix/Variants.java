package mix;

import java.util.*;
import static mix.Library.ITEM;
import static mix.Catalog.BLOCK;

/** Map texture names to their logical item or block without merging material variants. */
final class Variants {
 static final Map<String,List<String>> groups=new LinkedHashMap<>();
 static final Map<String,String> owners=new HashMap<>();
 static void index(Collection<String> keys){
  Map<String,List<String>> byName=new LinkedHashMap<>();
  for(String key:keys){
   boolean block=key.startsWith(BLOCK);
   if(!block&&!key.startsWith(ITEM))continue;
   String n=key.substring(key.lastIndexOf('/')+1,key.length()-4);
   String id=block?n.replaceFirst("(_(side|top|bottom|front|back|end|inner|outer|overlay|on|off|lit|powered|unpowered|still|flow|corner|horizontal|vertical|stage)[0-9]*|_[0-9]+)+$",""):
    n.replaceFirst("(_in_hand|_cast|_broken|_pulling_[0-9]+|_standby|_blocking|_empty|_full|_overlay|_[0-9]+)$","");
   if(n.equals("crossbow_arrow")||n.equals("crossbow_firework"))id="crossbow";
   if(n.equals("rail_corner"))id="rail";
   byName.computeIfAbsent((block?BLOCK:ITEM)+id,k->new ArrayList<>()).add(key);
  }
  byName.forEach((name,keysForName)->{
   if(keysForName.size()<2)return;
   keysForName.sort(Comparator.comparingInt(k->priority(name,k)));
   String first=keysForName.getFirst();
   groups.put(first,List.copyOf(keysForName));
   for(String k:keysForName)owners.put(k,first);
  });
 }
 static int priority(String n,String k){
  if(k.endsWith("/sunflower_front.png"))return 0;
  if(k.equals(n+".png")||k.equals(n+"_standby.png"))return 0;
  if(k.contains("_pulling_")||k.contains("_side")||k.endsWith("_still.png"))return 1;
  if(k.endsWith("_bottom.png"))return 3;
  return 2;
 }
 static String root(String k){return owners.getOrDefault(k,k);}
 static List<String> all(String k){return groups.getOrDefault(root(k),List.of(k));}
 static boolean has(Library.Source s,String k){for(String part:all(k))if(s.all.containsKey(part))return true;return false;}
 static boolean saved(Library l,String k){for(String part:all(k))if(l.saved.contains(part))return true;return false;}
 static String available(String k,Catalog.Choice c,Library l){
  if(c.mode()==2||c.mode()==3)for(String part:all(k))
   if(c.mode()==2?l.saved.contains(part):c.pack().all.containsKey(part))return part;
  return k;
 }
}
