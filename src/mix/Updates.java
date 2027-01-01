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
 static volatile String status="Check for updates";
 static volatile boolean enabled=true;
 private static boolean initialized,busy,ready;
 private static Path disabled;
 private static Thread installer;
 private static Path waiting;
 private static String VERSION;
 private static String installedVersion(){
  try{
   return FabricLoader.getInstance().getModContainer("weaponmixer").orElseThrow().getMetadata().getVersion().getFriendlyString();
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 static String version(){return VERSION;}
 static synchronized void open(){
  if(!initialized){
   VERSION=installedVersion();
   disabled=FabricLoader.getInstance().getConfigDir().resolve("weaponmixer/updates.off");
   enabled=!Files.exists(disabled);initialized=true;
  }
  if(enabled)check();else status="Updates off";
 }
 static synchronized void toggle(){
  try{
   if(enabled){
    Files.createDirectories(disabled.getParent());
    Files.writeString(disabled,"Automatic updates disabled");
    if(installer!=null)Runtime.getRuntime().removeShutdownHook(installer);
    installer=null;ready=false;enabled=false;status="Updates off";
    if(waiting!=null)Files.deleteIfExists(waiting);waiting=null;
   }else{
    Files.deleteIfExists(disabled);enabled=true;check();
   }
  }catch(Exception e){status="Setting unavailable";}
 }
 static synchronized void check(){if(enabled)startCheck(true);}
 static synchronized void manual(){startCheck(enabled);}
 private static void startCheck(boolean download){
  if(busy||ready)return;
  busy=true;status="Checking…";
  CompletableFuture.runAsync(()->{
   String result="Check failed · Retry";
   try{result=fetch(download);}
   catch(Exception e){System.err.println("[VOID] Update check failed: "+e.getClass().getSimpleName());}
   finally{synchronized(Updates.class){busy=false;if(enabled==download)status=result;else if(enabled)check();}}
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
   conn.setRequestProperty("User-Agent","VOID-Fabric/"+VERSION);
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
 private static String fetch(boolean download) throws Exception {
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
  String name="VOID-"+next+"-fabric-1.21.11.jar";
  for(var entry:release.getAsJsonArray("assets")){
   var asset=entry.getAsJsonObject();
   if(!name.equals(asset.get("name").getAsString()))continue;
   String digest=asset.get("digest").getAsString();
   if(!digest.matches("sha256:[a-f0-9]{64}"))throw new IOException();
   String url=asset.get("browser_download_url").getAsString();
   if(!url.startsWith("https://github.com/")||!url.endsWith("/releases/download/"+tag+"/"+name))throw new IOException();
   if(!download)return "Available v"+next;
   var origin=FabricLoader.getInstance().getModContainer("weaponmixer").orElseThrow().getOrigin().getPaths();
   Path mods=FabricLoader.getInstance().getGameDir().resolve("mods").toRealPath();
   if(origin.size()!=1||Files.isSymbolicLink(origin.getFirst()))return "Manual install";
   Path jar=origin.getFirst().toRealPath();
   if(!mods.equals(jar.getParent())||!jar.toString().endsWith(".jar"))return "Manual install";
   String oldHash=InstallUpdate.hash(jar);
   validate(jar,VERSION,oldHash);
   if(enabled)status="Downloading "+next;
   byte[] data=read(url,LIMIT);
   if(data.length!=asset.get("size").getAsLong())throw new IOException();
   Path staged=Files.createTempFile(mods,".void-",".pending");
   try{
    Files.write(staged,data);
    validate(staged,next,digest.substring(7));
    synchronized(Updates.class){
     if(!enabled)return "Updates off";
     installer=prepare(jar,staged,oldHash,digest.substring(7));
     Runtime.getRuntime().addShutdownHook(installer);
     waiting=staged;ready=true;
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
