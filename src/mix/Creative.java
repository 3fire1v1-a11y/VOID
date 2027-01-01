package mix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Creative {
 static final Map<String,List<String>> textures=new LinkedHashMap<>();
 static {
  try(var stream=Creative.class.getResourceAsStream("/creative-items.txt")){
   for(String line:new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().toList()){
    var cols=line.split(" ");
    var list=new LinkedHashSet<String>();
    for(int i=1;i<cols.length;i++){
     String png=Catalog.ROOT+cols[i]+".png";
     if(Catalog.KEYS.contains(png))list.add(Variants.root(png));
    }
    if(!list.isEmpty())textures.put(cols[0],List.copyOf(list));
   }
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 record Entry(String id,String name,String search,ItemStack stack,List<String> parts){}
 record Group(String title,List<String> cards){}
 final Map<String,Entry> byId=new HashMap<>();
 final Map<String,Entry> entries=new HashMap<>();
 final List<Group> groups=new ArrayList<>();
 final Map<String,Set<String>> shared=new HashMap<>();
 void add(List<String> list,String id,ItemStack stack){
  var keys=textures.get(id);
  if(keys==null)return;
  if(stack==null){
   var item=Registries.ITEM.get(net.minecraft.util.Identifier.ofVanilla(id));
   if(item!=null)stack=item.getDefaultStack();
  }
  String name=stack==null?id.replace('_',' '):stack.getName().getString();
  StringBuilder extra=new StringBuilder();
  if(stack!=null){
   var ench=stack.get(net.minecraft.component.DataComponentTypes.STORED_ENCHANTMENTS);
   if(ench!=null)for(var pair:ench.getEnchantmentEntries())
    extra.append(" ").append(net.minecraft.enchantment.Enchantment.getName(pair.getKey(),pair.getIntValue()).getString());
   var painting=stack.get(net.minecraft.component.DataComponentTypes.PAINTING_VARIANT);
   if(painting!=null)painting.getKey().ifPresent(key->extra.append(" ").append(key.getValue().getPath().replace('_',' ')));
  }
  if(!extra.isEmpty())name=extra.toString().strip();
  String token="#"+entries.size();
  entries.put(token,new Entry(id,name,Catalog.normalize(id+" "+name+" "+String.join(" ",keys.stream().flatMap(k->Variants.all(k).stream()).toList())),stack,keys));
  byId.putIfAbsent(id,entries.get(token));
  list.add(token);
  for(var k:keys)shared.computeIfAbsent(k,z->new HashSet<>()).add(id);
 }
 Creative(MinecraftClient client){
  if(client.world!=null&&client.player!=null){
   var registry=client.world.getRegistryManager();
   boolean operator=client.player.isCreativeLevelTwoOp()&&client.options.getOperatorItemsTab().getValue();
   if(ItemGroups.updateDisplayContext(client.world.getEnabledFeatures(),operator,registry)){
    var search=client.player.networkHandler.getSearchManager();
    var stacks=List.copyOf(ItemGroups.getSearchGroup().getDisplayStacks());
    search.addItemTooltipReloader(registry,stacks);search.addItemTagReloader(stacks);
   }
   for(var group:ItemGroups.getGroups()){
    if(group.getType()!=ItemGroup.Type.CATEGORY)continue;
    var list=new ArrayList<String>();
    // Search also exposes variants such as lower enchantment levels.
    var display=new ArrayList<>(group.getDisplayStacks());
    for(var stack:group.getSearchTabStacks()){
     if(display.stream().noneMatch(s->ItemStack.areItemsAndComponentsEqual(s,stack)))display.add(stack);
    }
    for(var stack:display){
     var id=Registries.ITEM.getId(stack.getItem());
     if(id.getNamespace().equals("minecraft"))add(list,id.getPath(),stack);
    }
    if(!list.isEmpty())groups.add(new Group(group.getDisplayName().getString(),list));
   }
  }
  if(groups.isEmpty()){
   var list=new ArrayList<String>();
   for(String id:textures.keySet())add(list,id,null);
   groups.add(new Group("Creative",list));
  }
 }
}
