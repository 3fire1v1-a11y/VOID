package mix;

import java.util.*;

final class UiAssets {
 static final String ROOT=Catalog.ROOT+"gui/";
 static final int FIRST=20;
 static final String[] names={"Buttons & widgets","HUD","Inventory","Containers","Tooltips & menus","Recipe book","Boss bars","Titles","Advancements","Multiplayer","Other UI"};
 static boolean group(int id){return id>=FIRST&&id<FIRST+names.length;}
 static boolean gui(String key){return key.startsWith(ROOT);}
 static String path(String key){return key.substring(ROOT.length(),key.length()-4).replaceFirst("^sprites/","");}
 static int section(String key){
  String p=path(key);
  return FIRST+switch(p.split("/")[0]){
   case "widget" -> 0;
   case "hud","spectator" -> 1;
   case "container" -> p.contains("inventory")||p.contains("hotbar")?2:3;
   case "tooltip","dialog","popup","toast","notification","tab_header_background" -> 4;
   case "recipe_book" -> 5;
   case "boss_bar" -> 6;
   case "title" -> 7;
   case "advancements" -> 8;
   case "server_list","player_list","realms","social_interactions","realm_status","pending_invite" -> 9;
   default -> p.contains("menu")||p.contains("separator")?4:10;
  };
 }
 static String title(String key){
  String p=path(key).replaceFirst("^(widget|hud|container|title|advancements|recipe_book|boss_bar)/","").replace('_',' ').replace("/"," / ");
  return Character.toUpperCase(p.charAt(0))+p.substring(1);
 }
 static final Map<Integer,List<String>> groups=new LinkedHashMap<>();
 static {
  for(int i=0;i<names.length;i++)groups.put(FIRST+i,new ArrayList<>());
  for(String k:Catalog.ALL)if(gui(k))groups.get(section(k)).add(k);
  for(var keys:groups.values())keys.sort(Comparator.comparingInt(k->path(k).startsWith("widget/button")||path(k).startsWith("hud/hotbar")||path(k).equals("container/inventory")?0:1));
 }
 static List<String> search(int id,String[] terms){
  var hits=new ArrayList<String>();
  String group=Catalog.normalize("ui "+names[id-FIRST]);
  outer:for(String k:groups.get(id)){
   for(String term:terms)if(!group.contains(term)&&!Catalog.words.get(k).contains(term))continue outer;
   hits.add(k);
  }
  return hits;
 }
}
