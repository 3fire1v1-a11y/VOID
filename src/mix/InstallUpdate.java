package mix;

import java.io.IOException;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import static java.nio.file.StandardCopyOption.*;

// Runs from the installed version's class bytes. No downloaded code runs during installation.
public final class InstallUpdate {
 static String hash(Path file) throws Exception {
  MessageDigest sha=MessageDigest.getInstance("SHA-256");
  try(var stream=Files.newInputStream(file)){
   byte[] buf=new byte[65536];
   for(int n;(n=stream.read(buf))!=-1;)sha.update(buf,0,n);
  }
  return HexFormat.of().formatHex(sha.digest());
 }
 static void install(Path jar,Path staged,String installed,String expected) throws Exception {
  if(!jar.getFileName().toString().endsWith(".jar")||!Files.isRegularFile(jar,LinkOption.NOFOLLOW_LINKS)
     ||!Files.isRegularFile(staged,LinkOption.NOFOLLOW_LINKS)||!hash(jar).equals(installed)||!hash(staged).equals(expected))
   throw new IOException("VOID update cancelled. Files changed.");
  Path backup=jar.resolveSibling(jar.getFileName()+".previous");
  Path temp=Files.createTempFile(jar.getParent(),".void-backup-",".tmp");
  try{
   Files.copy(jar,temp,REPLACE_EXISTING);
   if(!hash(temp).equals(installed))throw new IOException("Backup verification failed");
   Files.move(temp,backup,ATOMIC_MOVE,REPLACE_EXISTING);
   Files.move(staged,jar,ATOMIC_MOVE,REPLACE_EXISTING);
  }finally{Files.deleteIfExists(temp);}
 }
 public static void main(String[] args) throws Exception {
  Path root=Path.of(InstallUpdate.class.getProtectionDomain().getCodeSource().getLocation().toURI());
  if(root.getFileName().toString().startsWith("void-install-")&&Files.isDirectory(root)){
   root.toFile().deleteOnExit();root.resolve("mix").toFile().deleteOnExit();
   root.resolve("mix/InstallUpdate.class").toFile().deleteOnExit();
  }
  var parent=ProcessHandle.of(Long.parseLong(args[0]));
  if(parent.isPresent())parent.get().onExit().get(90,TimeUnit.SECONDS);
  Path jar=Path.of(args[1]),staged=Path.of(args[2]);
  for(int tries=0;;tries++){
   try{install(jar,staged,args[3],args[4]);return;}
   catch(AccessDeniedException locked){if(tries>=40)throw locked;Thread.sleep(250);}
  }
 }
}
