package mix;
import java.util.*;
import java.util.function.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.awt.image.BufferedImage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

final class Catalog {
 static final String ROOT="assets/minecraft/textures/";
 static final List<String> ALL;
 static final Set<String> KEYS;
 static final String BLOCK=ROOT+"block/";
 static final String[] TABS={"PvP","Creative","Saved","Sword","Axe","Mace","Spear","Spear Mace","Cart","UHC","Pot","Netherite Pot","SMP","Diamond SMP","Vanilla","Bow","Trident","Legacy DiaSMP"};
 static final String[] MODES={
  "diamond_sword netherite_sword iron_sword copper_sword golden_sword stone_sword wooden_sword golden_apple",
  "diamond_axe netherite_axe iron_axe copper_axe golden_axe stone_axe wooden_axe diamond_sword bow crossbow_standby arrow",
  "mace wind_charge elytra firework_rocket ender_pearl totem_of_undying netherite_sword golden_apple heavy_core",
  "diamond_spear netherite_spear iron_spear copper_spear golden_spear stone_spear wooden_spear",
  "netherite_spear mace wind_charge diamond_spear iron_spear elytra firework_rocket ender_pearl totem_of_undying golden_apple",
  "tnt_minecart minecart @rail @powered_rail @detector_rail @activator_rail bow crossbow_standby arrow flint_and_steel fire_charge water_bucket diamond_sword @tnt_side @tnt_top @tnt_bottom @cobblestone",
  "golden_apple diamond_sword lava_bucket water_bucket bucket fishing_rod bow arrow crossbow_standby diamond_axe iron_axe diamond_pickaxe golden_carrot cooked_beef flint_and_steel @cobblestone @oak_planks",
  "splash_potion potion_overlay potion lingering_potion glass_bottle diamond_sword ender_pearl cooked_beef golden_carrot golden_apple",
  "netherite_chestplate splash_potion netherite_sword potion_overlay potion lingering_potion glass_bottle ender_pearl golden_carrot golden_apple",
  "totem_of_undying netherite_sword ender_pearl golden_apple enchanted_golden_apple netherite_axe netherite_pickaxe experience_bottle cobweb wind_charge water_bucket lava_bucket golden_carrot cooked_beef splash_potion potion potion_overlay @obsidian @cobweb",
  "diamond_chestplate diamond_sword golden_apple ender_pearl diamond_axe diamond_pickaxe totem_of_undying water_bucket lava_bucket wind_charge cooked_beef golden_carrot experience_bottle splash_potion potion potion_overlay @cobweb @cobblestone",
  "end_crystal @obsidian @respawn_anchor_side0 @respawn_anchor_top @respawn_anchor_top_off @glowstone totem_of_undying ender_pearl golden_apple enchanted_golden_apple netherite_sword netherite_pickaxe netherite_axe experience_bottle golden_carrot @bedrock @cobweb",
  "bow arrow spectral_arrow tipped_arrow_base tipped_arrow_head bow_pulling_0 bow_pulling_1 bow_pulling_2 crossbow_standby crossbow_arrow crossbow_firework crossbow_pulling_0 crossbow_pulling_1 crossbow_pulling_2 golden_apple",
  "trident water_bucket bucket ender_pearl wind_charge elytra firework_rocket golden_apple cooked_beef diamond_sword",
  "diamond_axe diamond_sword diamond_pickaxe golden_apple ender_pearl water_bucket lava_bucket fishing_rod fishing_rod_cast bow arrow cooked_beef potion splash_potion potion_overlay experience_bottle @cobblestone @obsidian @cobweb"
 };
 static final Map<String,String> words=new HashMap<>();
 static final List<List<String>> tabs=new ArrayList<>();
 static String id(String n){return (n.startsWith("@")?BLOCK+n.substring(1):Library.ITEM+n)+".png";}
 static void add(List<String> l,String n){String k=id(n);if(KEYS.contains(k)&&!l.contains(k))l.add(k);}
 static {
  try(var stream=Catalog.class.getResourceAsStream("/void-textures.txt")){
   ALL=List.copyOf(new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().filter(n->n.endsWith(".png")&&!n.contains("..")&&(n.equals("pack.png")||n.startsWith(ROOT))).toList());
   KEYS=Set.copyOf(ALL);
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
  Variants.index(ALL);for(String name:TABS)tabs.add(new ArrayList<>());
  LinkedHashSet<String> gear=new LinkedHashSet<>();
  for(int m=0;m<MODES.length;m++){
   List<String> l=tabs.get(m+3);
   for(String n:MODES[m].split(" "))add(l,n);
   if(m==3||m==4)for(String mat:Library.MATERIALS)add(l,mat+"_spear_in_hand");
   if(m==1||m==5||m==6)for(String n:"bow_pulling_0 bow_pulling_1 bow_pulling_2 crossbow_arrow crossbow_firework crossbow_pulling_0 crossbow_pulling_1 crossbow_pulling_2 spectral_arrow tipped_arrow_base tipped_arrow_head".split(" "))add(l,n);
   if(m==6)add(l,"fishing_rod_cast");
   if(m==2||m==4)add(l,"broken_elytra");
   String mat=switch(m){case 0,1,6,7,10,12,13,14->"diamond";default->"netherite";};
   for(String slot:List.of("helmet","chestplate","leggings","boots"))add(l,mat+"_"+slot);
   l.removeIf(k->k.contains("bow_pulling_")||k.endsWith("crossbow_arrow.png")||k.endsWith("crossbow_firework.png")||k.contains("tipped_arrow_"));
   gear.addAll(l);
  }
  tabs.get(0).addAll(gear);
  var available=new LinkedHashSet<String>();
  for(String k:ALL)if(k.startsWith(BLOCK)||k.startsWith(Library.ITEM)||k.startsWith(UiAssets.ROOT))available.add(Variants.root(k));
  for(var keys:Creative.textures.values())available.addAll(keys);
  tabs.get(1).addAll(available);
  tabs.get(2).addAll(gear);
  for(String k:tabs.get(1))if(!gear.contains(k))tabs.get(2).add(k);
  for(var tab:tabs){
   var roots=new LinkedHashSet<String>();
   for(String k:tab)roots.add(Variants.root(k));
   tab.clear();tab.addAll(roots);
  }
  for(String k:tabs.get(2))words.put(k,normalize(String.join(" ",Variants.all(k))));
 }
 static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip();}
 static String shortPath(String k){return k.substring(ROOT.length());}
 static String title(String k){
  if(UiAssets.gui(k))return UiAssets.title(k);
  if(Variants.groups.containsKey(k)){
    String n=k.substring(k.lastIndexOf('/')+1,k.length()-4).replaceFirst("(_(standby|side|top|bottom|front|still|flow|on|off)[0-9]*|_[0-9]+)+$","").replace('_',' ');
    return Character.toUpperCase(n.charAt(0))+n.substring(1);
   }
  String p=k.substring(k.lastIndexOf('/')+1,k.length()-4).replace('_',' ');
  return Character.toUpperCase(p.charAt(0))+p.substring(1);
 }
 static List<String> search(int tab,String query,Library lib){
  var list=tabs.get(tab);String q=normalize(query);
  if(q.isEmpty()&&tab!=2)return list;
  String[] terms=q.split(" ");List<String> result=new ArrayList<>();
  outer:for(String k:list){
   if(tab==2&&!Variants.saved(lib,k))continue;
   for(String part:terms)if(!words.get(k).contains(part))continue outer;
   result.add(k);
  }
  if(!q.isEmpty())result.sort(Comparator.comparingInt(k->normalize(title(k)).equals(q)?0:normalize(title(k)).startsWith(q)?1:2));
  return result;
 }


 record ImageData(BufferedImage image,byte[] meta){}
 record Choice(String label,Library.Source pack,int mode){}
 static List<Choice> options(Library lib,String k){
  var list=new ArrayList<Choice>();
  if(Variants.saved(lib,k))list.add(new Choice("Saved art",null,2));
  if(!k.equals("pack.png"))list.add(new Choice("Active packs",null,1));
  list.add(new Choice("Minecraft 1.21.11",null,0));
  for(var p:lib.sources.stream().sorted(Comparator.comparing(z->!lib.favorite(z))).toList())if(Variants.has(p,k))list.add(new Choice(p.title(),p,3));
  return list;
 }
 static byte[] read(String key,Choice choice,Library lib)throws IOException{
  if(choice.mode==2)return java.nio.file.Files.readAllBytes(lib.path(key));
  if(choice.mode==3)return choice.pack.full(key);
  var c=MinecraftClient.getInstance();
  var pack=c.getDefaultResourcePack();
  if(key.startsWith("pack.png")){
   var stream=pack.openRoot(key);
   if(stream==null)throw new IOException("No pack icon");
   try(var in=stream.get()){return in.readNBytes(8388608);}
  }
  var id=Identifier.of("minecraft",key.substring("assets/minecraft/".length()));
  if(choice.mode==4){
   for(var res:c.getResourceManager().getAllResources(id).reversed()){
    if(res.getPackId().equals("file/"+Library.NAME))continue;
    try(var in=res.getInputStream()){return in.readNBytes(33554432);}
   }
   throw new IOException("Missing underlying texture");
  }
  if(choice.mode==1)try(var in=c.getResourceManager().open(id)){return in.readNBytes(33554432);}
  var stream=pack.open(ResourceType.CLIENT_RESOURCES,id);
  if(stream==null)throw new IOException("Missing texture");
  try(var in=stream.get()){return in.readNBytes(33554432);}
 }
 static ImageData image(String k,Choice choice,Library lib)throws IOException{
  BufferedImage im=Library.decode(read(k,choice,lib));
  byte[] meta=null;
  try{meta=read(k+".mcmeta",choice,lib);}catch(IOException ignored){}
  if(meta==null&&UiAssets.gui(k)&&choice.mode()==3){
   // A texture-only override should retain the vanilla nine-slice or tile rules.
   try{meta=read(k+".mcmeta",new Choice("",null,0),lib);}catch(IOException ignored){}
  }
  return new ImageData(im,meta);
 }
}
