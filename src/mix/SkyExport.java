package mix;
import java.io.*;
import java.util.*;

final class SkyExport {
 static boolean halfK;
 static byte[] size(byte[] original)throws IOException{
  if(!halfK)return original;
  java.awt.image.BufferedImage image;
  try(var stream=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(original))){
   var reader=javax.imageio.ImageIO.getImageReadersByFormatName("png").next();
   try{
    reader.setInput(stream);int width=reader.getWidth(0),height=reader.getHeight(0);
    if((long)width*2!=(long)height*3||width==1536)return original;
    if(width>24576)throw new IOException("Sky exceeds 8192 pixels per face");
    var opts=reader.getDefaultReadParam();
    int step=Math.max(1,width/3072);
    while(width%(3*step)!=0)step--;
    if(width/step>6144)throw new IOException("Unsupported sky dimensions");
    opts.setSourceSubsampling(step,step,0,0);
    image=reader.read(0,opts);
   }finally{reader.dispose();}
  }
  int w=image.getWidth(),h=image.getHeight();
  var out=new java.awt.image.BufferedImage(1536,1024,2);
  var g=out.createGraphics();
  g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  for(int i=0;i<6;i++){
   int x=i%3,y=i/3;
   g.drawImage(image,512*x,512*y,512*(x+1),512*(y+1),x*w/3,y*h/2,(x+1)*w/3,(y+1)*h/2,null);
  }
  g.dispose();var bytes=new ByteArrayOutputStream();
  javax.imageio.ImageIO.write(out,"png",bytes);return bytes.toByteArray();
 }
 static boolean installed(){return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("skyboxify");}
 static void export(Library.Source src,Map<String,byte[]> data)throws IOException{
  String path="assets/minecraft/optifine/sky/world0/";
  int layer=0;
  if(installed()){
   for(var e:src.skyFiles.entrySet())if(e.getKey().endsWith(".properties")){
    Properties prop=new Properties();
    prop.load(new ByteArrayInputStream(src.rawBytes(e.getValue(),131072,false)));
    String k=e.getKey(),ref=prop.getProperty("source",k.substring(k.lastIndexOf('/')+1).replace(".properties",".png")).strip().toLowerCase(Locale.ROOT);
    String png=ref.contains(":")?"assets/"+ref.replace(':','/'):ref.startsWith("~/")?"assets/minecraft/optifine/"+ref.substring(2):ref.startsWith("/")?"assets/minecraft/"+ref.substring(1):k.substring(0,k.lastIndexOf('/')+1)+ref.replaceFirst("^[.]/","");
    String raw=src.skyFiles.get(png);if(raw==null)continue;
    int n=++layer;
    String dest="void"+n+".png";
    data.put(path+dest,size(src.rawBytes(raw,33554432,false)));
    prop.setProperty("source","./"+dest);
    var buf=new ByteArrayOutputStream();prop.store(buf,"VOID");data.put(path+"sky"+n+".properties",buf.toByteArray());
   }
   if(layer==0)for(int j=0;j<2;j++)if(src.sky[j]!=null){
    int n=++layer;String dest="void"+n+".png";
    data.put(path+dest,size(src.read(src.sky[j])));
    boolean both=src.sky[0]!=null&&src.sky[1]!=null;
    String times=!both?"startFadeIn=00:00\nendFadeIn=00:01\nstartFadeOut=23:58\nendFadeOut=23:59":j==0?"startFadeIn=05:00\nendFadeIn=06:00\nstartFadeOut=18:00\nendFadeOut=19:00":"startFadeIn=17:59\nendFadeIn=18:59\nstartFadeOut=05:01\nendFadeOut=06:01";
    data.put(path+"sky"+n+".properties",("source=./"+dest+"\nblend=replace\nrotate=false\n"+times+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }
  }
  if(layer==0)for(int j=0;j<2;j++)if(src.sky[j]!=null)data.put(Library.SKY[j],size(src.read(src.sky[j])));
 }
}
