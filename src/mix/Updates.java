package mix;

import com.google.gson.*;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.jar.JarFile;
import javax.net.ssl.HttpsURLConnection;
import net.fabricmc.loader.api.FabricLoader;

final class Updates {
 static final int LIMIT=16*1024*1024;
 static volatile String status="Manual updates";
 private static volatile Path downloadFolder;
 private static boolean busy,ready;
 private static String VERSION;
 private static String installedVersion(){
  try{
   return FabricLoader.getInstance().getModContainer("weaponmixer").orElseThrow().getMetadata().getVersion().getFriendlyString();
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 static String version(){return VERSION;}
 static synchronized void open(){
  if(VERSION==null)VERSION=installedVersion();
 }
 static String button(){return downloadFolder!=null?"Open folder":"Fetch update";}
 static synchronized void manual(){
  if(downloadFolder!=null){
   net.minecraft.util.Util.getOperatingSystem().open(downloadFolder);
   return;
  }
  if(busy||ready)return;
  busy=true;status="Checking…";
  CompletableFuture.runAsync(()->{
   String result="Check failed · Retry";
   try{result=fetch();}
   catch(Exception e){System.err.println("[VOID] Update check failed: "+e.getClass().getSimpleName());}
   finally{synchronized(Updates.class){busy=false;status=result;}}
  });
 }
 static boolean newer(String candidate,String current){
  if(!candidate.matches("[0-9]{1,6}([.][0-9]{1,6}){2}"))return false;
  String[] a=candidate.split("[.]"),b=current.split("[.]");
  for(int i=0;i<3;i++){
   int cmp=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));
   if(cmp!=0)return cmp>0;
  }
  return false;
 }
 static byte[] read(String url,int max) throws Exception {
  URI uri=URI.create(url);
  for(int n=0;n<5;n++){
   if(!"https".equals(uri.getScheme())||uri.getPort()!=-1||!Set.of("github.com","api.github.com",
      "release-assets.githubusercontent.com","objects.githubusercontent.com").contains(uri.getHost()))throw new IOException();
   var conn=(HttpsURLConnection)uri.toURL().openConnection();
   conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(6000);conn.setReadTimeout(12000);
   conn.setRequestProperty("User-Agent","Helium-Fabric/"+VERSION);
   try{
    int code=conn.getResponseCode();
    if(code>=301&&code<=308){uri=uri.resolve(conn.getHeaderField("Location"));continue;}
    if(code!=200||conn.getContentLengthLong()>max)throw new IOException();
    try(var in=conn.getInputStream()){
     byte[] data=in.readNBytes(max+1);
     if(data.length>max)throw new IOException();
     return data;
    }
   }finally{conn.disconnect();}
  }
  throw new IOException();
 }
 static JsonObject json(byte[] data){return JsonParser.parseString(new String(data,StandardCharsets.UTF_8)).getAsJsonObject();}
 static void validate(Path path,String version,String digest) throws Exception {
  if(!InstallUpdate.hash(path).equals(digest))throw new IOException("Checksum mismatch");
  try(var jar=new JarFile(path.toFile());var in=jar.getInputStream(jar.getJarEntry("fabric.mod.json"))){
   var info=json(in.readNBytes(65536));
   if(!info.get("id").getAsString().equals("weaponmixer")||!info.get("version").getAsString().equals(version)
      ||!info.getAsJsonObject("depends").get("minecraft").getAsString().equals("1.21.11")
      ||jar.getEntry("mix/Menu.class")==null)throw new IOException("Incompatible release");
  }
 }
 // Only replace the loaded file in mods or its matching OneClient profile.
 static Path installedJar(Path game,List<Path> origins) throws IOException {
  if(origins.size()!=1)return null;
  Path file=origins.getFirst();
  if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!file.toString().endsWith(".jar"))return null;
  Path jar=file.toRealPath(),parent=jar.getParent(),mods=game.resolve("mods");
  if(!Files.isWritable(parent))return null;
  if(Files.isDirectory(mods)&&Files.isSameFile(parent,mods))return jar;
  Path clusters=game.toRealPath().resolveSibling("clusters");
  if(!Files.isDirectory(clusters)||!Files.isDirectory(mods))return null;
  try(var entries=Files.newDirectoryStream(mods)){
   for(Path link:entries){
    Path profile=clusters.resolve(link.getFileName()).resolve("mods");
    if(Files.isDirectory(profile)&&Files.isDirectory(link)&&Files.isSameFile(parent,profile)
       &&Files.isSameFile(link,profile))return profile.resolve(jar.getFileName());
   }
  }
  return null;
 }
 private static String fetch() throws Exception {
  String repo;
  try(var stream=Updates.class.getResourceAsStream("/void-repository.txt")){
   if(stream==null)return "Local build";
   repo=new String(stream.readAllBytes(),StandardCharsets.UTF_8).trim();
  }
  if(!repo.matches("[1-9][0-9]{1,15}"))return "Local build";
  var release=json(read("https://api.github.com/repositories/"+repo+"/releases/latest",1024*1024));
  String tag=release.get("tag_name").getAsString();
  if(release.get("draft").getAsBoolean()||release.get("prerelease").getAsBoolean()||!tag.startsWith("v"))return "No stable release";
  String next=tag.substring(1);
  if(!newer(next,VERSION))return "Up to date";
  String name="Helium-Textures-"+next+"-fabric-1.21.11.jar";
  for(var entry:release.getAsJsonArray("assets")){
   var asset=entry.getAsJsonObject();
   if(!name.equals(asset.get("name").getAsString()))continue;
   String digest=asset.get("digest").getAsString();
   if(!digest.matches("sha256:[a-f0-9]{64}"))throw new IOException();
   String url=asset.get("browser_download_url").getAsString();
   if(!url.startsWith("https://github.com/")||!url.endsWith("/releases/download/"+tag+"/"+name))throw new IOException();

   var loader=FabricLoader.getInstance();
   Path game=loader.getGameDir(),jar=null;
   try{
    jar=installedJar(game,loader.getModContainer("weaponmixer").orElseThrow().getOrigin().getPaths());
   }catch(IOException|UnsupportedOperationException ignored){}
   String oldHash=null;
   if(jar!=null){
    oldHash=InstallUpdate.hash(jar);
    validate(jar,VERSION,oldHash);
   }
   Path mods=jar!=null?jar.getParent():Files.createDirectories(game.resolve("helium-updates"));
   status="Downloading "+next;
   byte[] data=read(url,LIMIT);
   if(data.length!=asset.get("size").getAsLong())throw new IOException();
   Path staged=Files.createTempFile(mods,".void-",".pending");
   try{
    Files.write(staged,data);
    validate(staged,next,digest.substring(7));
    if(jar==null){
     Path target=mods.resolve(name);
     if(!Files.exists(target,LinkOption.NOFOLLOW_LINKS))Files.move(staged,target);
     else if(!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)||!InstallUpdate.hash(target).equals(digest.substring(7)))
      throw new IOException("Download already exists");
     downloadFolder=mods;
     return "Saved "+next+" · Install manually";
    }
    synchronized(Updates.class){
     var installer=prepare(jar,staged,oldHash,digest.substring(7));
     Runtime.getRuntime().addShutdownHook(installer);
     ready=true;
    }
    return "Restart for "+next;
   }finally{if(!ready)Files.deleteIfExists(staged);}
  }
  return "No matching JAR";
 }
 static Thread prepare(Path jar,Path staged,String oldHash,String sha) throws Exception {
  Path dir=Files.createTempDirectory("void-install-");
  Path file=Files.createDirectories(dir.resolve("mix")).resolve("InstallUpdate.class");
  try(var in=InstallUpdate.class.getResourceAsStream("InstallUpdate.class")){Files.copy(in,file);}
  String exe=File.separatorChar=='\\'?"javaw.exe":"java";
  Path java=Path.of(System.getProperty("java.home"),"bin",exe);
  if(!Files.isRegularFile(java))throw new IOException();
  var process=new ProcessBuilder(java.toString(),"-cp",dir.toString(),"mix.InstallUpdate",
     Long.toString(ProcessHandle.current().pid()),jar.toString(),staged.toString(),oldHash,sha);
  process.redirectErrorStream(true).redirectOutput(jar.resolveSibling("void-update.log").toFile());
  return new Thread(()->{
   try{process.start();}catch(IOException e){System.err.println("[VOID] Unable to install update");}
  },"VOID update");
 }
}
