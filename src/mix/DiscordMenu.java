package mix;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.imageio.ImageIO;

// Desktop Discord IPC. This client never needs a bot token.
final class DiscordMenu {
 record Profile(String name,BufferedImage image){}
 volatile Profile profile;
 volatile String status="Connecting…";
 private volatile boolean stopped;
 private volatile RandomAccessFile pipe;
 private final boolean presence,identity;
 private final String app;

 DiscordMenu(String id,boolean presence,boolean identity){
  this.app=id;this.presence=presence;this.identity=identity;
  if(!id.matches("[0-9]{17,20}"))status="Paste the public application ID to connect.";
  else if(File.separatorChar!='\\')status="Discord integration requires Windows.";
  else Thread.ofPlatform().daemon().name("Helium Discord").start(this::run);
 }
 void stop(){
  stopped=true;profile=null;
  Thread.ofPlatform().daemon().start(()->{
   var p=pipe;
   if(p!=null)try{p.close();}catch(IOException ignored){}
  });
 }
 private RandomAccessFile connect() throws IOException{
  for(int n=0;n<10&&!stopped;n++){
   try{return new RandomAccessFile("\\\\.\\pipe\\discord-ipc-"+n,"rw");}
   catch(IOException unavailable){}
  }
  throw new IOException();
 }
 static void send(DataOutput out,int op,String body)throws IOException{
  byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
  var buffer=new ByteArrayOutputStream();
  var data=new DataOutputStream(buffer);
  data.writeInt(Integer.reverseBytes(op));data.writeInt(Integer.reverseBytes(bytes.length));
  data.write(bytes);out.write(buffer.toByteArray());
 }
 static JsonObject activity(){
  JsonObject packet=new JsonObject(),args=new JsonObject(),act=new JsonObject();
  act.addProperty("details","Browsing Helium Textures");
  act.addProperty("state","Texture packs and skies");
  args.addProperty("pid",ProcessHandle.current().pid());args.add("activity",act);
  packet.addProperty("cmd","SET_ACTIVITY");packet.add("args",args);
  packet.addProperty("nonce",UUID.randomUUID().toString());return packet;
 }
 private void run(){
  while(!stopped){
   try(var p=connect()){
    pipe=p;if(stopped)return;
    send(p,0,"{\"v\":1,\"client_id\":\""+app+"\"}");
    while(!stopped){
     int op=Integer.reverseBytes(p.readInt()),len=Integer.reverseBytes(p.readInt());
     if(op==2||len<0||len>1048576)throw new IOException();
     byte[] bytes=new byte[len];p.readFully(bytes);
     String data=new String(bytes,StandardCharsets.UTF_8);
     if(op==3){send(p,4,data);continue;}
     if(op!=1)continue;
     var frame=JsonParser.parseString(data).getAsJsonObject();
     String event=field(frame,"evt");
     if(event.equals("ERROR")){status="Discord rejected the request. Check the ID.";return;}
     if(event.equals("READY")){
      if(identity)load(frame.getAsJsonObject("data").getAsJsonObject("user"));
      if(presence)send(p,1,activity().toString());
      status=presence?"Setting presence…":"Discord connected";
     }else if("SET_ACTIVITY".equals(field(frame,"cmd")))status="Rich Presence connected";
    }
   }catch(Exception e){
    status="Discord unavailable. Retrying…";profile=null;
    try{if(!stopped)Thread.sleep(15000);}catch(InterruptedException end){return;}
   }finally{pipe=null;}
  }
 }
 static String field(JsonObject o,String key){
  return o.has(key)&&o.get(key).isJsonPrimitive()?o.get(key).getAsString():"";
 }
 static String name(JsonObject u){
  String display=field(u,"global_name");
  return display.isBlank()?field(u,"username"):display;
 }
 private void load(JsonObject user){
  if(user==null||name(user).isBlank())return;
  Profile initial=new Profile(name(user),null);profile=initial;
  String id=field(user,"id"),hash=field(user,"avatar");
  if(!id.matches("[0-9]{17,20}"))return;
  Thread.ofPlatform().daemon().start(()->{
   try{
    String path;
    if(hash.matches("(a_)?[a-f0-9]{32}"))path="/avatars/"+id+"/"+hash;
    else{
     String d=field(user,"discriminator");
     long index=d.matches("[0-9]{4}")?Integer.parseInt(d)%5:(Long.parseUnsignedLong(id)>>>22)%6;
     path="/embed/avatars/"+index;
    }
    var con=(javax.net.ssl.HttpsURLConnection)URI.create("https://cdn.discordapp.com"+path+".png?size=128").toURL().openConnection();
    con.setInstanceFollowRedirects(false);con.setConnectTimeout(4000);con.setReadTimeout(5000);
    try(var in=con.getInputStream()){
     byte[] raw=in.readNBytes(524289);
     if(raw.length>524288)return;
     var image=ImageIO.read(new ByteArrayInputStream(raw));
     if(!stopped&&profile==initial&&image!=null)profile=new Profile(initial.name(),image);
    }finally{con.disconnect();}
   }catch(Exception ignored){}
  });
 }
}
