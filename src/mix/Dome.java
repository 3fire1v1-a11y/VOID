package mix;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import mix.hooks.Layers;

public final class Dome {
 // Each face starts in its top left corner, then moves down and right.
 private static final int[][] FACE={
 {-1,-1,-1, 0,0,2, 2,0,0}, {-1,1,1, 0,0,-2, 2,0,0},
 {1,1,1, 0,-2,0, -2,0,0}, {-1,1,1, 0,-2,0, 0,0,-2},
 {-1,1,-1, 0,-2,0, 2,0,0}, {1,1,-1, 0,-2,0, 0,0,2}};
 private static final Identifier DAY=Identifier.of("weaponmixer","textures/day.png"), NIGHT=Identifier.of("weaponmixer","textures/night.png");
 private static RenderLayer layer(Identifier id){
  return Layers.make("weaponmixer_"+id.getPath(),RenderSetup.builder(RenderPipelines.POSITION_TEX_COLOR_END_SKY).texture("Sampler0",id).expectedBufferSize(2048).build());
 }
 private static final RenderLayer D=layer(DAY),N=layer(NIGHT);
 public static void draw(){
  var c=MinecraftClient.getInstance();
  if(c.world==null)return;
  var rm=c.getResourceManager();
  boolean day=rm.getResource(DAY).isPresent(),night=rm.getResource(NIGHT).isPresent();
  if(!day&&!night)return;
  long t=Math.floorMod(c.world.getTimeOfDay(),24000L);
  float fade=Math.clamp((Math.abs(t-6000)-5400)/1600f,0f,1f);
  if(t<600)fade=(600-t)/1600f;
  if(t>18000)fade=Math.clamp((24600-t)/1600f,0f,1f);
  float clear=1-c.world.getRainGradient(1)*.8f;
  if(day&&(!night||fade<1))paint(c,D,clear);
  if(night)paint(c,N,clear*(day?fade:1));
 }
 private static void paint(MinecraftClient c,RenderLayer layer,float amount){
  if(amount<.004f)return;
  var buffers=c.getBufferBuilders().getEntityVertexConsumers();
  var v=buffers.getBuffer(layer);
  for(int i=0;i<6;i++){
   int[] f=FACE[i];
   for(int j=0;j<4;j++){
    int a=j>=2?1:0,b=j==1||j==2?1:0;
    v.vertex(64*(f[0]+b*f[3]+a*f[6]),64*(f[1]+b*f[4]+a*f[7]),64*(f[2]+b*f[5]+a*f[8]))
     .texture((i%3+.0005f+.999f*a)/3,(i/3+.0005f+.999f*b)/2).color(255,255,255,(int)(255*amount));
   }
  }
  buffers.draw(layer);
 }
}
