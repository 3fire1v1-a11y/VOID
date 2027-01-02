package mix;

import java.nio.file.*;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import javax.swing.*;

// Standalone Java 21 entry point. Fabric only loads the mod through its normal metadata.
public final class HelioInstaller {
 private static String version(Path file)throws Exception{
  try(var jar=new JarFile(file.toFile())){
   var meta=jar.getJarEntry("fabric.mod.json");
   if(meta==null||jar.getEntry("mix/Menu.class")==null)return null;
   try(var in=jar.getInputStream(meta)){
    String text=new String(in.readNBytes(65536),java.nio.charset.StandardCharsets.UTF_8);
    if(!text.matches("(?s).*\"id\"\\s*:\\s*\"weaponmixer\".*"))return null;
    var m=Pattern.compile("\"version\"\\s*:\\s*\"([0-9.]+)\"").matcher(text);
    if(!m.find())throw new java.io.IOException("Unknown Helium version");
    return m.group(1);
   }
  }
 }
 static Path existing(Path folder)throws Exception{
  Path old=null;
  try(var files=Files.newDirectoryStream(folder,p->p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))){
   for(Path p:files)if(version(p)!=null){
    if(old!=null||Files.isSymbolicLink(p))throw new java.io.IOException("Move duplicate or linked Helium copies out of mods first.");
    old=p;
   }
  }
  return old;
 }
 static void install(Path src,Path dest,String oldHash)throws Exception{
  String hash=InstallUpdate.hash(src);
  Path staged=Files.createTempFile(dest.getParent(),".helio-",".pending");
  try{
   Files.copy(src,staged,StandardCopyOption.REPLACE_EXISTING);
   if(!hash.equals(InstallUpdate.hash(staged)))throw new java.io.IOException("Copy verification failed");
   if(oldHash==null)Files.move(staged,dest);
   else InstallUpdate.install(dest,staged,oldHash,hash);
  }finally{Files.deleteIfExists(staged);}
 }
 public static void main(String[] args){
  try{
   Path src=Path.of(HelioInstaller.class.getProtectionDomain().getCodeSource().getLocation().toURI());
   String version=version(src);
   if(version==null)throw new java.io.IOException("Invalid Helium JAR");
   var chooser=new JFileChooser(System.getenv("APPDATA"));
   chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
   chooser.setDialogTitle("Helio — select your Fabric 1.21.11 mods folder");
   if(chooser.showOpenDialog(null)!=JFileChooser.APPROVE_OPTION)return;
   Path folder=chooser.getSelectedFile().toPath();
   if(!folder.getFileName().toString().equalsIgnoreCase("mods")&&!folder.getParent().getFileName().toString().equalsIgnoreCase("mods"))
    throw new java.io.IOException("Choose the mods directory for this profile.");
   Path old=existing(folder);
   if(old!=null&&InstallUpdate.hash(old).equals(InstallUpdate.hash(src))){
    JOptionPane.showMessageDialog(null,"Helium is already installed here.");return;
   }
   Path dest=old!=null?old:folder.resolve("Helium-Textures-"+version+"-fabric-1.21.11.jar");
   String oldHash=old==null?null:InstallUpdate.hash(old);
   String message="Close Minecraft first.\nInstall Helium Textures "+version+" for Fabric 1.21.11?\n"+dest;
   if(old!=null)message+="\nReplace version "+version(old)+" and keep a .previous backup.";
   if(JOptionPane.showConfirmDialog(null,message,"Helio",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
   install(src,dest,oldHash);
   JOptionPane.showMessageDialog(null,"Installed. Start Minecraft with Fabric 1.21.11.");
  }catch(Exception e){JOptionPane.showMessageDialog(null,e.getMessage(),"Helio installation failed",JOptionPane.ERROR_MESSAGE);}
 }
}
