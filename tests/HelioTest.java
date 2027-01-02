package mix;
import java.io.*;
import java.nio.file.*;
import com.google.gson.JsonParser;

public final class HelioTest {
 public static void main(String[] args)throws Exception{
  var bytes=new ByteArrayOutputStream();
  DiscordMenu.send(new DataOutputStream(bytes),1,DiscordMenu.activity().toString());
  var header=java.nio.ByteBuffer.wrap(bytes.toByteArray()).order(java.nio.ByteOrder.LITTLE_ENDIAN);
  assert header.getInt()==1;
  assert header.getInt()==bytes.size()-8;
  assert DiscordMenu.name(JsonParser.parseString("{\"global_name\":\"Display\",\"username\":\"login\"}").getAsJsonObject()).equals("Display");
  var dir=Files.createTempDirectory("helio-test");
  var dest=dir.resolve("helio.jar");
  HelioInstaller.install(Path.of(args[0]),dest,null);
  assert dest.equals(HelioInstaller.existing(dir));
  var previous=InstallUpdate.hash(dest);
  HelioInstaller.install(Path.of(args[1]),dest,previous);
  assert InstallUpdate.hash(dest).equals(InstallUpdate.hash(Path.of(args[1])));
  assert InstallUpdate.hash(dir.resolve("helio.jar.previous")).equals(previous);
  System.out.println("RPC framing, name, install, upgrade, backup OK");
 }
}
