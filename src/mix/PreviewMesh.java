package mix;

import java.awt.image.*;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.BlockItem;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;

// Capture the GUI model once per card. The same plank sprite can describe many different items.
final class PreviewMesh {
 private static final class Capture extends ItemRenderState {
  final List<Layer> layers=new ArrayList<>();
  final class Layer extends LayerRenderState {
   int[] colors=new int[0];
   @Override public int[] initTints(int count){return colors=super.initTints(count);}
  }
  @Override public LayerRenderState newLayer(){
   Layer layer=new Layer();layers.add(layer);return layer;
  }
 }
 private record Point(double x,double y,double z,double u,double v){}
 private record Face(Point a,Point b,Point d,String key,int tint,boolean shade){}
 private final List<Face> faces=new ArrayList<>();
 private double cx,cy,cz,scale;
 static boolean layered(String id){
  return id.endsWith("potion")||id.equals("tipped_arrow")||id.startsWith("leather_")||id.equals("firework_star")||id.equals("filled_map");
 }
 static PreviewMesh capture(ItemStack stack){
  var result=new PreviewMesh();
  if(stack==null)return result;
  try{
   var state=new Capture();
   var client=MinecraftClient.getInstance();
   String itemId=net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
   if(result.entity(itemId)){result.center();return result;}
   if(stack.getItem() instanceof BlockItem item){
    var block=item.getBlock();
    String name=net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
    if(name.endsWith("_bed")||name.endsWith("chest")||name.equals("bell")){
     String texture=Creative.textures.get(name).stream().filter(k->k.contains("/entity/")).findFirst().orElseThrow();
     if(name.endsWith("_bed")){
      result.part(EntityModelLayers.BED_HEAD,texture,true,0);
      result.part(EntityModelLayers.BED_FOOT,texture,true,1);
     }else if(name.equals("bell")){
      result.part(EntityModelLayers.BELL,texture,false,0);
      result.block(block.getDefaultState(),0);
     }else result.part(EntityModelLayers.CHEST,texture,false,0);
    }else if(block instanceof DoorBlock||block instanceof LanternBlock||block instanceof CampfireBlock||
      block instanceof CandleBlock||block instanceof FlowerPotBlock||block instanceof BrewingStandBlock||
      block instanceof PointedDripstoneBlock||name.endsWith("_chain")||name.equals("bamboo")||
      name.equals("leaf_litter")||name.equals("wildflowers")||name.equals("pink_petals")||
      block instanceof PlantBlock||block instanceof AbstractPlantBlock||block instanceof AbstractRailBlock||block instanceof TorchBlock||block instanceof VineBlock){
     var base=block.getDefaultState();
     result.block(base,0);
     var half=net.minecraft.state.property.Properties.DOUBLE_BLOCK_HALF;
     if(base.contains(half))result.block(base.with(half,net.minecraft.block.enums.DoubleBlockHalf.UPPER),1);
    }
    if(!result.faces.isEmpty()){result.center();return result;}
   }
   client.getItemModelManager().clearAndUpdate(state,stack,ItemDisplayContext.GUI,client.world,client.player,0);
   for(var layer:state.layers)for(var q:layer.getQuads()){
    if(result.faces.size()>=512)return new PreviewMesh();
    var id=q.sprite().getContents().getId();
    if(!id.getNamespace().equals("minecraft")||!(id.getPath().startsWith("block/")||layered(itemId)&&id.getPath().startsWith("item/")))return new PreviewMesh();
    int index=q.tintIndex();
    int color=index>=0&&index<layer.colors.length?layer.colors[index]:-1;
    result.faces.add(new Face(point(q,0),point(q,1),point(q,3),Catalog.ROOT+id.getPath()+".png",color,q.shade()));
   }
   if(result.faces.isEmpty()){
    String id=net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
    if(id.equals("conduit")||id.endsWith("shulker_box"))result.special(id);
   }
   if(!result.faces.isEmpty())result.center();
  }catch(RuntimeException unsupported){return new PreviewMesh();}
  return result;
 }
 private boolean entity(String id){
  EntityModelLayer layer=switch(id){
   case "shield" -> EntityModelLayers.SHIELD;
   case "trident" -> EntityModelLayers.TRIDENT;
   case "decorated_pot" -> EntityModelLayers.DECORATED_POT_SIDES;
   case "player_head" -> EntityModelLayers.PLAYER_HEAD;
   case "dragon_head" -> EntityModelLayers.DRAGON_SKULL;
   case "creeper_head" -> EntityModelLayers.CREEPER_HEAD;
   case "piglin_head" -> EntityModelLayers.PIGLIN_HEAD;
   case "skeleton_skull" -> EntityModelLayers.SKELETON_SKULL;
   case "wither_skeleton_skull" -> EntityModelLayers.WITHER_SKELETON_SKULL;
   case "zombie_head" -> EntityModelLayers.ZOMBIE_HEAD;
   default -> id.endsWith("_banner")?EntityModelLayers.STANDING_BANNER_FLAG:
     id.endsWith("copper_golem_statue")?EntityModelLayers.COPPER_GOLEM:null;
  };
  if(layer==null)return false;
  String key=Creative.textures.get(id).stream().filter(k->k.contains("/entity/")).findFirst().orElseThrow();
  if(id.endsWith("_banner")){
   part(EntityModelLayers.STANDING_BANNER,key,false,0);
   String name=id.substring(0,id.length()-7);
   for(var color:net.minecraft.util.DyeColor.values())if(color.asString().equals(name))dye=color.getEntityColor();
  }
  if(id.equals("decorated_pot"))part(EntityModelLayers.DECORATED_POT_BASE,key.replace("_side.png","_base.png"),false,0);
  part(layer,key,false,0);
  return !faces.isEmpty();
 }
 private int dye=-1;
 // These inventory items are drawn by special renderers, with an unfolded entity texture.
 private void part(EntityModelLayer layer,String texture,boolean bed,int offset){
  var model=MinecraftClient.getInstance().getLoadedEntityModels().getModelPart(layer);
  var matrices=new MatrixStack();
  if(downward(layer)){
   matrices.scale(1,-1,-1);
  }
  model.forEachCuboid(matrices,(entry,path,index,box)->{
   for(var quad:box.sides){
    Point[] points=new Point[4];
    for(int i=0;i<4;i++){
     var v=quad.vertices()[i];
     var p=entry.getPositionMatrix().transformPosition(new org.joml.Vector3f(v.worldX(),v.worldY(),v.worldZ()));
     points[i]=new Point(p.x,bed?-p.z:p.y,bed?p.y+offset:p.z,v.u(),v.v());
    }
    faces.add(new Face(points[0],points[1],points[3],texture,dye,true));
   }
  });
 }
 private static boolean downward(EntityModelLayer layer){
  return layer==EntityModelLayers.COPPER_GOLEM||layer==EntityModelLayers.PLAYER_HEAD||
   layer==EntityModelLayers.DRAGON_SKULL||layer==EntityModelLayers.CREEPER_HEAD||
   layer==EntityModelLayers.PIGLIN_HEAD||layer==EntityModelLayers.SKELETON_SKULL||
   layer==EntityModelLayers.WITHER_SKELETON_SKULL||layer==EntityModelLayers.ZOMBIE_HEAD||
   layer==EntityModelLayers.STANDING_BANNER||layer==EntityModelLayers.STANDING_BANNER_FLAG||
   layer==EntityModelLayers.SHIELD||layer==EntityModelLayers.TRIDENT;
 }
 private void block(BlockState state,int dy){
  var client=MinecraftClient.getInstance();
  var parts=client.getBlockRenderManager().getModel(state).getParts(net.minecraft.util.math.random.Random.create(42L));
  for(var part:parts){
   var quads=new ArrayList<>(part.getQuads(null));
   for(var d:net.minecraft.util.math.Direction.values())quads.addAll(part.getQuads(d));
   for(var q:quads){
    if(faces.size()>=512)throw new IllegalArgumentException("Oversized model");
    var id=q.sprite().getContents().getId();
    int tint=q.tintIndex()<0?-1:client.getBlockColors().getColor(state,null,null,q.tintIndex());
    faces.add(new Face(lift(q,0,dy),lift(q,1,dy),lift(q,3,dy),Catalog.ROOT+id.getPath()+".png",tint,q.shade()));
   }
  }
 }
 private static Point lift(BakedQuad q,int i,int dy){
  var p=point(q,i);return new Point(p.x,p.y+dy,p.z,p.u,p.v);
 }
 private void special(String id){
  boolean box=!id.equals("conduit");
  String texture=Creative.textures.get(id).stream().filter(k->k.contains("/entity/")).findFirst().orElseThrow();
  for(int side=0;side<4;side++){
   double a=side*Math.PI/2,x=Math.sin(a),z=Math.cos(a);
   double x0=(x-z)/2,z0=(z+x)/2,x1=(x+z)/2,z1=(z-x)/2;
   double u=(side+1)%4*.25;
   for(int layer=0;layer<(box?2:1);layer++){
    double high=layer==0?1:.5,low=layer==0&&box?.25:0;
    double v=box?(layer==0?.25:.6875):.5;
    faces.add(new Face(new Point(x0,high,z0,u,v),new Point(x0,low,z0,u,v+(high-low)*(box?.25:.5)),
                       new Point(x1,high,z1,u+.25,v),texture,-1,true));
   }
  }
  faces.add(new Face(new Point(-.5,1,-.5,.25,0),new Point(-.5,1,.5,.25,box?.25:.5),
                     new Point(.5,1,-.5,.5,0),texture,-1,true));
 }
 private static Point point(BakedQuad q,int i){
  var p=q.getPosition(i);var sprite=q.sprite();long uv=q.getTexcoords(i);
  double u=(Vector2f.getX(uv)-sprite.getMinU())/(sprite.getMaxU()-sprite.getMinU());
  double v=(Vector2f.getY(uv)-sprite.getMinV())/(sprite.getMaxV()-sprite.getMinV());
  return new Point(p.x(),p.y(),p.z(),u,v);
 }
 private void center(){
  double x0=100,y0=100,z0=100,x1=-100,y1=-100,z1=-100;
  for(var f:faces)for(var p:new Point[]{f.a,f.b,f.d}){
   x0=Math.min(x0,p.x);x1=Math.max(x1,p.x);
   y0=Math.min(y0,p.y);y1=Math.max(y1,p.y);
   z0=Math.min(z0,p.z);z1=Math.max(z1,p.z);
  }
  cx=(x0+x1)/2;cy=(y0+y1)/2;cz=(z0+z1)/2;
  scale=.58/Math.max(.5,Math.max(x1-x0,Math.max(y1-y0,z1-z0)));
 }
 record Bound(PreviewMesh model,BufferedImage[] images){}
 Bound bind(Function<String,BufferedImage> lookup){
  if(faces.isEmpty())return null;
  var images=new BufferedImage[faces.size()];
  var textures=new HashMap<String,BufferedImage>();
  for(int i=0;i<images.length;i++){
   images[i]=textures.computeIfAbsent(faces.get(i).key,lookup);
   if(images[i]==null)return null;
  }
  return new Bound(this,images);
 }

 // Orthographic rasterization with a local depth buffer for intersecting rails, posts and steps.
 void draw(BufferedImage atlas,float[] depth,BufferedImage[] images,int left,int top,int w,int h,double angle){
  draw(atlas,depth,images,left,top,w,h,angle,.42,1);
 }
 void draw(BufferedImage atlas,float[] depth,BufferedImage[] images,int left,int top,int w,int h,double angle,double pitch,double zoom){
  int[] out=((DataBufferInt)atlas.getRaster().getDataBuffer()).getData();
  int stride=atlas.getWidth();
  double c=Math.cos(angle),s=Math.sin(angle),p=Math.cos(pitch),q=Math.sin(pitch),size=scale*zoom*Math.min(w,h);
  Arrays.fill(depth,0,w*h,Float.NEGATIVE_INFINITY);
  for(int i=0;i<faces.size();i++){
   Face f=faces.get(i);Point a=f.a,b=f.b,d=f.d;
   double x=a.x-cx,y=a.y-cy,z=a.z-cz;
   double bx=b.x-a.x,by=b.y-a.y,bz=b.z-a.z,dx=d.x-a.x,dy=d.y-a.y,dz=d.z-a.z;
   double ax=w*.5+size*(c*x-s*z),ay=h*.5+size*(q*(s*x+c*z)-p*y),az=p*(s*x+c*z)+q*y;
   double ux=size*(c*bx-s*bz),uy=size*(q*(s*bx+c*bz)-p*by),uz=p*(s*bx+c*bz)+q*by;
   double vx=size*(c*dx-s*dz),vy=size*(q*(s*dx+c*dz)-p*dy),vz=p*(s*dx+c*dz)+q*dy;
   double det=ux*vy-uy*vx;
   if(det>=-.00001)continue;
   int x0=Math.max(0,(int)Math.floor(ax+Math.min(ux,0)+Math.min(vx,0)));
   int x1=Math.min(w,(int)Math.ceil(ax+Math.max(ux,0)+Math.max(vx,0)));
   int y0=Math.max(0,(int)Math.floor(ay+Math.min(uy,0)+Math.min(vy,0)));
   int y1=Math.min(h,(int)Math.ceil(ay+Math.max(uy,0)+Math.max(vy,0)));
   double nx=by*dz-bz*dy,ny=bz*dx-bx*dz,nz=bx*dy-by*dx;
   double light=f.shade?.79+.21*(ny-.65*(nx*c-nz*s))/Math.sqrt(nx*nx+ny*ny+nz*nz):1;
   double red=light*(f.tint>>16&255)/255,green=light*(f.tint>>8&255)/255,blue=light*(f.tint&255)/255;
   var im=images[i];int iw=im.getWidth(),ih=im.getHeight();
   for(int row=y0;row<y1;row++)for(int col=x0;col<x1;col++){
    double u=((col+.5-ax)*vy-(row+.5-ay)*vx)/det,v=((row+.5-ay)*ux-(col+.5-ax)*uy)/det;
    if(u<0||v<0||u>1||v>1)continue;
    int pos=row*w+col;float distance=(float)(az+u*uz+v*vz);
    if(distance<depth[pos]-1e-6)continue;
    int tx=(int)(iw*(a.u+u*(b.u-a.u)+v*(d.u-a.u)));
    int ty=(int)(ih*(a.v+u*(b.v-a.v)+v*(d.v-a.v)));
    int pixel=im.getRGB(Math.clamp(tx,0,iw-1),Math.clamp(ty,0,ih-1));
    if((pixel>>>24)==0)continue;
    depth[pos]=distance;
    out[(top+row)*stride+left+col]=(pixel&0xff000000)|((int)((pixel>>16&255)*red)<<16)
     |((int)((pixel>>8&255)*green)<<8)|(int)((pixel&255)*blue);
   }
  }
 }
}
