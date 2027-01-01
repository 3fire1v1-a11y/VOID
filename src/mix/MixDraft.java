package mix;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** One client-session draft. Only the source and selected paths are held between screens. */
final class MixDraft {
 record Pick(int mode,Path pack,String label,List<String> files,boolean group){
  boolean matches(Catalog.Choice c){
   return mode==c.mode()&&Objects.equals(pack,c.pack()==null?null:c.pack().path);
  }
  Catalog.Choice resolve(Library lib)throws IOException{
   if(pack==null)return new Catalog.Choice(label,null,mode);
   for(var s:lib.sources)if(s.path.equals(pack))return new Catalog.Choice(label,s,mode);
   throw new IOException("Missing pack "+label+". Rescan or undo this choice.");
  }
 }
 static final Map<String,Pick> picks=new LinkedHashMap<>();
 static void select(String key,Catalog.Choice choice,List<String> files,boolean group){
  if(choice.mode()==1){picks.remove(key);return;}
  picks.put(key,new Pick(choice.mode(),choice.pack()==null?null:choice.pack().path,choice.label(),List.copyOf(files),group));
 }
 static void disable(String key){picks.put(key,new Pick(-1,null,"Use active packs",List.of(),false));}

 private static void backup(Map<Path,byte[]> saved,Path p)throws IOException{
  if(!saved.containsKey(p))saved.put(p,Files.exists(p)?Files.readAllBytes(p):null);
 }
 static void commit(Library lib)throws IOException{
  if(picks.isEmpty()){lib.build();return;}
  var backup=new LinkedHashMap<Path,byte[]>();
  var saved=new HashSet<>(lib.saved);var off=new HashSet<>(lib.off);
  var labels=new Properties();labels.putAll(lib.labels);boolean art=lib.art;
  try{
   for(var item:picks.entrySet()){
    String key=item.getKey();Pick p=item.getValue();
    if(p.mode==-1){Variants.all(key).forEach(lib::restore);continue;}
    lib.art=true;
    if(p.mode==2){Variants.all(key).forEach(lib.off::remove);continue;}
    var source=p.resolve(lib);
    if(p.group)for(String k:Variants.all(key))if(!p.files.contains(k)&&lib.saved.contains(k))lib.restore(k);
    for(String k:p.files){
     var image=Catalog.image(k,source,lib);
     backup(backup,lib.path(k));backup(backup,lib.path(k+".mcmeta"));
     if(Faces.supports(k)||Edges.supports(k))backup(backup,Faces.path(lib,k));
     lib.storeArt(k,image.image(),image.meta());
    }
    lib.labels.setProperty(key,p.label);
   }
   lib.build();
  }catch(IOException|RuntimeException failure){
   lib.saved.clear();lib.saved.addAll(saved);lib.off.clear();lib.off.addAll(off);
   lib.labels.clear();lib.labels.putAll(labels);lib.art=art;
   for(var entry:backup.entrySet())try{
    if(entry.getValue()==null)Files.deleteIfExists(entry.getKey());
    else Files.write(entry.getKey(),entry.getValue());
   }catch(IOException e){failure.addSuppressed(e);}
   throw failure;
  }
  picks.clear();
 }
}
