package mix;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

final class Library {
 static final String NAME="Weapon Mixer - Generated", ITEM="assets/minecraft/textures/item/",ENV="assets/minecraft/textures/environment/";
 static final String[] MATERIALS={"diamond","netherite","iron","golden","wooden","stone","copper"}, TYPES={"sword","spear","spear_in_hand"};
 static String key(int mat,int type){return MATERIALS[mat]+"_"+TYPES[type]+".png";}
 static final class Source {
  final Path path;
  final List<String> ui;
  final Set<String> motion=new HashSet<>();
  final Map<String,String> all=new HashMap<>();
  final Map<String,String> names=new TreeMap<>();
  final Map<String,String> skyFiles=new TreeMap<>();
  final SkyIndex indexer=new SkyIndex();
  final String[] sky=new String[2];
  final boolean[] has=new boolean[3];
  Source(Path p)throws IOException{
   path=p;
   if(Files.isDirectory(p)){
    try(var files=Files.walk(p.resolve("assets"),12)){
     files.filter(f->Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)).forEach(f->index(p.relativize(f).toString().replace('\\','/')));
    }
   }else try(var z=new ZipFile(p.toFile())){z.stream().filter(e->!e.isDirectory()).forEach(e->index(e.getName()));}
   ui=all.keySet().stream().filter(k->k.startsWith(UiAssets.ROOT)&&k.endsWith(".png")).sorted().toList();
   for(String n:names.keySet()){
    if(!n.endsWith(".png"))continue;
    if(n.startsWith(ITEM))has[n.contains("_sword.")?0:1]=true;
    else if(n.startsWith(ENV))has[2]=true;
   }
   String base=indexer.defs.keySet().stream().anyMatch(k->k.startsWith("assets/minecraft/optifine/sky/world0/"))?"optifine":"mcpatcher";
   indexer.defs.forEach((k,v)->{if(k.matches("assets/minecraft/"+base+"/sky/world0/sky[0-9]+[.]properties"))skyFiles.put(k,v);});
   if(!skyFiles.isEmpty()){skyFiles.putAll(indexer.png);has[2]=true;}
   indexer.finish(this);
   Variants.groups.forEach((key,parts)->{
    if(parts.stream().filter(all::containsKey).limit(2).count()==2)motion.add(key);
   });
   try(ZipFile scan=Files.isDirectory(path)?null:new ZipFile(path.toFile())){
    for(String k:all.keySet())if(Catalog.words.containsKey(Variants.root(k))&&all.containsKey(k+".mcmeta")){
     String png=all.get(k),meta=all.get(k+".mcmeta");
     try(InputStream head=scan==null?Files.newInputStream(path.resolve(png)):scan.getInputStream(scan.getEntry(png));
         InputStream json=scan==null?Files.newInputStream(path.resolve(meta)):scan.getInputStream(scan.getEntry(meta))){
      var data=new DataInputStream(head);data.skipNBytes(16);int w=data.readInt(),h=data.readInt();
      if(Timeline.animated(w,h,json.readNBytes(524288)))motion.add(Variants.root(k));
     }catch(Exception invalid){}
    }
   }
  }
  void index(String raw){
   if(raw.equals("pack.png"))all.put("pack.png",raw);
   int pos=raw.indexOf("assets/");
   if(pos<0||raw.startsWith("__MACOSX/")||raw.contains(".."))return;
   String s=raw.substring(pos).toLowerCase(Locale.ROOT).replace("textures/items/","textures/item/").replace("textures/blocks/","textures/block/");
   if(s.equals(Catalog.BLOCK+"web.png")||s.equals(Catalog.BLOCK+"web.png.mcmeta"))s=s.replace("/web.png","/cobweb.png");
   indexer.accept(s,raw);
   if(!(s.endsWith(".png")||s.endsWith(".png.mcmeta")))return;
   if(Catalog.KEYS.contains(s.endsWith(".mcmeta")?s.substring(0,s.length()-7):s))all.putIfAbsent(s,raw);
   if(s.startsWith(ITEM)){
    if(!s.substring(ITEM.length()).matches("(wooden|stone|iron|copper|golden|diamond|netherite)_(sword|spear|spear_in_hand)\\.png(\\.mcmeta)?"))return;
   }else if(s.startsWith(ENV)){
    if(!s.substring(ENV.length()).matches("(clouds|end_sky|sun|celestial/sun|celestial/moon/[a-z_]+)\\.png(\\.mcmeta)?"))return;
   }else if(!(s.startsWith("assets/skybox/")||s.startsWith("assets/fabricskyboxes/sky/")||s.contains("/sky/world0/")||s.contains("/textures/sky/")||s.contains("/skyboxes/")))return;
   names.putIfAbsent(s,raw);
  }
  byte[] bytes(String n,int limit,boolean header)throws IOException{
   return rawBytes(names.get(n),limit,header);
  }
  byte[] full(String n)throws IOException{return rawBytes(all.get(n),33554432,false);}
  byte[] rawBytes(String name,int limit,boolean header)throws IOException{
   if(name==null)throw new IOException("Missing texture");
   try(ZipFile z=Files.isDirectory(path)?null:new ZipFile(path.toFile());
       InputStream in=z==null?Files.newInputStream(path.resolve(name)):z.getInputStream(z.getEntry(name))){
    var b=in.readNBytes(header?limit:limit+1);
    if(b.length>limit)throw new IOException("Texture too large");
    return b;
   }
  }
  byte[] read(String n)throws IOException{return bytes(n,32*1024*1024,false);}
  String title(){return path.getFileName().toString().replaceFirst("(?i)\\.zip$","").replaceAll("§.","");}
 }
 final Path root,config,out;
 final Set<String> stars=new TreeSet<>();
 boolean favorite(Source s){return s!=null&&stars.contains(s.path.toAbsolutePath().normalize().toString());}
 void star(Source s)throws IOException{
  String name=s.path.toAbsolutePath().normalize().toString();
  if(!stars.remove(name))stars.add(name);
  Files.write(config.resolve("favorites.txt"),stars);
 }
 final List<Source> sources=new ArrayList<>();
 final Set<String> saved=new HashSet<>(),off=new HashSet<>();
 Path path(String k){return config.resolve("textures").resolve(k);}
 void restore(String k){off.add(k);}
 void storeArt(String key,BufferedImage img,byte[] meta)throws IOException{storeArt(key,img,meta,null);}
 void storeArt(String key,BufferedImage img,byte[] meta,BufferedImage[] sides)throws IOException{
  if(!Catalog.KEYS.contains(key))throw new IOException("Unknown texture");
  Path dest=path(key);Files.createDirectories(dest.getParent());
  Path tmp=Files.createTempFile(config,"paint",".tmp");
  try{
   if(!ImageIO.write(img,"png",tmp.toFile()))throw new IOException("PNG write failed");
   Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);
   Path mc=path(key+".mcmeta");
   if(meta==null)Files.deleteIfExists(mc);else Files.write(mc,meta);
   Faces.save(this,key,sides);saved.add(key);off.remove(key);art=true;
  }finally{Files.deleteIfExists(tmp);}
 }
 final List<List<Source>> choices=List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
 final int[] pick=new int[3];
 final Properties labels=new Properties();
 boolean art;
 int skipped;
 Library(Path r,Path cfg,boolean extra)throws IOException{
  root=r;config=cfg;out=r.resolve(NAME);
  Files.createDirectories(config);Files.createDirectories(r);
  Path fav=config.resolve("favorites.txt");if(Files.isRegularFile(fav))stars.addAll(Files.readAllLines(fav));
  Properties pref=new Properties();
  if(Files.isRegularFile(out.resolve("selection.properties")))try(var in=Files.newInputStream(out.resolve("selection.properties"))){pref.load(in);}
  for(String name:pref.stringPropertyNames())if(name.startsWith("source."))labels.setProperty(name.substring(7),pref.getProperty(name));
  Path artDir=config.resolve("textures");
  if(Files.isDirectory(artDir))try(var paths=Files.walk(artDir)){
   paths.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).map(p->artDir.relativize(p).toString().replace((char)92,'/')).filter(Catalog.KEYS::contains).forEach(saved::add);
  }
  for(String k:saved)if(pref.getProperty("off."+k)!=null)off.add(k);
  art=Boolean.parseBoolean(pref.getProperty("art"));
  for(var l:choices)l.add(null);
  Set<Path> dirs=new LinkedHashSet<>();dirs.add(root);
  String app=System.getenv("APPDATA");
  if(extra&&app!=null){
   dirs.add(Path.of(app,".minecraft","resourcepacks"));
   Path mr=Path.of(app,"ModrinthApp","profiles");
   if(Files.isDirectory(mr))try(var ds=Files.list(mr)){ds.sorted().forEach(p->dirs.add(p.resolve("resourcepacks")));}
  }
  Set<String> seen=new HashSet<>();
  for(Path dir:dirs)if(Files.isDirectory(dir))try(var files=Files.list(dir)){
   for(Path p:files.sorted().toList()){
    if(p.getFileName().toString().equals(NAME)||Files.isSymbolicLink(p))continue;
    if(!p.toString().toLowerCase(Locale.ROOT).endsWith(".zip")&&!Files.isDirectory(p.resolve("assets")))continue;
    try{
     if(!seen.add(p.getFileName()+":"+Files.size(p))&&!Files.isDirectory(p))continue;
     Source s=new Source(p);if(s.has[2]||s.all.keySet().stream().anyMatch(k->Catalog.words.containsKey(Variants.root(k))))sources.add(s);
     for(int i=0;i<3;i++)if(s.has[i]){
      var l=choices.get(i);l.add(s);
      if(p.getFileName().toString().equals(pref.getProperty("slot"+i)))pick[i]=l.size()-1;
     }
    }catch(Exception e){skipped++;}
   }
  }
 }
 Source get(int i){return choices.get(i).get(pick[i]);}
 void cycle(int i,int delta){pick[i]=Math.floorMod(pick[i]+delta,choices.get(i).size());}
 static BufferedImage decode(byte[] b)throws IOException{
  try(var stream=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(b))){
   var reader=ImageIO.getImageReadersByFormatName("png").next();
   try{reader.setInput(stream);if((long)reader.getWidth(0)*reader.getHeight(0)>16777216)throw new IOException("Image too large");return reader.read(0);}
   finally{reader.dispose();}
  }
 }
 BufferedImage preview(int mat,int type,boolean custom)throws IOException{
  String k=key(mat,type);
  if(custom&&saved.contains(ITEM+k)&&!off.contains(ITEM+k))return decode(Files.readAllBytes(path(ITEM+k)));
  if(custom&&Files.isRegularFile(config.resolve(k)))return decode(Files.readAllBytes(config.resolve(k)));
  var src=get(type==0?0:1);
  if(src==null||!src.names.containsKey(ITEM+k))return null;
  return decode(src.read(ITEM+k));
 }
 static final String[] SKY={"assets/weaponmixer/textures/day.png","assets/weaponmixer/textures/night.png"};
 void build()throws IOException{
  if(Files.isSymbolicLink(out)||Files.exists(out)&&!Files.isRegularFile(out.resolve(".weaponmixer")))throw new IOException("Generated folder name in use");
  var data=new TreeMap<String,byte[]>();
  Path fav=config.resolve("favorites.txt");if(Files.isRegularFile(fav))stars.addAll(Files.readAllLines(fav));
  Properties pref=new Properties();
  for(int i=0;i<3;i++){
   Source s=get(i);if(s==null)continue;
   pref.setProperty("slot"+i,s.path.getFileName().toString());
   for(String n:s.names.keySet()){
    if(i==2?n.startsWith(ENV):n.startsWith(ITEM)&&n.contains(i==0?"_sword":"_spear")){
     String dest=n.startsWith(ENV+"sun.")?n.replace(ENV+"sun.",ENV+"celestial/sun."):n;
     if(data.values().stream().mapToLong(a->a.length).sum()>96L*1024*1024)throw new IOException("Pack mix too large");
     data.putIfAbsent(dest,s.read(n));
    }
   }
   if(i==2)SkyExport.export(s,data);
  }
  labels.forEach((k,v)->pref.setProperty("source."+k,v.toString()));
  pref.setProperty("art",""+art);
  if(art)for(int i=0;i<7;i++)for(int j=0;j<3;j++){
   String k=key(i,j);
   if(Files.isRegularFile(config.resolve(k))){
    data.put(ITEM+k,Files.readAllBytes(config.resolve(k)));data.remove(ITEM+k+".mcmeta");
   }
  }
  for(String k:off)pref.setProperty("off."+k,"true");
  if(art)for(String k:saved)if(!off.contains(k)){
   data.put(k,Files.readAllBytes(path(k)));Faces.build(this,k,data);
   Path meta=path(k+".mcmeta");
   if(Files.isRegularFile(meta))data.put(k+".mcmeta",Files.readAllBytes(meta));else data.remove(k+".mcmeta");
  }
  Flames.complete(data);
  ByteArrayOutputStream buf=new ByteArrayOutputStream();pref.store(buf,"Weapon Mixer");
  data.put("selection.properties",buf.toByteArray());
  data.put("pack.mcmeta","{\"pack\":{\"min_format\":[75,0],\"max_format\":[75,0],\"description\":\"Helium Texture’s | Custom textures and sky\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
  Path stage=Files.createTempDirectory(config,"build-");
  try{
   for(var e:data.entrySet()){
    Path f=stage.resolve(e.getKey());Files.createDirectories(f.getParent());Files.write(f,e.getValue());
   }
   Files.write(stage.resolve(".weaponmixer"),data.keySet());
   if(Files.exists(out)){
    Path old=stage.resolveSibling("previous-"+UUID.randomUUID());
    Files.move(out,old);
    try{Files.move(stage,out);}catch(IOException e){Files.move(old,out);throw e;}
    try{
     for(String n:Files.readAllLines(old.resolve(".weaponmixer"))){
      if(n.matches("[a-z0-9._/-]+")&&!n.contains("..")&&old.resolve(n).toRealPath().startsWith(old.toRealPath()))Files.deleteIfExists(old.resolve(n));
     }
     Files.deleteIfExists(old.resolve(".weaponmixer"));
     try(var paths=Files.walk(old)){for(Path d:paths.sorted(Comparator.reverseOrder()).toList())if(Files.isDirectory(d,LinkOption.NOFOLLOW_LINKS))Files.deleteIfExists(d);}
    }catch(IOException ignored){}
   }else Files.move(stage,out);
  }finally{if(Files.exists(stage))try(var paths=Files.walk(stage)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
