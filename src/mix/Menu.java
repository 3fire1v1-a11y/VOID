package mix;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import java.awt.*;
import java.util.List;
import java.io.*;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;

public final class Menu extends Screen {
 private final Screen parent;
 private Library lib;
 private CompletableFuture<Library> pending;
 private boolean edit,extra,dirty,painting;
 private int x,y,mx,my,mat,type,ink=0xff62efd0,prevX,prevY;
 private String status="Scanning resource packs...";
 private BufferedImage canvas, sword, spear;
 private final Deque<Step> undo=new ArrayDeque<>();
 private int CARD,TEXT,DIM,LINE,BG,BTN;
 private record Hit(int x,int y,int w,int h,Runnable fn){boolean inside(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}}
 private final List<Hit> hits=new ArrayList<>();
 public Menu(Screen back){super(Text.literal("Helium Textures"));parent=back;Updates.open();}
 protected void init(){
  
  double scale=Math.min(width/984.,height/674.);
  ww=(int)(960*scale);hh=(int)(600*scale);x=(width-ww)/2;
  y=(height-hh+hh/10)/2;refresh=true;
  settings();
  if(lib==null&&pending==null)scan();
 }
 private final Map<String,Integer> packCounts=new HashMap<>();
 private void scan(){
  packCounts.clear();
  var r=client.getResourcePackDir();Path cfg=client.runDirectory.toPath().resolve("config/weaponmixer");
  extra=Files.exists(cfg.resolve("profiles.enabled"));
  status="Scanning resource packs...";
  pending=CompletableFuture.supplyAsync(()->{try{return new Library(r,cfg,extra);}catch(Exception e){throw new CompletionException(e);}});
 }
 private String updateLabel="";
 public void tick(){
  if(!updateLabel.equals(Updates.status)){updateLabel=Updates.status;refresh=true;}
  if(pending!=null&&pending.isDone()){refresh=true;
   try{lib=pending.join();if(Flames.needsRepair(lib))apply();if(page==3)results(false);status=lib.skipped>0?lib.skipped+" unreadable packs skipped":"";preview();}
   catch(Exception e){status="Could not read resource packs.";e.printStackTrace();}
   pending=null;
  }
 }
 public boolean shouldPause(){return false;}
 private void error(Exception e){status="Error: "+Objects.toString(e.getMessage(),"Check log");e.printStackTrace();}
 private void preview(){
  try{sampleSky();if(columns)return;sword=lib.preview(mat,0,lib.art);spear=lib.preview(mat,2,lib.art);if(spear==null)spear=lib.preview(mat,1,lib.art);if(sword==null)sword=activeTexture(0);if(spear==null)spear=activeTexture(2);}
  catch(Exception e){error(e);}
 }
 private void apply(){apply(false);}
 private void saveMix(){apply(true);}
 private void apply(boolean includePicks){
  try{
   int count=includePicks?MixDraft.picks.size():0;
   studioOptions=null;shapes.clear();cache.clear();
   if(includePicks)MixDraft.commit(lib);else lib.build();
   var pm=client.getResourcePackManager();
   String id="file/"+Library.NAME;
   var ids=new ArrayList<>(pm.getEnabledIds());ids.remove(id);ids.add(id);
   pm.scanPacks();
   if(pm.getProfile(id)==null)throw new java.io.IOException("Pack not found");
   pm.setEnabledProfiles(ids);
   var before=List.copyOf(client.options.resourcePacks);
   client.options.refreshResourcePacks(pm);
   if(before.equals(client.options.resourcePacks))client.reloadResources();
   if(includePicks){
    if(!dirty)canvas=null;
    if(page==3)results(false);
    preview();
   }

   packChanged=false;status=count==0?"Mix applied.":"Applied "+count+(count==1?" texture.":" textures.");
  }catch(Exception e){error(e);}
  refresh=true;
 }
 private static int hot=297,accent=0xffededef;
 private static float speed=.22f;
 private static boolean chroma,ready;
 private static Path prefs(){return MinecraftClient.getInstance().runDirectory.toPath().resolve("config/weaponmixer/void.properties");}
 private static void settings(){
  if(ready)return;ready=true;
  if(!Files.isRegularFile(prefs()))return;
  try(var in=Files.newInputStream(prefs())){
   Properties p=new Properties();p.load(in);restoreOrder(p.getProperty("tabs",""));modeStars.addAll(Arrays.asList(p.getProperty("modes","").split(",")));modeStars.remove("");hot=Integer.parseInt(p.getProperty("key","297"));accent=Integer.parseInt(p.getProperty("accent",""+accent));
   autoHide=Boolean.parseBoolean(p.getProperty("hideTextureSidebar","false"));
   smooth=Boolean.parseBoolean(p.getProperty("smooth","true"));
   SkyExport.halfK=Boolean.parseBoolean(p.getProperty("sky512","false"));
   brush=Math.clamp(Integer.parseInt(p.getProperty("brush","1")),1,32);
   round=Boolean.parseBoolean(p.getProperty("round","false"));grid=Boolean.parseBoolean(p.getProperty("grid","true"));
   columns=Boolean.parseBoolean(p.getProperty("classic6","false"));
   controls=Integer.parseInt(p.getProperty("buttons",""+controls));
   surface=Integer.parseInt(p.getProperty("base",""+surface));
   letters=Integer.parseInt(p.getProperty("text",""+letters));
   if(surface==0xff0e0e15)surface=0xff0e0e10;
   if(controls==0xff22232e)controls=0xff1b1b20;
   if(accent==0xffa999ff)accent=0xffededef;
   resolution=Math.clamp(Integer.parseInt(p.getProperty("quality","0")),0,2);
   for(int i=0;i<3;i++){
    cx[i]=Math.clamp(Integer.parseInt(p.getProperty("x"+i,""+cx[i])),0,660);
    cy[i]=Math.clamp(Integer.parseInt(p.getProperty("row"+i,"172")),157,247);
    folded[i]=Boolean.parseBoolean(p.getProperty("fold"+i,"false"));
   }
   speed=Float.parseFloat(p.getProperty("speed","0.22"));chroma=Boolean.parseBoolean(p.getProperty("chroma"));
  }catch(Exception e){hot=297;}
 }
 private void saveSettings(){
  try{Files.createDirectories(prefs().getParent());try(var out=Files.newOutputStream(prefs())){
   Properties p=new Properties();p.setProperty("tabs",Arrays.toString(SECTIONS));p.setProperty("key",""+hot);p.setProperty("accent",""+accent);p.setProperty("speed",""+speed);p.setProperty("chroma",""+chroma);p.setProperty("classic6",""+columns);

   p.setProperty("base",""+surface);p.setProperty("buttons",""+controls);p.setProperty("text",""+letters);p.setProperty("quality",""+resolution);
   for(int i=0;i<3;i++){p.setProperty("x"+i,""+cx[i]);p.setProperty("row"+i,""+cy[i]);p.setProperty("fold"+i,""+folded[i]);}
   p.setProperty("hideTextureSidebar",""+autoHide);p.setProperty("smooth",""+smooth);p.setProperty("sky512",""+SkyExport.halfK);
   p.setProperty("brush",""+brush);p.setProperty("grid",""+grid);p.setProperty("round",""+round);p.setProperty("modes",String.join(",",modeStars));p.store(out,"Helium Textures");
  }}catch(Exception e){error(e);}
 }
 public static boolean handle(long window,int key){
  var c=MinecraftClient.getInstance();
  if(c.getWindow().getHandle()!=window||c.getOverlay()!=null)return false;
  settings();
  if(c.currentScreen instanceof Menu m){
   if(m.binding||m.focus!=0)return false;
   if(key==hot||key==297){m.close();return true;}return false;
  }
  if(key!=hot&&key!=297)return false;
  if(c.currentScreen instanceof TitleScreen || (c.currentScreen==null&&c.world!=null)){
   c.setScreen(new Menu(c.currentScreen));
   return true;
  }
  return false;
 }
 private int ww,hh,page=6,selected=-1,focus,taps,slider,ac;
 private boolean binding,refresh=true,discard;
 private String input="",query="";
 private long last,deadline;
 private BufferedImage screen;
 private Graphics2D g;
 public void close(){
  refresh=true;
  if(focus!=0||binding){focus=0;binding=false;return;}
  if(selected>=0){selected=-1;status="";if(fromWeapons){fromWeapons=false;browse();}return;}
  if(page!=0&&page!=6){nav(6);return;}
  if(page==0&&columns&&modeGrid){modeGrid=false;status="";return;}
  if(page==0){nav(6);return;}
  if(dirty)parkDrawing();
  client.setScreen(parent);
 }
 private void nav(int target){
  if(target!=page||target==0)clearFind();
  if(lib==null)return; if(page==target&&selected<0){if(target==0)preview();return;}
  fromWeapons=false;selected=-1;focus=0;binding=false;taps=0;discard=false;page=target;edit=target==1;
  if(edit&&editRequested&&details&&!matches.isEmpty()&&viewing!=null)editSelection();
  else if(edit&&canvas==null&&!drafts.isEmpty())resumeDrawing(drafts.lastEntry().getKey());
  else if(edit&&canvas==null)load();
  else if(target==0){preview();status="";}
  else if(target==2)status="Your preferences save automatically.";
 }
 private void box(int a,int b,int w,int h,int radius,int color){
  g.setColor(new Color(color,true));g.fillRoundRect(a,b,w,h,radius,radius);
 }
 private void text(String s,int a,int b,int size,int color,boolean bold,int limit){
  g.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));g.setColor(new Color(color,true));
  var fm=g.getFontMetrics();
  if(fm.stringWidth(s)>limit){while(s.length()>1&&fm.stringWidth(s+"…")>limit)s=s.substring(0,s.length()-1);s+="…";}
  g.drawString(s,a,b);
 }
 private void t(String s,int a,int b,int size,int color){text(s,a,b,size,color,false,940-a);}
 private boolean hit(int a,int b,int w,int h,Runnable fn){
  int top=Math.max(b,clipTop),bottom=Math.min(b+h,clipBottom);
  if(bottom<=top)return false;
  var h1=new Hit(a,top,w,bottom-top,fn);hits.add(h1);return h1.inside(mx,my);
 }
 private void stroke(float weight,int c){g.setColor(new Color(c,true));g.setStroke(new BasicStroke(weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));}
 private void rim(int x,int y,int w,int h,int r,int col){
  stroke(.9f,col);g.draw(new java.awt.geom.RoundRectangle2D.Double(x+.5,y+.5,w-1,h-1,r,r));
 }
 private void gradient(int x,int y,int w,int h,int r,int first,int second){
  g.setPaint(new GradientPaint(x,y,new Color(first,true),x,y+h,new Color(second,true)));
  g.fillRoundRect(x,y,w,h,r,r);
 }
 private void path(int... p){for(int i=2;i<p.length;i+=2)g.drawLine(p[i-2],p[i-1],p[i],p[i+1]);}
 private void symbol(int x,int y,int code,int col){
  var orig=g.getTransform();g.translate(x,y);stroke(1.7f,col);
  switch(code){
   case 0 -> {path(3,14,10,21);path(7,17,3,21);path(5,16,16,3,21,3,21,8,8,19);path(9,15,16,8);}
   case 1 -> {g.drawArc(5,7,14,14,0,180);path(2,15,22,15);path(5,19,19,19);path(12,2,12,4);path(3,6,5,8);path(19,8,21,6);}
   case 2 -> {for(int j=0;j<3;j++){int mid=j==1?15:8,b=5+7*j;path(3,b,mid-3,b);path(mid+3,b,21,b);g.drawOval(mid-2,b-2,4,4);}}
   case 3 -> {path(3,14,15,2,22,9,10,21,3,21,3,14);path(12,5,19,12);path(3,14,10,21);}
   case 4 -> {path(2,7,12,2,22,7,22,17,12,22,2,17,2,7,12,12,22,7);path(12,12,12,22);}
   case 5 -> {g.drawRoundRect(2,4,20,16,4,4);path(9,4,9,20);}
   case 6 -> {path(5,5,19,19);path(19,5,5,19);}
   case 7 -> {path(3,12,9,18,21,5);}
   case 8 -> {g.drawArc(4,4,16,16,-56,290);path(3,4,3,10,9,10);}
   case 9 -> {g.drawRoundRect(3,3,7,7,2,2);g.drawRoundRect(14,3,7,7,2,2);g.drawRoundRect(3,14,7,7,2,2);g.drawRoundRect(14,14,7,7,2,2);}
   case 10 -> {path(9,6,15,12,9,18);}
   case 11 -> {path(5,9,12,16,19,9);}
   case 12 -> {path(5,15,12,8,19,15);}
   case 13 -> {g.drawOval(3,3,13,13);path(15,15,21,21);}
   case 14 -> {path(2,8,12,3,22,8,12,13,2,8);path(2,13,12,18,22,13);path(2,18,12,23,22,18);}
   case 15 -> {g.drawOval(3,3,18,18);path(12,11,12,16);path(12,7,12,7);}
   case 17 -> {var h=new java.awt.geom.Path2D.Double();h.moveTo(12,21);h.curveTo(-9,6,6,-1,12,7);h.curveTo(18,-1,33,6,12,21);h.closePath();g.draw(h);}
   case 16 -> {path(3,12,21,12);path(14,5,21,12,14,19);}
  }
  g.setTransform(orig);
 }
 private void button(String s,int a,int b,int w,int h,boolean primary,Runnable fn){
  action(s,-1,a,b,w,h,primary,fn);
 }
 private void action(String s,int icon,int a,int b,int w,int h,boolean primary,Runnable fn){
  if(icon<0||selected<0&&(page==1&&canvas!=null||page==0||page>=3)){studioButton(s,a,b,w,h,primary,fn);return;}
  boolean hovered=hit(a,b,w,h,fn);
  int bg=primary?ac:BTN;
  if(hovered)bg=tint(bg,contrast(bg),primary?.07f:.10f);
  int fg=primary?contrast(bg):contrast(bg)==contrast(TEXT)?contrast(bg):TEXT;
  if(primary)box(a,b+3,w,h,16,(ac&0xffffff)|0x2d000000);
  gradient(a,b,w,h,15,tint(bg,0xffffffff,primary?.09f:.026f),bg);
  rim(a,b,w,h,15,hovered&&!primary?tint(bg,ac,.45f):tint(bg,0xffffffff,.09f));
  int size=h<39?15:16;
  g.setFont(new Font("Segoe UI",Font.BOLD,size));
  int tw=g.getFontMetrics().stringWidth(s);
  int start=a+Math.max(6,(w-tw-(icon<0?0:s.isEmpty()?24:32))/2);
  if(icon>=0){symbol(start,b+(h-24)/2,icon,fg);start+=32;}
  if(!s.isEmpty())text(s,start,b+h/2+6,size,fg,true,a+w-start-5);
 }
 private void quiet(String s,int icon,int a,int b,int w,boolean active,Runnable fn){
  boolean hov=hit(a,b,w,42,fn);
  if(hov||active){box(a,b,w,42,14,active?tint(BG,ac,.135f):CARD);rim(a,b,w,42,14,active?tint(BG,ac,.32f):LINE);}
  int col=active?ac:hov?TEXT:DIM;
  symbol(a+(s.isEmpty()?(w-24)/2:11),b+9,icon,col);
  if(!s.isEmpty())text(s,a+43,b+27,16,col,true,w-46);
 }
 private static int contrast(int c){return ((c>>16&255)*299+(c>>8&255)*587+(c&255)*114)>140000?0xff09090c:0xfff0efed;}
 private void toggleSwitch(int a,int b,boolean on,Runnable action){
  boolean hov=hit(a-5,b-7,62,42,action);
  int hue=on?ac:tint(BG,TEXT,hov?.32f:.18f);
  if(on)box(a+3,b+3,48,25,26,(ac&0xffffff)|0x27000000);
  box(a+4,b+2,46,24,24,hue);
  rim(a+4,b+2,46,24,24,hov?TEXT:tint(hue,TEXT,.09f));
  box(a+(on?29:7),b+6,18,18,18,0x35000000);
  box(a+(on?29:7),b+5,18,18,18,on?contrast(ac):TEXT);
 }
 private void miniSky(int x,int y,int w,int h){
  var old=g.getClip();
  g.clip(new java.awt.geom.RoundRectangle2D.Float(x,y,w,h,18,18));
  if(panorama!=null){
   g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
   int wide=Math.max(w,Math.round((float)panorama.getWidth()*h/panorama.getHeight()));
   g.drawImage(panorama,x-(wide-w)/2,y,wide,h,null);
  }else{
   var orig=g.getTransform();g.translate(x,y);g.scale(w/268.,h/144.);
   g.setPaint(new LinearGradientPaint(0,0,0,144,new float[]{0f,.46f,.74f,1},new Color[]{new Color(0x10132d),new Color(0x464581),new Color(0xca879e),new Color(0xfee8b7)}));g.fillRect(0,0,268,144);
   Random rand=new Random(402);
   for(int l=0;l<75;l++){int r=rand.nextInt(6)==0?2:1;box(rand.nextInt(268),rand.nextInt(78),r,r,2,0xb5ffffff);}
   g.setPaint(new RadialGradientPaint(190,44,55,new float[]{0f,.33f,1f},new Color[]{new Color(0xc8fff5dc,true),new Color(0x47fce4fa,true),new Color(0x00fff7ee,true)}));g.fillOval(135,-11,110,110);
   box(173,27,34,34,34,0xfffff3d9);
   for(int j=0;j<4;j++){
    var poly=new java.awt.Polygon();poly.addPoint(0,144);
    for(int q=0;q<=268;q+=2)poly.addPoint(q,(int)(85+14*j+13*Math.sin(.032*q+j*.82)+5*Math.cos(.091*q+j)+2*rand.nextGaussian()));
    poly.addPoint(268,144);g.setColor(new Color(new int[]{0x63517d,0x433962,0x252844,0x12162d}[j]));g.fillPolygon(poly);
   }
   g.setTransform(orig);
  }
  g.setClip(old);
 }
 private BufferedImage activeTexture(int t){
  var id=net.minecraft.util.Identifier.of("minecraft","textures/item/"+Library.key(mat,t));
  try(var stream=client.getResourceManager().open(id)){return Library.decode(stream.readNBytes(8388608));}catch(Exception ignored){return null;}
 }
 private void thumbnail(BufferedImage img,int left,int top,int size,int hue){
  {
   gradient(left,top,size,size,15,tint(BG,hue,.16f),tint(BG,hue,.035f));
   var before=g.getClip();g.clipRect(left+3,top+3,size-6,size-6);
   for(int v=7;v<size;v+=9)for(int u=7;u<size;u+=9)box(left+u,top+v,1,1,1,(hue&0xffffff)|0x55000000);
   g.setClip(before);
  }
  rim(left,top,size,size,15,tint(BG,hue,.26f));
  if(img==null){symbol(left+size/2-12,top+size/2-12,0,hue);return;}
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  g.drawImage(img,left+6,top+6,left+size-6,top+size-6,0,0,img.getWidth(),Math.min(img.getHeight(),img.getWidth()),null);
 }
 private void frame(int a,int b,int w,int h,int radius){
  for(int j=8;j>0;j--)box(a-j,b+4-j/2,w+j*2,h+j*2,radius+2*j,0x08000000);
  box(a,b,w,h,radius,BG);
  gradient(a,b,w,h,radius,tint(BG,ac,.038f),BG);
  rim(a,b,w,h,radius,LINE);
 }

 private void bars(int a,int b,int h){
  int w=Math.max(2,h/12);box(a,b,w,h,0,TEXT);box(a+w*3,b,w,h,0,TEXT);
 }
 private void drawUi(){
  spin.clear();
  hits.clear();
  int h=HEIGHT[resolution],w=h*16/9;
  if(screen==null||screen.getHeight()!=h)screen=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
  g=screen.createGraphics();g.scale(w/960.,h/660.);
  g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
  g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
  BG=surface;BTN=controls;
  TEXT=contrast(BG)==contrast(letters)?contrast(BG):letters;
  DIM=tint(TEXT,BG,.30f);LINE=tint(BG,TEXT,.135f);CARD=tint(BG,TEXT,.055f);
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
  g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,960,660);g.setComposite(AlphaComposite.SrcOver);
  float phase=(System.nanoTime()/1e9*speed%1<0?0:(float)(System.nanoTime()/1e9*speed%1));
  ac=chroma?Color.HSBtoRGB(phase,.48f,1):accent;
  g.translate(-inset(),60);
  if(lib!=null&&pending==null)navigation();
  if(page==6&&lib!=null&&pending==null){landing();ghost();g.dispose();return;}
  if(page==3&&lib!=null&&pending==null){library();ghost();g.dispose();return;}

  if(dashboard()){dashboardUi(phase);ghost();g.dispose();return;}
  if(pending!=null){frame(310,261,340,78,22);symbol(332,289,14,ac);text(status,371,308,17,TEXT,false,265);g.dispose();return;}
  if(page==1&&selected<0&&canvas!=null)studio();else workbench();ghost();g.dispose();
 }
 private Library.Source restrict;
 private boolean turning;
 private final BufferedImage studioSurface=new BufferedImage(384,384,2);
 private final float[] studioDepth=new float[384*384];
 private double yaw=.64,pitch=.41,modelZoom=1;private boolean studioModel;
 private BufferedImage[] viewingFaces;
 private final Glide cards=new Glide(),packsScroll=new Glide(),choicesScroll=new Glide(),modes=new Glide();
 private static final class Glide {
  double at,to,max;
  int pos(){return (int)Math.round(at);}
  void reset(){at=to=0;}
  void limit(int size){max=Math.max(0,size);to=Math.clamp(to,0,max);at=Math.clamp(at,0,max);}
  void move(double delta){to=Math.clamp(to+delta,0,max);}
  boolean step(double f){
   int before=pos();at+=(to-at)*f;if(Math.abs(to-at)<.35)at=to;
   return before!=pos();
  }
 }
 private int clipTop=0,clipBottom=600;
 private Shape beforeClip;
 private void viewport(int top,int bottom){
  clipTop=top;clipBottom=bottom;beforeClip=g.getClip();g.clipRect(0,top,960,bottom-top);
 }
 private void endViewport(Glide scroll,int x){
  g.setClip(beforeClip);
  int h=clipBottom-clipTop;
  if(scroll.max>0){
   int size=Math.max(24,(int)(h*h/(h+scroll.max)));
   box(x,clipTop,3,h,3,LINE);
   box(x,clipTop+(int)Math.round((h-size)*scroll.at/scroll.max),3,size,3,tint(BG,ac,.72f));
  }
  clipTop=0;clipBottom=600;
 }
 private static boolean autoHide;
 private final Glide sidebarSlide=new Glide();
 private boolean sidebarOpen;
 private long lastHover;
 private int rail(){return 184-sidebarSlide.pos();}
 private void moveSidebar(long now,double f){
  boolean inside=my>=75&&my<540&&mx>=0;
  if(inside&&mx<(sidebarOpen?181:29)){sidebarOpen=true;lastHover=now;}
  else if(now-lastHover>150000000L)sidebarOpen=false;
  sidebarSlide.to=autoHide&&!sidebarOpen?151:0;
  refresh|=sidebarSlide.step(f);
 }
 private Creative creative;
 private boolean groupList,uiList;
 private int sidebarRows(){return uiList?UiAssets.names.length:groupList?creative.groups.size():Catalog.TABS.length-3;}
 private void queueUi(){
  var choice=new Catalog.Choice(restrict.title(),restrict,3);
  for(String k:restrict.ui)MixDraft.select(k,choice,List.of(k),false);
  shapes.clear();cache.clear();refresh=true;
  status="Queued "+restrict.ui.size()+" UI textures from "+restrict.title();
 }
 private String selectedCard="";
 private final Turntable spin=new Turntable();
 private String sectionName(int id){
  if(id==18)return "Results";
  if(id==0)return "UI";
  if(UiAssets.group(id))return UiAssets.names[id-UiAssets.FIRST];
  return id>=100?creative.groups.get(id-100).title():id==14?"Crystal PvP":Catalog.TABS[id];
 }
 private boolean eligible(String k){
  return restrict==null||((!motionOnly||restrict.motion.contains(k))&&Variants.has(restrict,k));
 }
 private String texture(String token){
  var e=creative.entries.get(token);
  if(e==null)return token;
  if(token.equals(selectedCard)&&e.parts().contains(target)&&eligible(target))return target;
  for(String k:e.parts())if(eligible(k))return k;
  return e.parts().getFirst();
 }
 private void pickCard(String token){
  String key=texture(token);selectedCard=token;choose(key);
 }
 private record Section(int id,int top,List<String> items){
  int height(){return ((items.size()+4)/5)*124;}
 }
 private record Card(int x,int y,int w,String key){}
 private final List<Card> visibleCards=new ArrayList<>();
 private final List<Section> sections=new ArrayList<>();
 private Section sectionAt(int y){
  Section active=null;
  for(var section:sections){
   if(section.top()>y+31&&active!=null)break;
   active=section;
  }
  return active;
 }
 private void syncMode(boolean immediate){
  var active=sectionAt(cards.pos());
  if(active!=null&&category!=active.id()){
   category=active.id();groupList=category>=100;uiList=UiAssets.group(category);
  }
  int size=sidebarRows();
  modes.limit(size*32-322);
  int y=(category-(uiList?UiAssets.FIRST:groupList?100:3))*32;
  if(y<0||y>=size*32)modes.reset();
  else if(y<modes.to)modes.to=y;
  else if(y+32>modes.to+322)modes.to=y+32-322;
  if(immediate)modes.at=modes.to;
 }
 private void switchMode(int index){
  details=false;focus=0;status="";refresh=true;
  if(!filter.isEmpty()){filter="";results(true);}
  for(Section part:sections)if(part.id()==index||index==1&&part.id()>=100||index==0&&UiAssets.group(part.id())){
   groupList=part.id()>=100;uiList=UiAssets.group(part.id());
   // Skip intervening off-screen rows for long jumps.
   cards.to=Math.min(part.top(),cards.max);
   cards.at=Math.clamp(cards.at,cards.to-176,cards.to+176);
   syncMode(false);return;
  }
  status=index==2?"No saved textures yet.":"No matching textures in this pack.";
 }
 private double modeDelta;
 private void stepMode(double v){
  if(sections.isEmpty())return;
  modeDelta-=v;int n=(int)modeDelta;modeDelta-=n;
  if(n==0)return;
  int i=sections.indexOf(sectionAt((int)cards.to));
  var part=sections.get(Math.clamp(i+n,0,sections.size()-1));
  details=false;refresh=true;
  cards.to=Math.min(part.top(),cards.max);
  cards.at=Math.clamp(cards.at,cards.to-176,cards.to+176);
 }
 private long scrollTime;
 private void glide(long now){
  double dt=Math.clamp((now-scrollTime)*1e-9,.001,.05);scrollTime=now;
  double f=1-Math.exp(-dt*17);
  if(page==1&&studioModel)refresh|=studioScroll.step(f);
  if(selected>=0)refresh|=choicesScroll.step(f);
  else if(page==3){
   moveSidebar(now,f);
   if(cards.step(f)){syncMode(false);refresh=true;}
   refresh|=modes.step(f);if(sourceList)refresh|=sourceScroll.step(f);
  }
  else if(page==0)refresh|=findScroll.step(f);
  else if(page>=4)refresh|=packsScroll.step(f);
 }
 private String packQuery="";
 private void heart(int x,int y,Library.Source pack){
  boolean saved=lib.favorite(pack);
  boolean hv=hit(x,y,36,36,()->{
   try{lib.star(pack);status=lib.favorite(pack)?"Added to favorites.":"Removed from favorites.";}catch(Exception e){error(e);}
  });
  heartShape(x,y,saved,hv);
 }
 private void heartShape(int x,int y,boolean saved,boolean hv){
  int col=saved?0xffff788f:hv?ac:DIM;
  var shape=new java.awt.geom.Path2D.Double();
  shape.moveTo(x+18,y+28);shape.curveTo(x-3,y+14,x+11,y+3,x+18,y+12);
  shape.curveTo(x+25,y+3,x+39,y+14,x+18,y+28);shape.closePath();
  stroke(1.7f,col);if(saved)g.fill(shape);else g.draw(shape);
 }
 private void browseMode(int tab,Library.Source pack){
  motionOnly=false;category=Math.max(1,tab);restrict=pack;filter="";cards.reset();target="";
  browse();
 }
 private void go(int dest){
  packsScroll.reset();packQuery="";nav(dest);status="";
 }
 private final DotField dots=new DotField();
 private void centered(String label,int cx,int y,int size,int color,boolean bold){
  g.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));
  int w=g.getFontMetrics().stringWidth(label);
  text(label,cx-w/2,y,size,color,bold,w+4);
 }
 private void pill(String title,int a,int b,int w,int h,boolean primary,Runnable action){
  boolean over=hit(a,b,w,h,action);
  int base=primary?TEXT:BG;
  box(a,b,w,h,h,over?tint(base,primary?BG:TEXT,.12f):base);
  rim(a,b,w,h,h,over?TEXT:primary?base:LINE);
  centered(title,a+w/2,b+h/2+5,14,primary?BG:TEXT,true);
 }
 // Center the narrower lists and settings using the same offset for drawing and input.
 private int inset(){
  return pending==null&&!dashboard()&&(selected>=0||page==0||page==2||page==4||page==5)?105:0;
 }
 private void navigation(){
  int origin=inset();
  clipTop=-60;
  int[] ids=SECTIONS;
  int a=origin+154;
  box(a-5,-52,662,44,44,BTN);rim(a-5,-52,662,44,44,LINE);
  for(int i=0;i<ids.length;i++){
   int id=ids[i],w=TAB_WIDTH[id];
   boolean active=SECTIONS[section()]==id;
   boolean hover=hit(a,-47,w,34,()->arm(1,id,TAB_NAME[id],null,()->{
    if(page==1&&playback!=null)playStrip();
    if(id==3)browseMode(0,null);
    else if(id==7){go(0);openList(2);}
    else go(id);
   }));
   if(active||hover)box(a,-47,w,34,34,active?TEXT:tint(BTN,TEXT,.09f));
   centered(TAB_NAME[id],a+w/2,-25,13,active?BG:hover?TEXT:DIM,active);
   a+=w;
  }
  if(Updates.status.startsWith("Restart")&&page!=2)
   pill(Updates.status,origin+816,-47,141,34,false,()->nav(2));
  if(moving&&carry==1){
   int pos=tabSlot(),left=origin+154;
   for(int i=0;i<pos;i++)left+=TAB_WIDTH[ids[i]];
   if(pos>sectionIndex(carried))left+=TAB_WIDTH[ids[pos]];
   box(left-2,-48,4,36,4,ac);
  }
  clipTop=0;
 }
 private void landing(){
  Runnable[] links={()->go(0),()->browseMode(0,null),()->go(5),()->nav(1),()->{go(0);openList(2);},()->nav(2)};
  int badge=tint(BG,TEXT,.058f);
  box(320,121,320,66,66,badge);rim(320,121,320,66,66,tint(BG,TEXT,.14f));
  String brand="Helium Textures";
  g.setFont(new Font("Segoe UI",Font.BOLD,30));
  int start=480-(g.getFontMetrics().stringWidth(brand)+24)/2;
  bars(start,143,22);
  text(brand,start+24,164,30,TEXT,true,282);
  centered("Mix your textures.",480,255,48,TEXT,true);
  centered("Paint your own.",480,303,46,tint(BG,TEXT,.56f),true);
  centered("Choose from your resource packs or start with a blank canvas.",480,348,15,DIM,false);
  pill("Browse textures",275,378,152,42,true,links[1]);
  pill("Pixel studio",437,378,124,42,false,links[3]);
  pill("Custom skies",571,378,130,42,false,links[4]);
  centered("Scroll to explore   ↓",480,585,13,DIM,false);
  box(192,469,576,77,24,tint(BG,TEXT,.028f));rim(192,469,576,77,24,LINE);
  String[] labels={"Resource packs","Saved textures","Favorite modes","Queued changes"};
  int[] counts={lib.sources.size(),lib.saved.size(),modeStars.size(),MixDraft.picks.size()};
  Runnable[] actions={()->go(4),()->browseMode(2,null),links[2],()->{go(0);reviewing=true;}};
  for(int i=0;i<4;i++){
   int left=192+i*144;
   if(i>0)box(left,481,1,53,0,LINE);
   boolean over=hit(left,469,144,77,actions[i]);
   text(""+counts[i],left+16,505,24,over?ac:TEXT,true,111);
   text(labels[i],left+16,527,13,over?TEXT:DIM,false,125);
  }
 }
 private void workbench(){
  String title=selected>=0?new String[]{"Sword packs","Spear packs","Custom skies"}[selected]:switch(page){case 1->"Pixel studio";case 2->"Appearance";case 4->"Sources";case 5->"Favorites";default->"Game modes";};
  if(page==0&&selected<0)title=reviewing?"Review":packQuery.isBlank()?"Game modes":"Quick find";
  text(title,235,49,24,TEXT,true,166);
  if(selected<0&&(page==0||page>=4)){
   int a=403;
   if(!packQuery.isEmpty())hit(843,20,40,40,()->{clearFind();packsScroll.reset();});
   hit(a,19,484,43,()->{reviewing=false;focus=5;});box(a,19,484,43,14,CARD);rim(a,19,484,43,14,focus==5?ac:LINE);symbol(a+11,28,13,DIM);
   String prompt=page==0?"Modes, textures, packs":page==5&&!favoritePacks?"Search modes":"Search packs";
   text(focus==5?packQuery+"|":packQuery.isEmpty()?prompt:packQuery,a+46,46,15,focus==5?TEXT:DIM,false,381);
   if(focus!=5&&packQuery.isEmpty())text("Ctrl+K",822,46,13,DIM,true,60);else if(!packQuery.isEmpty())symbol(851,28,6,DIM);
  }
  if(page==2&&selected<0){
   box(414,6,516,68,24,CARD);rim(414,6,516,68,24,LINE);
   text("Updates",431,32,16,TEXT,true,83);
   text("v"+Updates.version(),510,32,13,DIM,false,88);
   text(Updates.status,431,56,13,DIM,false,177);
   text("Auto-update",617,45,14,TEXT,true,98);
   toggleSwitch(714,27,Updates.enabled,Updates::toggle);
   pill("Check now",783,21,130,38,true,Updates::manual);
  }
  if(selected>=0)quiet("",6,894,20,47,false,this::close);
  box(231,82,702,1,0,LINE);
  if(lib==null){text(status,239,160,17,DIM,false,680);return;}
  if(selected>=0)list();
  else if(page==0||page==5&&!favoritePacks)home();
  else if(page==1)editor();
  else if(page==2)preferences();
  else packs();
  if(page==5&&selected<0)button(favoritePacks?"Game modes":"Favorite packs",242,552,160,38,false,()->{favoritePacks=!favoritePacks;packQuery="";packsScroll.reset();});
  else if(page!=0||selected>=0){
   box(239,547,692,1,0,LINE);
   if(selected==2){
    button(SkyExport.halfK?"512× faces":"Native sky",239,553,151,38,SkyExport.halfK,()->{
     SkyExport.halfK=!SkyExport.halfK;saveSettings();if(lib.get(2)!=null)apply();
    });
    text(status,405,578,14,DIM,false,510);
   }else if(page==2){
    t("Auto-hide sidebar",477,577,16,TEXT);
    toggleSwitch(629,555,autoHide,()->{autoHide=!autoHide;saveSettings();});
    t("Smooth dragging",242,577,16,TEXT);toggleSwitch(395,555,smooth,()->{smooth=!smooth;saveSettings();});
   }else text(status,239,578,15,DIM,false,692);
   if(page==2&&selected<0)button(extra?"Other profiles on":"Other profiles off",725,553,205,38,extra,()->{
    try{Path f=lib.config.resolve("profiles.enabled");if(extra) Files.deleteIfExists(f);else Files.writeString(f,"enabled");restrict=null;motionOnly=false;shapes.clear();cache.clear();scan();}catch(IOException e){error(e);}
   });
  }
 }
 private static final Set<String> modeStars=new HashSet<>();
 private boolean favoritePacks;
 private boolean reviewing,sourceList,packChanged;
 private int cursor;
 private final Glide sourceScroll=new Glide(),findScroll=new Glide();
 private record Result(String title,String kind,String key,Runnable open,int rank){}
 private final List<Result> foundRows=new ArrayList<>();
 private String lastFind;
 private final Map<String,String> searchNames=new LinkedHashMap<>();
 private void clearFind(){
  packQuery="";reviewing=false;focus=0;findScroll.reset();cursor=0;lastFind=null;refresh=true;
 }
 private void openTexture(String key){
  key=Variants.root(key);String typed=packQuery;clearFind();restrict=null;motionOnly=false;category=18;target="";cards.reset();
  filter=typed.isBlank()?Catalog.title(key):typed;
  browse();
  String wanted=key;
  String match=matches.stream().filter(t->texture(t).equals(wanted)).findFirst().orElse(key);
  if(matches.contains(match)){
   details=true;pickCard(match);openSources();cards.at=cards.to=Math.min(cards.max,matches.indexOf(match)/5*124);
  }
 }
 private void collectResults(){
  if(!reviewing&&packQuery.equals(lastFind))return;
  lastFind=reviewing?null:packQuery;foundRows.clear();
  if(reviewing){
   MixDraft.picks.forEach((key,p)->foundRows.add(new Result(Catalog.title(key),p.label(),key,()->openTexture(key),0)));
   return;
  }
  String q=Catalog.normalize(packQuery);
  if(q.isBlank())return;
  if(searchNames.isEmpty())for(String k:Catalog.tabs.get(2))searchNames.put(k,Catalog.normalize(Catalog.title(k)));
  for(int i=3;i<Catalog.TABS.length;i++){
   int id=i;String mode=sectionName(i),name=Catalog.normalize(mode);
   if(name.contains(q)||Catalog.normalize(Catalog.TABS[i]).contains(q))
    foundRows.add(new Result(mode,"Game mode",Catalog.tabs.get(i).getFirst(),()->browseMode(id,null),name.equals(q)?0:3));
  }
  for(var pack:lib.sources){
   String name=Catalog.normalize(pack.title());
   if(name.contains(q))foundRows.add(new Result(pack.title(),"Pack",null,()->{
    if(pack.has[2]&&pack.all.keySet().stream().noneMatch(Catalog.words::containsKey)){nav(0);openList(2);query=pack.title();}
    else browseMode(0,pack);
   },name.equals(q)?1:6));
  }
  String[] terms=q.split(" ");
  outer:for(var e:searchNames.entrySet()){
   String key=e.getKey(),name=e.getValue();
   for(String term:terms)if(!name.contains(term))continue outer;
   foundRows.add(new Result(Catalog.title(key),UiAssets.gui(key)?"UI texture":"Texture",key,()->openTexture(key),name.equals(q)?1:name.startsWith(q)?2:5));
  }
  foundRows.sort(Comparator.comparingInt(Result::rank));
 }
 private void quickFind(){
  collectResults();
  caption(reviewing?"PENDING CHANGES":"RESULTS   /   "+foundRows.size(),236,105);
  if(reviewing)button("Done",842,86,86,28,false,this::clearFind);
  else if(!foundRows.isEmpty())text("Enter to open",831,105,14,DIM,false,100);
  if(foundRows.isEmpty()){
   text(reviewing?"No pending picks":"No matches",237,165,19,TEXT,true,600);
   text(reviewing?"Choose a texture to start a mix.":"Try an item, game mode or pack name.",237,195,15,DIM,false,600);
  }
  findScroll.limit(foundRows.size()*55-6-389);
  viewport(119,508);
  for(int i=findScroll.pos()/55;i<foundRows.size();i++){
   int y=119+55*i-findScroll.pos();if(y>=508)break;
   var row=foundRows.get(i);
   boolean over=hit(235,y,reviewing?589:690,49,row.open());
   int color=over||i==cursor&&focus==5?tint(BG,ac,.15f):tint(BG,TEXT,.05f);
   box(235,y,690,49,14,color);
   if(row.key()!=null)tile(row.key(),thumb(row.key()),249,y+7,35,119,508);else symbol(255,y+12,14,ac);
   text(row.title(),299,y+30,15,TEXT,true,reviewing?240:460);
   text(row.kind(),reviewing?552:792,y+30,14,over?ac:DIM,false,reviewing?264:101);
   if(reviewing)button("Undo",833,y+7,84,35,false,()->{undoChoice(row.key());if(MixDraft.picks.isEmpty())clearFind();});
   else text("›",899,y+31,21,DIM,false,19);
  }
  endViewport(findScroll,932);
 }
 private void homeFooter(){
  box(231,514,701,1,0,LINE);
  int n=MixDraft.picks.size();
  if(n>0){
   if(!reviewing)button("Review "+n+(n==1?" pick":" picks"),235,535,170,43,false,()->{clearFind();reviewing=true;});
   else button(undoUntil>System.currentTimeMillis()?"Confirm clear":"Clear picks",235,535,152,43,false,()->{
    long now=System.currentTimeMillis();if(now>undoUntil){undoUntil=now+3000;return;}
    MixDraft.picks.clear();shapes.clear();cache.clear();undoUntil=0;clearFind();
   });
  }else{
   button("Saved",235,535,105,43,false,()->browseMode(2,null));
   quiet(taps>0?"Reset "+taps+"/3":"Reset",8,350,535,116,false,this::resetMix);
  }
  text(status,470,562,14,DIM,false,279);
  if(n>0||packChanged)button("Save & apply",765,535,166,43,true,()->{saveMix();if(MixDraft.picks.isEmpty())clearFind();});
  else button("Browse packs",765,535,166,43,true,()->go(4));
 }
 private BufferedImage sample(String target,Catalog.Choice option){
  String key="choice:"+target+"|"+option.mode()+"|"+(option.pack()==null?"":option.pack().path);
  if(cache.containsKey(key))return cache.get(key);
  BufferedImage result=null;
  try{
   var d=Catalog.image(target,option,lib);
   var loop=Timeline.parse(d.image(),d.meta());
   var im=loop==null?d.image():loop.current();
   double scale=Math.min(1,(UiAssets.gui(target)?96.:target.contains("/entity/")?128.:48.)/Math.max(im.getWidth(),im.getHeight()));
   int w=Math.max(1,(int)(im.getWidth()*scale)),h=Math.max(1,(int)(im.getHeight()*scale));
   result=new BufferedImage(w,h,2);
   var pen=result.createGraphics();pen.drawImage(im,0,0,w,h,null);pen.dispose();
  }catch(Exception ignored){}
  cache.put(key,result);return result;
 }
 private void sourceDrawer(){
  box(696,80,249,455,14,tint(BG,TEXT,.032f));rim(696,80,249,455,14,LINE);
  var selectedEntry=creative.entries.get(selectedCard);
  text(selectedEntry==null?Catalog.title(target):selectedEntry.name(),709,109,16,TEXT,true,185);
  quiet("",6,900,80,42,false,()->sourceList=false);
  previewImage();
  String hoverName="Click or drag onto the preview";sourceScroll.limit(sources.size()*52-5-180);
  viewport(311,491);
  for(int i=sourceScroll.pos()/52;i<sources.size();i++){
   int index=i,y=311+52*i-sourceScroll.pos();if(y>=491)break;
   var option=sources.get(i);boolean active=sourceIndex==i;
   var thumbnail=sample(Variants.available(target,option,lib),option);
   boolean over=hit(704,y,230,47,()->arm(3,index,option.label(),thumbnail,()->{sourceList=false;sourceIndex=index;source(0);queueChoice();}));
   box(704,y,230,47,11,active?tint(BG,ac,.19f):over?tint(BG,ac,.1f):BTN);
   if(UiAssets.gui(target))fit(thumbnail,711,y+5,36,36);
   else spin.add(model(selectedEntry,target,thumbnail,option),target,thumbnail,null,711,y+5,36,311,491);
   text(option.label(),753,y+29,13,active?ac:TEXT,true,151);
   if(active)symbol(905,y+11,7,ac);
   if(over)hoverName=option.label();
  }
  endViewport(sourceScroll,938);
  text(hoverName,709,518,13,DIM,false,226);
 }

 
 private void home(){
  if(page==0&&(reviewing||!packQuery.isBlank())){quickFind();homeFooter();return;}
  int slot=0;
  var order=new ArrayList<Integer>();
  for(int i=3;i<Catalog.TABS.length;i++)order.add(i);
  order.sort(Comparator.comparing(i->!modeStars.contains(Catalog.TABS[i])));
  for(int i:order){
   String name=Catalog.TABS[i];if(page==5&&!modeStars.contains(name))continue;
   String extra=i==8?" carts minecart":i==14?" crystal":i==11?" nethpot":i==12?" survival":i==13?" diasmp":i==17?" legacy diamond smp":i==10?" diamond pot":"";
   if(!(name.toLowerCase(Locale.ROOT)+extra).contains(packQuery.toLowerCase(Locale.ROOT).strip()))continue;
   int j=i,a=235+slot%3*237,b=98+slot/3*81;slot++;
   boolean fav=hit(a+181,b+31,36,36,()->{if(!modeStars.remove(name))modeStars.add(name);saveSettings();});
   boolean hv=hit(a,b,222,71,()->browseMode(j,null));
   int bg=modeStars.contains(name)?tint(BG,ac,.085f):tint(BG,TEXT,.047f);
   box(a,b,222,71,16,hv?tint(bg,ac,.10f):bg);
   rim(a,b,222,71,16,hv?ac:LINE);
   var keys=Catalog.tabs.get(j);
   box(a+13,b+11,49,49,14,tint(BG,ac,hv?.16f:.066f));
   tile(keys.get(0),thumb(keys.get(0)),a+19,b+17,37,99,475);
   text(i==14?"Crystal PvP":name,a+74,b+31,16,TEXT,true,145);
   heartShape(a+181,b+31,modeStars.contains(name),fav);
   text(keys.size()+" textures",a+74,b+53,14,hv?ac:DIM,false,135);
  }
  if(slot==0)text(page==5?"Tap a heart on Game modes to add a favorite.":"No matching modes",246,173,18,DIM,false,500);
  if(page==5)return;
  homeFooter();
 }
 private boolean motionOnly;
 private void animations(Library.Source pack){
  motionOnly=true;restrict=pack;category=1;filter="";target="";cards.reset();browse();
 }
 private void packs(){
  var list=lib.sources.stream().filter(s->(page!=5||lib.favorite(s))&&s.title().toLowerCase(Locale.ROOT).contains(packQuery.toLowerCase(Locale.ROOT))).sorted(Comparator.comparing(s->!lib.favorite(s))).toList();
  packsScroll.limit((list.size()+1)/2*126-12-376);viewport(99,475);
  if(list.isEmpty())text(page==5?"Use the heart beside a pack to add it here.":"No matching resource packs found.",239,188,18,DIM,false,665);
  for(int i=packsScroll.pos()/126*2;i<list.size();i++){
   var source=list.get(i);int x=238+i%2*352,y=99+i/2*126-packsScroll.pos();if(y>=475)break;
   long count=Catalog.tabs.get(2).stream().filter(k->Variants.has(source,k)).count();
   boolean hv=hit(x,y,285,70,()->{
    if(count>0)browseMode(0,source);
    else if(source.has[2]){lib.pick[2]=lib.choices.get(2).indexOf(source);preview();apply();}
    else status="No matching textures found.";
   });
   box(x,y,340,114,15,hv?tint(BG,ac,.09f):CARD);rim(x,y,340,114,15,hv?ac:LINE);
   text(source.title(),x+17,y+32,16,TEXT,true,260);
   heart(x+292,y+7,source);
   text(count>0?count+" textures":source.has[2]?"Apply sky":"No matching textures",x+17,y+57,14,DIM,false,265);
   if(count>0)button("Browse",x+14,y+69,103,34,false,()->browseMode(0,source));
   if(!source.motion.isEmpty()&&count>0)button("Animations",x+125,y+69,129,34,false,()->animations(source));
   if(!source.ui.isEmpty())button("UI",x+262,y+69,64,34,false,()->browseMode(UiAssets.FIRST,source));
  }
  endViewport(packsScroll,937);
  text(list.size()+" packs",239,513,15,DIM,false,260);
  button("Rescan",812,486,118,40,false,()->{shapes.clear();cache.clear();scan();});
 }


 private void chosen(int k){
  fromWeapons=false;selected=-1;focus=0;preview();if(!dirty)canvas=null;
  if(k==2){apply();return;}packChanged=true;
  status=lib.choices.get(k).size()==1?"No matching packs found.":"Apply mix to reload resources.";
 }
 private List<Integer> filtered(){
  var matches=new ArrayList<Integer>();var l=lib.choices.get(selected);
  for(int i=0;i<l.size();i++)if((i==0?"Use active packs":l.get(i).title()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))matches.add(i);
  return matches;
 }
 private void list(){
  var matches=filtered();choicesScroll.limit(matches.size()*62-7-371);
  hit(239,102,559,45,()->focus=1);box(239,102,559,45,14,CARD);rim(239,102,559,45,14,focus==1?ac:LINE);
  symbol(253,113,13,DIM);text(focus==1?query+"|":query.isEmpty()?"Search packs":query,291,131,17,focus==1?TEXT:DIM,false,390);
  button("Clear",810,102,121,45,false,()->{query="";choicesScroll.reset();});
  viewport(164,535);
  for(int i=choicesScroll.pos()/62;i<matches.size();i++){
   int id=matches.get(i),b=164+i*62-choicesScroll.pos();if(b>=535)break;boolean on=lib.pick[selected]==id;
   boolean hov=hit(239,b,692,55,()->{lib.pick[selected]=id;chosen(selected);});
   box(239,b,692,55,14,on?tint(BG,ac,.12f):hov?LINE:CARD);rim(239,b,692,55,14,on?tint(BG,ac,.44f):LINE);symbol(254,b+15,id==0?14:selected==2?1:0,on?ac:DIM);
   text(id==0?"Use active packs":lib.choices.get(selected).get(id).title(),292,b+34,17,on?ac:TEXT,true,567);
   symbol(885,b+15,on?7:10,on?ac:DIM);
  }
  endViewport(choicesScroll,937);
  if(matches.isEmpty())t("No matching packs",247,214,21,DIM);
 }
 private boolean picking;
 private void copyHex(int c){
  String value=String.format("#%06X",c&0xffffff);
  client.keyboard.setClipboard(value);status="Copied "+value;
 }
 private void hex(int a,int b,boolean theme){
  int value=theme?color():ink,id=theme?3:2;
  button(focus==id?"#"+input+"|":String.format("#%06X",value&0xffffff),a,b,205,40,false,()->{focus=id;input="";status="Type six hex digits, then Enter.";});
  box(a+217,b,46,40,10,value);hit(a+217,b,46,40,()->copyHex(value));
 }
 private void bar(int a,int b,int w,float value,int id){
  box(a,b,w,7,7,0xff393942);box(a,b,(int)(w*value),7,7,ac);box(a+(int)(w*value)-8,b-5,17,17,17,TEXT);
  hit(a-8,b-9,w+16,25,()->{slider=id;slide();});
 }
 private void slide(){
  if(slider==6&&clip!=null){clip.seek(Math.round(Math.clamp((mx-662)/214f,0f,1f)*(clip.order.length-1)));refresh=true;}
  if(slider==3||slider==4)adjustWheel();
  if(slider==5)opacity=1+Math.round(254*Math.clamp((mx-665)/275f,0f,1f));
  if(slider==1){int size=1+Math.round(31*Math.clamp((mx-665)/275f,0f,1f));if(onEdge())edgeBrush=size;else brush=size;}
  if(slider==2)speed=.05f+.95f*Math.clamp((mx-559)/345f,0f,1f);
 }
 private int category=1,sourceIndex;
 private String filter="",target="assets/minecraft/textures/item/diamond_sword.png";
 private List<String> matches=List.of();
 private List<Catalog.Choice> sources=List.of();
 private Catalog.ImageData viewing;
 private final Map<String,BufferedImage> cache=new LinkedHashMap<>(128,.75f,true){
  protected boolean removeEldestEntry(Map.Entry<String,BufferedImage> e){return size()>150;}
 };
 private void tile(String key,BufferedImage image,int x,int y,int size,int top,int bottom){
  if(UiAssets.gui(key))fit(image,x,y,size,size);
  else spin.add(null,key,image,null,x,y,size,top,bottom);
 }
 private final Map<String,PreviewMesh> shapes=new HashMap<>();
 private PreviewMesh.Bound model(Creative.Entry entry,String key,BufferedImage image,Catalog.Choice choice){
  if(Flames.is(key))return null;
  if(creative==null||image==null||!(key.startsWith(Catalog.ROOT+"entity/")||key.startsWith(Catalog.BLOCK)))return null;
  if(entry==null){
   var owners=creative.shared.get(Variants.root(key));
   entry=creative.byId.get(owners!=null&&owners.size()==1?owners.iterator().next():Faces.name(key));
  }
  if(entry==null)return null;
  var stack=entry.stack();
  var mesh=shapes.computeIfAbsent(entry.id(),id->PreviewMesh.capture(stack));
  String primary=choice==null?key:Variants.available(key,choice,lib);
  return mesh.bind(part->{
   if(part.equals(primary))return image;
   // A partial pack may supply only one face. Keep the other faces on their normal textures.
   var source=choice;
   if(source==null){
    var pick=MixDraft.picks.get(Variants.root(part));
    if(restrict!=null)source=new Catalog.Choice("",restrict,3);
    else if(pick!=null&&pick.mode()>=0)try{source=pick.resolve(lib);}catch(IOException missing){return null;}
    else if(lib.art&&lib.saved.contains(part)&&!lib.off.contains(part))source=new Catalog.Choice("",null,2);
   }
   if(source==null||source.mode()==3&&!source.pack().all.containsKey(part)||source.mode()==2&&!lib.saved.contains(part))
    source=new Catalog.Choice("",null,1);
   return sample(part,source);
  });
 }
 private BufferedImage[] caps(String key,BufferedImage image){
  BufferedImage[] sides=null;
  if(key.endsWith("_log.png")||key.endsWith("_stem.png")||key.endsWith("/bamboo_block.png")||key.endsWith("_side.png")||key.endsWith("_side0.png")){
   String end=key.replaceFirst("(_side0?)?[.]png$","_top.png");
   if(Catalog.KEYS.contains(end)&&(restrict==null||restrict.all.containsKey(end))){
    BufferedImage cap=thumb(end);
    if(cap!=null)sides=new BufferedImage[]{image,image,image,image,cap,cap};
   }
  }
  return sides;
 }
 private BufferedImage thumb(String k){
  String ck=page==3&&restrict!=null?restrict.path+"|"+k:k;
  if(cache.containsKey(ck))return cache.get(ck);
  BufferedImage result=null;
  try{
   var choice=page==3&&restrict!=null?new Catalog.Choice(restrict.title(),restrict,3):lib.art&&Variants.saved(lib,k)&&!lib.off.contains(k)?new Catalog.Choice("",null,2):new Catalog.Choice("",null,k.equals("pack.png")?0:1);
   var edit=MixDraft.picks.get(Variants.root(k));
   if(edit!=null&&restrict==null&&edit.mode()>=0)choice=edit.resolve(lib);
   String part=k;
   if(choice.mode()==3&&!choice.pack().all.containsKey(k)||choice.mode()==2&&!lib.saved.contains(k))
    part=Variants.available(k,choice,lib);
   var im=Library.decode(Catalog.read(part,choice,lib));
   int w=im.getWidth(),h=im.getHeight();
   if(h>w&&h%w==0&&(k.startsWith(Library.ITEM)||k.contains("/block/")))h=w;
   double scale=Math.min(1,(UiAssets.gui(k)||k.contains("/entity/")?128.:48.)/Math.max(w,h));
   result=new BufferedImage(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),2);
   var gg=result.createGraphics();gg.drawImage(im,0,0,result.getWidth(),result.getHeight(),0,0,w,h,null);gg.dispose();
  }catch(Exception ignored){}
  cache.put(ck,result);return result;
 }
 private void fit(BufferedImage im,int x,int y,int w,int h){
  if(im==null){symbol(x+w/2-12,y+h/2-12,14,DIM);return;}
  double factor=Math.min((double)w/im.getWidth(),(double)h/im.getHeight());
  int u=Math.max(1,(int)Math.round(im.getWidth()*factor)),v=Math.max(1,(int)Math.round(im.getHeight()*factor));
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  g.drawImage(im,x+(w-u)/2,y+(h-v)/2,u,v,null);
 }
 private boolean fromWeapons;
 private void weaponPacks(int k){
  nav(0);openList(k);fromWeapons=true;
 }
 private void browse(){
  reviewing=false;sourceList=false;
  if(lib==null||pending!=null)return;
  if(creative==null)creative=new Creative(client);
  details=motionOnly;packQuery="";fromWeapons=false;page=3;edit=false;focus=0;selected=-1;binding=false;refresh=true;
  sidebarOpen=false;lastHover=0;sidebarSlide.limit(151);
  sidebarSlide.at=sidebarSlide.to=autoHide?151:0;
  modeDelta=0;results(false);status="";
 }
 private void results(boolean reset){
  sections.clear();sourceList=false;editRequested=false;
  int top=0,landing=-1;
  var found=new LinkedHashSet<String>();
  String[] terms=Catalog.normalize(filter).split(" ");
  int creativeSize=creative.groups.size(),size=creativeSize+UiAssets.names.length;
  for(int i=0;i<size+Catalog.TABS.length-2;i++){
   int id=i<creativeSize?100+i:i<size?UiAssets.FIRST+i-creativeSize:i-size+2;
   List<String> keys;
   if(id>=100){
    keys=new ArrayList<>();
    outer:for(String token:creative.groups.get(i).cards()){
     var e=creative.entries.get(token);
     for(String term:terms)if(!e.search().contains(term))continue outer;
     if(restrict==null||e.parts().stream().anyMatch(this::eligible))keys.add(token);
    }
   }else keys=(UiAssets.group(id)?UiAssets.search(id,terms):Catalog.search(id,filter,lib)).stream().filter(this::eligible).toList();
   if(keys.isEmpty())continue;
   var part=new Section(id,top,keys);
   sections.add(part);found.addAll(keys);
   if(id==category||landing<0&&UiAssets.group(category)&&UiAssets.group(id))landing=top;
   top+=part.height()+42;
  }
  if(!filter.isBlank()){
   // Distinct inventory models can share one sprite (planks, fence, slab, stairs).
   var unique=new LinkedHashMap<String,String>();
   var covered=new HashSet<String>();
   for(String token:found){
    var e=creative.entries.get(token);
    if(e!=null){
     unique.putIfAbsent(e.id()+"|"+e.name(),token);
     covered.add(texture(token));
     if(e.id().endsWith("shulker_box")||e.id().equals("conduit"))covered.addAll(e.parts());
    }
   }
   for(String token:found)if(!creative.entries.containsKey(token)&&!covered.contains(token))unique.putIfAbsent(token,token);
   for(String k:Catalog.tabs.get(2)){
    if(!eligible(k)||covered.contains(k))continue;
    String name=Catalog.normalize(Catalog.title(k));boolean ok=true;
    for(String term:terms)if(!name.contains(term)){ok=false;break;}
    if(ok)unique.putIfAbsent(k,k);
   }
   var ordered=new ArrayList<>(unique.values());String q=Catalog.normalize(filter);
   ordered.sort(Comparator.comparingInt(t->{
    var entry=creative.entries.get(t);
    String name=Catalog.normalize(entry==null?Catalog.title(texture(t)):entry.name());
    return name.equals(q)?0:name.startsWith(q)?1:2;
   }));
   sections.clear();found.clear();found.addAll(ordered);
   if(!found.isEmpty())sections.add(new Section(18,0,List.copyOf(found)));
   landing=0;top=((found.size()+4)/5)*124+42;
  }
  matches=List.copyOf(found);
  int lastStart=sections.isEmpty()?0:sections.getLast().top();
  cards.limit(Math.max(lastStart,top-42-7-420));
  if(reset||target.isEmpty())cards.at=cards.to=reset?0:Math.max(0,landing);
  syncMode(true);
  if(matches.isEmpty()){viewing=null;clip=null;details=false;return;}
  groupList=category>=100;uiList=UiAssets.group(category);syncMode(true);
  if(reset||target.isEmpty()||!found.contains(selectedCard))pickCard(sectionAt(cards.pos()).items().getFirst());
  else pickCard(selectedCard);
 }
 private void choose(String k){
  sourceList=false;
  if(!k.equals(target)){yaw=.64;pitch=.41;modelZoom=1;}
  target=k;sourceIndex=0;sources=Catalog.options(lib,k);
  if(!changed(k)&&Variants.saved(lib,k))sourceIndex=1;
  var pick=MixDraft.picks.get(k);
  if(pick!=null&&pick.mode()>=0)for(int i=0;i<sources.size();i++)if(pick.matches(sources.get(i)))sourceIndex=i;
  if(restrict!=null)for(int i=0;i<sources.size();i++)if(sources.get(i).pack()==restrict)sourceIndex=i;
  source(0);
 }
 private void source(int dir){
  sourceIndex=Math.floorMod(sourceIndex+dir,sources.size());
  clip=null;drawClip=normal=null;showingDraw=false;applyGroup=false;viewingFaces=null;try{var ch=sources.get(sourceIndex);viewing=Catalog.image(Variants.available(target,ch,lib),ch,lib);clip=Timeline.parse(viewing.image(),viewing.meta());if(clip!=null&&details&&motionOnly)clip.toggle();if(details)prepareDraw(ch);else{stages=null;poses=null;normal=clip;}if(ch.mode()==2||ch.mode()==1&&changed(target)){var savedFaces=Faces.load(lib,target);if(savedFaces!=null)viewingFaces=savedFaces;}
   var pick=MixDraft.picks.get(target);
   if(pick!=null&&pick.matches(ch)&&stages!=null)applyGroup=pick.group();
   if(dir!=0)queueChoice();
  }
  catch(Exception e){viewing=null;error(e);}
 }
 private void search(){
  focus=4;
 }
 private Timeline clip,editingClip;
 private int editTile;
 private final Map<Integer,BufferedImage> frameEdits=new HashMap<>();
 private boolean still;
 private Timeline playback;
 private long confirmFlatten;
 private void editStrip(int delta,int change){
  if(sides!=null&&(sides.length==2?Edges.painted(sides):java.util.Arrays.stream(sides).anyMatch(side->side!=sides[0]))&&System.nanoTime()>confirmFlatten){
   confirmFlatten=System.nanoTime()+3500000000L;
   status="Animate again to use the front only. Saving will replace custom sides.";return;
  }
  if(playback!=null)playStrip();
  try{
   int ticks=Math.clamp((long)FrameStrip.ticks(editingClip,editTile)+change,1,Integer.MAX_VALUE);
   var next=FrameStrip.edit(saveSheet(),artMeta,editTile,delta,ticks);
   snapshot();frameEdits.clear();sides=null;face=0;faceCopy=false;confirmFlatten=0;
   artMeta=next.meta();editingClip=Timeline.parse(next.image(),artMeta);editTile=next.selected();
   canvas=editingClip==null?next.image():editingClip.frame(editTile);
   status=editingClip==null?"One frame left. This texture is now static.":"Select a frame to paint. Each tick lasts 50 ms.";
  }catch(IllegalArgumentException ex){status=ex.getMessage();}
 }
 private void playStrip(){
  if(playback!=null){jumpStep(playback.step);return;}
  playback=Timeline.parse(saveSheet(),artMeta);
  if(playback!=null)playback.toggle();
  status="Previewing animation. Pause or select a frame to paint.";
 }
 private void animationBar(){
  int count=editingClip.order.length,current=playback==null?stepForTile():playback.step;
  if(still){caption("STILL IMAGE",665,435);text("Only the selected frame will be saved.",665,470,13,DIM,false,275);return;}
  caption("FRAME  "+(current+1)+" / "+count,665,433);
  button("−",801,412,30,30,false,()->editStrip(0,-1));
  text(FrameStrip.delay(editingClip,current)+" ticks",838,433,13,ac,true,70);
  button("+",910,412,30,30,false,()->editStrip(0,1));
  button("‹",665,448,27,42,false,()->navigateFrame(-1));
  if(carry!=2)frameFirst=Math.clamp(current-2,0,Math.max(0,count-5));
  int first=frameFirst;
  for(int j=0;j<5&&first+j<count;j++){
   int id=first+j,a=697+j*43;
   int tile=editingClip.order[id];
   var thumb=frameEdits.getOrDefault(tile,editingClip.frame(tile));
   boolean hot=hit(a,448,39,42,()->{playback=null;arm(2,id,"",thumb,()->jumpStep(id));});
   box(a,448,39,42,8,id==current?tint(BG,ac,.2f):BTN);
   fit(thumb,a+4,453,31,31);
   if(moving&&carry==2&&frameSlot()==id)box(a,444,39,3,3,ac);
   if(hot||id==current)rim(a,448,39,42,8,ac);
  }
  button("›",913,448,27,42,false,()->navigateFrame(1));
  button(playback==null?"Play":"Pause",665,498,75,33,playback!=null,this::playStrip);
  button("+ Frame",747,498,103,33,false,()->editStrip(1,0));
  button("Delete",857,498,83,33,false,()->editStrip(-1,0));
 }
 private int stepForTile(){
  if(editingClip.tile()==editTile)return editingClip.step;
  for(int i=0;i<editingClip.order.length;i++)if(editingClip.order[i]==editTile)return i;
  return 0;
 }
 private void moveFrame(int from,int to){
  if(from==to)return;
  var meta=FrameStrip.move(editingClip,artMeta,from,to);
  var next=Timeline.parse(editingClip.sheet,meta);
  if(next==null)return;
  snapshot();artMeta=meta;editingClip=next;jumpStep(to);
 }
 private void navigateFrame(int delta){jumpStep((playback==null?stepForTile():playback.step)+delta);}
 private void jumpStep(int step){
  playback=null;
  if(editingClip==null||still)return;
  editingClip.seek(step);editTile=editingClip.tile();
  canvas=frameEdits.getOrDefault(editTile,editingClip.frame(editTile));
  studioModel=false;painting=false;discard=false;refresh=true;
  status="Frame "+(editingClip.step+1)+" of "+editingClip.order.length+"   ·   Changes stay in this drawing until saved.";
 }
 private void toggleStill(){
  snapshot();still=!still;
  status=still?"Save as one still image. Undo to keep the animation.":"Animation restored. Frame timing is unchanged.";
 }

 private boolean applyGroup;
 private String[] poses;
 private Catalog.ImageData[] stages;
 private Timeline normal,drawClip;
 private boolean showingDraw;
 private void prepareDraw(Catalog.Choice choice){
  normal=clip;showingDraw=false;poses=null;drawClip=null;stages=null;
  var set=Variants.all(target);
  if(set.size()<2)return;
  try{
   var list=new ArrayList<Catalog.ImageData>();var keys=new ArrayList<String>();
   var strip=new BufferedImage(128,128*set.size(),2);
   var p=strip.createGraphics();
   for(String k:set){
    Catalog.ImageData d;
    try{d=Catalog.image(k,choice,lib);}catch(Exception e){continue;}
    var tl=Timeline.parse(d.image(),d.meta());
    p.drawImage(tl==null?d.image():tl.current(),0,keys.size()*128,128,128,null);
    list.add(d);keys.add(k);
   }
   p.dispose();if(keys.size()<2)return;
   poses=keys.toArray(String[]::new);stages=list.toArray(Catalog.ImageData[]::new);
   if(Faces.supports(target)&&normal==null){
    // Caps and bark are simultaneous faces, not a timed animation.
    applyGroup=choice.mode()!=2;
    if(Faces.columns.containsKey(Faces.name(target))&&keys.contains(target)&&keys.contains(target.replace(".png","_top.png"))){
     var side=list.get(keys.indexOf(target)).image();
     var cap=list.get(keys.indexOf(target.replace(".png","_top.png"))).image();
     if(side.getWidth()==cap.getWidth()&&side.getHeight()==cap.getHeight())
      viewingFaces=new BufferedImage[]{side,side,side,side,cap,cap};
    }
    return;
   }
   drawClip=Timeline.parse(strip.getSubimage(0,0,128,128*keys.size()),"{\"animation\":{\"frametime\":9}}".getBytes());
   applyGroup=choice.mode()!=2;
   if(normal==null){showingDraw=true;clip=drawClip;if(details&&motionOnly)clip.toggle();}
  }catch(Exception e){error(e);}
 }
 private String poseLabel(){
  String k=poses[drawClip.tile()];
  if(k.contains("pulling"))return "Pull "+(1+k.charAt(k.length()-5)-'0')+" / 3";
  if(!k.contains("/bow")&&!k.contains("/crossbow")){
   String n=k.substring(k.lastIndexOf('/')+1,k.length()-4).replace('_',' ');
   return (drawClip.tile()+1)+"/"+poses.length+"  "+n.substring(Math.max(0,n.length()-15));
  }
  return k.contains("firework")?"Rocket":k.contains("arrow")?"Loaded":"Idle";
 }
 private void animationButton(){
  if(drawClip==null&&normal==null)return;
  button(showingDraw?"Animations · Stages":drawClip!=null?"Animations · Loop":"Animations",709,503,228,34,clip!=null&&clip.playing,()->{
   if(drawClip!=null&&normal!=null){showingDraw=!showingDraw;clip=showingDraw?drawClip:normal;if(!clip.playing)clip.toggle();}
   else clip.toggle();
  });
 }
 private String saveLabel(){
  return MixDraft.picks.isEmpty()?"Save & apply":"Save & apply ("+MixDraft.picks.size()+")";
 }
 private void invalidateChoice(String k){
  cache.remove(k);cache.remove("model:|"+k);refresh=true;
 }
 private void queueChoice(){
  burst=System.nanoTime();burstX=mx;burstY=my;
  if(viewing==null||sources.isEmpty())return;
  var choice=sources.get(sourceIndex);
  boolean all=Flames.is(target)||applyGroup&&stages!=null;
  if(choice.mode()==2&&changed(target))MixDraft.picks.remove(target);
  else MixDraft.select(target,choice,all&&poses!=null?Arrays.asList(poses):List.of(Variants.available(target,choice,lib)),all);
  invalidateChoice(target);undoUntil=0;status="";
 }
 private void undoChoice(String key){
  MixDraft.picks.remove(key);invalidateChoice(key);
  if(key.equals(target))choose(key);
  status="Choice undone.";
 }
 private void toggleOverride(String key){
  if(MixDraft.picks.containsKey(key)){undoChoice(key);return;}
  if(changed(key))MixDraft.disable(key);
  else if(Variants.saved(lib,key))MixDraft.select(key,new Catalog.Choice("Saved art",null,2),List.of(),false);
  invalidateChoice(key);if(key.equals(target))choose(key);
 }
 private long undoUntil;
 private void undoAll(){
  long now=System.currentTimeMillis();
  if(now>undoUntil){undoUntil=now+3000;return;}
  MixDraft.picks.clear();undoUntil=0;shapes.clear();cache.clear();status="Pending choices cleared.";results(false);
 }
 private void controlsForAnimation(){
  if(clip==null||viewing==null)return;
  button(clip.playing?"Pause":"Play",512,554,85,36,clip.playing,()->clip.toggle());
  button("‹",605,554,40,36,false,()->clip.seek(clip.step-1));
  button("›",894,554,40,36,false,()->clip.seek(clip.step+1));
  hit(654,551,230,41,()->{slider=6;slide();});
  timelineBar();
 }
 private void timelineBar(){
  box(653,551,233,42,0,BG);
  int a=662,w=214;
  text(showingDraw?poseLabel():"Step "+(clip.step+1)+" / "+clip.order.length,a,569,14,TEXT,true,142);
  text(String.format(Locale.ROOT,"%.1f s",clip.duration/20.),817,569,13,DIM,false,64);
  box(a,578,w,5,5,LINE);box(a,578,Math.max(3,(clip.step+1)*w/clip.order.length),5,5,ac);
 }
 private void openSources(){
  editRequested=true;sourceList=true;sourceScroll.limit(sources.size()*52-185);
  sourceScroll.at=sourceScroll.to=Math.clamp(sourceIndex*52-52,0,sourceScroll.max);
 }
 private void previewImage(){
  box(708,128,230,174,16,tint(BG,ac,.045f));rim(708,128,230,174,16,LINE);
  if(viewing==null)return;
  BufferedImage im=clip==null?viewing.image():clip.current();
  if(!UiAssets.gui(target))spin.large(model(creative.entries.get(selectedCard),target,im,sources.get(sourceIndex)),target,im,viewingFaces);
  else fit(im,718,135,210,157);
 }
 void animatePreview(long now){
  if(sourceList||page!=3||!details||matches.isEmpty()||screen==null||clip==null||viewing==null||!clip.advance(now)||pending!=null||refresh)return;
  g=screen.createGraphics();g.scale(screen.getWidth()/960.,screen.getHeight()/660.);g.translate(0,60);
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
  g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
  g.clipRect(710,130,226,170);previewImage();g.setClip(null);timelineBar();g.dispose();
  Panel.update(screen,709,189,228,172);Panel.update(screen,652,610,235,44);
 }
 private BufferedImage saveSheet(){
  if(editingClip==null)return sides==null?canvas:sides[0];
  if(still)return canvas;
  BufferedImage out=cloneImage(editingClip.sheet);
  int w=editingClip.w,h=editingClip.h;
  for(var entry:frameEdits.entrySet()){
   int tile=entry.getKey();
   out.setRGB((tile%editingClip.columns)*w,(tile/editingClip.columns)*h,w,h,entry.getValue().getRGB(0,0,w,h,null,0,w),0,w);
  }
  return out;
 }


 private boolean changed(String key){
  if(!lib.art)return false;
  for(String p:Variants.all(key))if(lib.saved.contains(p)&&!lib.off.contains(p))return true;
  return false;
 }
 private boolean details,editRequested;
 private void heading(Section part,int left,int right,int baseline){
  int j=part.id();
  String name=sectionName(j);
  text(name,left+2,baseline,17,TEXT,true,231);
  if(!details&&restrict!=null&&UiAssets.group(j)&&!motionOnly&&baseline==104)
   button("Queue all UI ("+restrict.ui.size()+")",left+235,79,190,33,false,this::queueUi);
  else if(!details)text(lib.sources.size()+" packs",left+235,baseline,13,DIM,false,160);
  long queued=part.items().stream().map(this::texture).filter(MixDraft.picks::containsKey).distinct().count();
  long used=part.items().stream().map(this::texture).filter(this::changed).count();
  text(queued>0?queued+" pending":used+" / "+part.items().size()+" changed",right-151,baseline,13,ac,true,147);
 }
 private void library(){
  box(12,9,936,53,28,CARD);
  box(18,68,924,1,0,LINE);
  text(motionOnly?"Animations":"Textures",24,47,23,TEXT,true,160);
  int searchWidth=filter.isEmpty()?355:286;
  hit(186,17,searchWidth,42,this::search);box(186,17,searchWidth,42,14,CARD);rim(186,17,searchWidth,42,14,focus==4?ac:LINE);symbol(199,26,13,DIM);
  text(focus==4?filter+"|":filter.isEmpty()?"Search "+(restrict==null?"textures     Ctrl+K":restrict.title()):filter,232,44,16,focus==4?TEXT:DIM,false,searchWidth-54);
  if(!filter.isEmpty())quiet("",6,482,17,48,false,()->{details=false;filter="";results(true);});
  if(restrict==null)button("Sources",557,17,123,42,false,()->go(4));
  else if(motionOnly)button("Whole pack",557,17,123,42,false,()->browseMode(0,restrict));
  else button("All packs",557,17,123,42,false,()->browseMode(0,null));
  if(!MixDraft.picks.isEmpty()){
   button(saveLabel(),688,17,166,42,true,this::saveMix);
   button("Back",862,17,77,42,false,()->nav(0));
  }else{
   if(!details&&(category==3||category==6)&&restrict==null)button("Pack set",693,17,126,42,false,()->weaponPacks(category==3?0:1));
   button("Done",837,17,102,42,false,()->nav(0));
  }
  if(details)button("Grid",21,554,74,36,false,()->{details=false;sourceList=false;});
  int shift=sidebarSlide.pos(),left=rail(),right=details?684:934;
  if(details)box(692,85,1,451,0,LINE);
  var originalClip=g.getClip();g.clipRect(10,78,165,460);
  box(12-shift,80,151,455,22,CARD);rim(12-shift,80,151,455,22,LINE);
  int rows=sidebarRows();
  modes.limit(rows*32-322);
  for(int i=-3;i<rows;i++){
   if(i==0){
    boolean over=shift<45&&hit(14-shift,176,145,30,()->{groupList=!uiList&&!groupList;uiList=false;modes.reset();refresh=true;});
    text(uiList||groupList?"Game modes  ›":"Creative tabs  ›",22-shift,196,13,over?TEXT:ac,true,129);
    viewport(211,533);
   }
   int j=i<0?(i==-3?1:i==-2?0:2):uiList?UiAssets.FIRST+i:groupList?100+i:i+3;
   int y=i<0?81+(i+3)*30:211+i*32-modes.pos();
   if(i>=0&&(y>=533||y+30<=211))continue;
   int h=i<0?28:30;
   boolean active=j==category||j==1&&category>=100||j==0&&UiAssets.group(category);
   boolean hover=shift<45&&hit(Math.max(10,14-shift),y,159-shift-Math.max(10,14-shift),h,()->switchMode(j));
   if(active||hover)box(14-shift,y,145,h,9,active?tint(BG,ac,.17f):CARD);
   text(sectionName(j),21-shift,y+h/2+5,j>=100?12:13,active?ac:TEXT,active,103);
   int count=0;for(var section:sections)if(section.id()==j||j==1&&section.id()>=100||j==0&&UiAssets.group(section.id()))count+=section.items().size();
   if(filter.isBlank())text(""+count,127-shift,y+h/2+5,11,active?ac:DIM,false,31);
  }
  endViewport(modes,shift>130?-10:162-shift);box(23-shift,173,123,1,0,LINE);g.setClip(originalClip);
  if(shift>130)box(15,283,4,50,4,ac);
  String tip=null;
  var current=sectionAt(cards.pos());
  if(current!=null)heading(current,left,right,104);
  visibleCards.clear();
  viewport(117,537);
  for(var part:sections){
   int base=117+part.top()-cards.pos();
   if(base-42>=537)break;
   if(base+part.height()<=117)continue;
   if(part!=current&&base>=149){
    box(left,base-40,right-left-6,1,0,LINE);
    heading(part,left,right,base-13);
   }
   for(int i=Math.max(0,(117-base)/124)*5;i<part.items().size();i++){
    int col=i%5,a=left+col*(right-left)/5,tw=left+(col+1)*(right-left)/5-a-6,b=base+i/5*124;
    if(b>=537)break;
    String token=part.items().get(i),k=texture(token);boolean on=details&&token.equals(selectedCard);
    var entry=creative.entries.get(token);
    String title=entry==null?Catalog.title(k):entry.name();
    visibleCards.add(new Card(a,b,tw,token));
    boolean hov=hit(a,b,tw,117,()->{details=true;cards.to=cards.at;pickCard(token);openSources();});
   int num=packCounts.computeIfAbsent(k,id->{int n=0;for(var pack:lib.sources)if(Variants.has(pack,id))n++;return n;});
   boolean applied=changed(k);
   String label=restrict!=null?restrict.title():applied?lib.labels.getProperty(k,"Saved art"):"Active packs";
   if(on&&viewing!=null&&sources.get(sourceIndex).mode()!=2)label=sources.get(sourceIndex).label();
   var queued=MixDraft.picks.get(k);
   if(queued!=null)label=queued.label();
   if(hov)tip=title+"   ·   "+label+"   ·   "+num+" packs";
   box(a,b,tw,117,10,on?tint(BG,ac,.13f):hov?LINE:tint(BG,TEXT,.055f));
   rim(a,b,tw,117,10,on||hov?ac:queued!=null?tint(BG,ac,.38f):LINE);
   if(on||queued!=null)box(a+11,b,tw-22,3,2,ac);
   var image=thumb(k);
   if(UiAssets.gui(k))fit(image,a+9,b+12,tw-18,59);
   else {
    var mesh=model(entry,k,image,null);
    spin.add(mesh,k,image,mesh==null&&k.startsWith(Catalog.BLOCK)?caps(k,image):null,a+tw/2-35,b+6,70,117,537);
   }
   if(queued!=null){
    box(a+5,b+6,15,15,15,ac);stroke(1.7f,contrast(ac));
    path(a+8,b+13,a+11,b+16,a+17,b+10);
   }
   if(num>0&&hov)text(""+num,a+tw-22,b+16,11,DIM,false,21);
   String shortTitle=title;
   if(details&&tw<120&&k.startsWith(Library.ITEM)&&(part.id()>=3&&part.id()<=6||part.id()==18)){
    String suffix=" "+(part.id()==18?filter.strip():sectionName(part.id())).toLowerCase(Locale.ROOT);
    if(title.toLowerCase(Locale.ROOT).endsWith(suffix))shortTitle=title.substring(0,title.length()-suffix.length());
   }
   text(shortTitle,a+7,b+91,details?12:13,TEXT,true,tw-13);
   text(label,a+7,b+108,details?11:12,queued!=null||applied||restrict!=null?ac:DIM,false,tw-13);
  }
  }
  endViewport(cards,details?685:936);
  if(matches.isEmpty())text("No matching textures",331,269,19,DIM,true,320);
  if(sourceList&&details&&!matches.isEmpty())sourceDrawer();
  else if(details&&!matches.isEmpty()){
   var entry=creative.entries.get(selectedCard);
   text(entry==null?Catalog.title(target):entry.name(),709,109,17,TEXT,true,167);
   if(entry!=null&&!status.startsWith("Error:")){
    var parts=entry.parts().stream().filter(this::eligible).toList();
    String caption=Catalog.title(target);
    if(parts.size()>1){
     int pos=parts.indexOf(target);
     button((pos+1)+"/"+parts.size()+"  "+caption+"  ›",112,554,206,36,false,()->choose(parts.get((pos+1)%parts.size())));
    }else text(caption,113,577,14,ac,true,198);
    int shared=creative.shared.getOrDefault(target,Set.of()).size();
    if(shared>1)text("Shared by "+shared+" items",329,577,13,DIM,false,174);
   }
   previewImage();
   if(viewing!=null){
    var im=showingDraw?viewing.image():clip==null?viewing.image():clip.frame(clip.tile());
    text(im.getWidth()+" × "+im.getHeight()+(clip!=null?"   •   "+clip.count+(showingDraw?" stages":" frames"):" px"),710,326,14,DIM,false,183);
   }
   var sel=sources.get(sourceIndex);
   if(sel.pack()!=null)heart(898,309,sel.pack());
   boolean multi=stages!=null&&sel.mode()!=2&&!Flames.is(target);
   boolean queued=MixDraft.picks.containsKey(target);
   text((queued?"PENDING  ":"SOURCE  ")+(sourceIndex+1)+" / "+sources.size(),710,348,12,ac,true,187);
   button("‹",709,355,36,39,false,()->source(-1));
   button("›",901,355,36,39,false,()->source(1));
   boolean overSource=hit(751,355,144,39,this::openSources);
   box(751,355,144,39,12,overSource?tint(BG,ac,.17f):BTN);
   text(sel.label(),759,380,13,TEXT,true,111);
   stroke(1.6f,ac);path(875,372,880,377,885,372);
   if(viewing!=null){
    action(showingDraw?"Edit stage":clip==null?"Edit pixels":"Edit frame",3,709,403,228,42,false,this::editSelection);
    if(multi)button(applyGroup?(Faces.supports(target)?"All faces":"All stages"):"Base only",709,453,112,40,applyGroup,()->{applyGroup=!applyGroup;queueChoice();});
    int a=multi?827:709,w=multi?110:228;
    if(queued)button("Undo pick",a,453,w,40,false,()->undoChoice(target));
    else if(Variants.saved(lib,target))button(changed(target)?"Disable":"Enable",a,453,w,40,false,()->toggleOverride(target));
    else if(sel.pack()!=null)button("Add to mix",a,453,w,40,false,this::queueChoice);
    else if(!multi)text("Switch sources to queue a pick",711,478,13,DIM,false,227);
   }
   animationButton();
   if(overSource)tip=sel.label()+"   ·   Click to choose a pack";
  }
  box(17,547,925,1,0,LINE);
  if(!details&&!MixDraft.picks.isEmpty()){
   button(undoUntil>System.currentTimeMillis()?"Confirm clear":"Clear picks",798,554,140,36,false,this::undoAll);
   if(tip==null&&status.isEmpty())tip="Checked cards are pending   ·   Right-click to undo";
  }
  if(!details&&tip==null&&status.isEmpty())tip=autoHide?"Hover the left edge for modes   ·   Scroll to browse":"Scroll to browse   ·   Click a section to jump   ·   Right-click to disable";
  if(details&&sourceList)text("Click a source or drag it onto the preview to queue it.",113,577,14,DIM,false,740);
  else if(details&&status.startsWith("Error:"))text(status,details?110:25,577,13,TEXT,false,390);
  else if(details&&creative.entries.containsKey(selectedCard)){
   if(clip==null)text(tip==null?status:tip,512,577,13,DIM,false,416);
  }else text(tip==null?status:tip,details?110:25,578,15,tip==null?DIM:ac,false,!details?(MixDraft.picks.isEmpty()?897:754):clip==null?815:385);
  if(details&&!sourceList&&!matches.isEmpty())controlsForAnimation();
 }


 private String artKey=Library.ITEM+"diamond_sword.png";
 private byte[] artMeta;
 private int nativeWidth,nativeHeight;
 private BufferedImage baseline;
 private void resetDrawing(){
  if(!discard){discard=true;status="Click Discard again to lose unsaved changes.";return;}
  restoreStep(original);dirty=false;discard=false;undo.clear();redo.clear();fitView();status="Unsaved changes discarded.";
 }
 private byte[] metadata(){
  if(still&&editingClip!=null){
   var root=com.google.gson.JsonParser.parseString(new String(artMeta,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
   root.remove("animation");
   return root.size()==0?null:root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
  }
  if(editingClip!=null||artMeta==null||canvas.getWidth()==nativeWidth)return artMeta;
  var root=com.google.gson.JsonParser.parseString(new String(artMeta,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
  if(root.has("animation")){
   var anim=root.getAsJsonObject("animation");
   for(String axis:new String[]{"width","height"})if(anim.has(axis)){
    int original=axis.equals("width")?nativeWidth:nativeHeight,current=axis.equals("width")?canvas.getWidth():canvas.getHeight();
    int size=anim.get(axis).getAsInt();
    if((long)size*current%original!=0)throw new IllegalArgumentException("Choose a size that preserves whole animation frames.");
    anim.addProperty(axis,(int)((long)size*current/original));
   }
  }
  return root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
 }
 private final Deque<Step> redo=new ArrayDeque<>();
 private double zoom=1,panX,panY;
 private boolean panning;
 private int lastX,lastY;
 private static final int[] SIZES={16,32,64,128,256};
 // Keep unsaved work per texture for this Minecraft session, separate from the pack queue.
 private record Drawing(Step current,Step original,int width,int height,List<Step> undo,List<Step> redo){}
 private static final LinkedHashMap<String,Drawing> drafts=new LinkedHashMap<>();
 private void parkDrawing(){
  if(!dirty)return;
  if(sides!=null)sides[face]=canvas;
  drafts.putLast(artKey,new Drawing(state(),original,nativeWidth,nativeHeight,List.copyOf(undo),List.copyOf(redo)));
  dirty=false;
 }
 private void enterStudio(){
  studioOptions=null;resetUntil=0;page=1;edit=true;selected=-1;focus=0;refresh=true;
  editRequested=discard=painting=panning=picking=pickingFace=turning=studioModel=flatTransform=false;
  gesture=null;tool=0;freehand=false;confirmFlatten=0;slider=0;resetModel();
  if(clip!=null&&clip.playing)clip.toggle();
 }
 private void resumeDrawing(String key){
  var drawing=drafts.remove(key);
  if(drawing==null)return;
  parkDrawing();enterStudio();
  artKey=key;nativeWidth=drawing.width();nativeHeight=drawing.height();
  original=drawing.original();baseline=original.image();
  undo.clear();undo.addAll(drawing.undo());redo.clear();redo.addAll(drawing.redo());
  restoreStep(drawing.current());dirty=true;
  status="Resumed "+Catalog.title(key)+"   ·   Unsaved draft";
 }
 private void editSelection(){
  var choice=sources.get(sourceIndex);
  boolean stage=showingDraw&&clip!=null;
  int index=stage?clip.tile():0;
  String key=stage?poses[index]:Variants.available(target,choice,lib);
  if(dirty&&key.equals(artKey)){
   enterStudio();status="Unsaved draft   ·   Discard to load a different source.";return;
  }
  if(drafts.containsKey(key)){resumeDrawing(key);return;}
  parkDrawing();
  openArt(key,stage?stages[index]:viewing);
  if(!stage)setSides(edgeArt()?viewingFaces:cubeArt()?(viewingFaces!=null?viewingFaces:initialFaces(choice)):null);
  if(!drafts.isEmpty())status="Other drafts stay here until you quit Minecraft.";
 }
 private void openArt(String key,Catalog.ImageData data){
  enterStudio();
  frameEdits.clear();playback=null;confirmFlatten=0;still=false;
  editingClip=Timeline.parse(data.image(),data.meta());
  editTile=editingClip==null?0:(data==viewing&&clip!=null?clip.tile():editingClip.tile());
  artKey=key;artMeta=data.meta();baseline=editingClip==null?data.image():editingClip.frame(editTile);canvas=cloneImage(baseline);
  nativeWidth=canvas.getWidth();nativeHeight=canvas.getHeight();
  dirty=false;undo.clear();redo.clear();fitView();setSides(null);
  status=editingClip!=null?"Paused for painting   ·   Switch frames below the color tools.":"Left paint  ·  Right erase  ·  Middle sample  ·  Scroll zoom";
 }
 private void setSides(BufferedImage[] loaded){
  sides=loaded==null?null:loaded.clone();face=0;faceCopy=false;flatTransform=false;
  if(sides!=null)canvas=sides[0];original=state();
 }
 private void load(){
  String k=Library.ITEM+Library.key(mat,type);
  try{
   var pack=lib.get(type==0?0:1);
   var option=Catalog.options(lib,k).get(0);
   if(option.mode()!=2||!lib.art||lib.off.contains(k)){
    option=pack!=null&&pack.all.containsKey(k)?new Catalog.Choice(pack.title(),pack,3):new Catalog.Choice("Active",null,1);
   }
   openArt(k,Catalog.image(k,option,lib));if(option.mode()==2)setSides(Faces.load(lib,k));
  }catch(Exception e){canvas=new BufferedImage(16,16,2);baseline=cloneImage(canvas);nativeWidth=nativeHeight=16;artKey=k;artMeta=null;setSides(null);error(e);}
 }
 private BufferedImage cloneImage(BufferedImage original){
  int w=original.getWidth(),h=original.getHeight();BufferedImage copy=new BufferedImage(w,h,2);
  copy.setRGB(0,0,w,h,original.getRGB(0,0,w,h,null,0,w),0,w);return copy;
 }
 private int tool,mirror,face;private static int brush=1;private int edgeBrush=1;
 private static boolean grid=true,round;private boolean faceCopy,flatTransform;
 private BufferedImage[] sides,baseSides;
 private record Step(BufferedImage image,BufferedImage[] sides,int face,int tile,Map<Integer,BufferedImage> edits,boolean still,Timeline timeline,byte[] meta,int width,int height){}
 private Step state(){return new Step(canvas,sides==null?null:sides.clone(),face,editTile,Map.copyOf(frameEdits),still,editingClip,artMeta,nativeWidth,nativeHeight);}
 private void restoreStep(Step s){playback=null;nativeWidth=s.width();nativeHeight=s.height();editingClip=s.timeline();artMeta=s.meta();editTile=s.tile();frameEdits.clear();frameEdits.putAll(s.edits());still=s.still();canvas=s.image();sides=s.sides()==null?null:s.sides().clone();face=s.face();faceCopy=false;fitView();}
 private Step original;
 private void snapshot(){
  playback=null;
  int pixels=editingClip==null?canvas.getWidth()*canvas.getHeight():editingClip.sheet.getWidth()*editingClip.sheet.getHeight();
  int limit=Math.clamp(8388608/pixels,1,32);
  while(undo.size()>=limit)undo.removeLast();
  if(sides!=null)sides[face]=canvas;
  undo.push(state());redo.clear();canvas=cloneImage(canvas);if(editingClip!=null)frameEdits.put(editTile,canvas);dirty=true;discard=false;
  if(sides!=null)sides[face]=canvas;
 }
 private void history(boolean forward){
  var from=forward?redo:undo;var to=forward?undo:redo;
  if(from.isEmpty())return;
  if(sides!=null)sides[face]=canvas;to.push(state());restoreStep(from.pop());dirty=true;discard=false;refresh=true;
 }
 private int faceStartX,faceStartY;
 private boolean pickingFace;
 private BufferedImage[] initialFaces(Catalog.Choice choice){
  if(!cubeArt())return null;
  BufferedImage[] images=new BufferedImage[6];Arrays.fill(images,canvas);
  if(Faces.columns.containsKey(Faces.name(artKey))){
   String top=artKey.substring(0,artKey.length()-4)+"_top.png";
   try{
    if(choice.mode()==3&&!choice.pack().all.containsKey(top)||choice.mode()==2&&!lib.saved.contains(top))
     choice=new Catalog.Choice("",null,1);
    var end=Catalog.image(top,choice,lib).image();
    int n=canvas.getWidth();
    var cap=new BufferedImage(n,n,2);var pen=cap.createGraphics();
    pen.drawImage(end,0,0,n,n,null);pen.dispose();images[4]=images[5]=cap;
   }catch(IOException e){status="End texture missing. Using the side as a starting point.";}
  }
  return images;
 }
 private boolean edgeArt(){
  return canvas!=null&&Edges.supports(artKey)&&editingClip==null&&canvas.getWidth()==canvas.getHeight()&&canvas.getWidth()<=256;
 }
 private boolean onEdge(){return face==1&&sides!=null&&sides.length==2;}
 private void layer(int id){
  if(sides==null)sides=new BufferedImage[]{canvas,new BufferedImage(canvas.getWidth(),canvas.getHeight(),2)};
  if(id==1){tool=0;}
  face=id;canvas=sides[id];studioModel=false;refresh=true;
  status=id==1?"Paint the bright outline   ·   Erase to inherit the sprite color":"Sprite   ·   Edge colors follow the outline.";
 }
 private boolean cubeArt(){return canvas!=null&&Faces.supports(artKey)&&canvas.getHeight()==canvas.getWidth()&&canvas.getWidth()<=1024&&editingClip==null;}
 private void changeFace(int id){
  if(!cubeArt())return;
  if(sides==null){sides=new BufferedImage[6];Arrays.fill(sides,canvas);}
  sides[face]=canvas;
  status="";if(faceCopy&&face!=id){snapshot();sides[id]=canvas;status="Copied "+Faces.LABEL[face]+" to "+Faces.LABEL[id]+".";}
  faceCopy=false;face=id;canvas=sides[id];fitView();
  studioModel=false;flatTransform=false;refresh=true;
  if(!status.startsWith("Copied "))status="Painting "+Faces.LABEL[id]+"   ·   Click a face in 3D to switch sides.";
  burst=System.nanoTime();burstX=mx;burstY=my;
 }
 private void transform(int op){
  snapshot();int w=canvas.getWidth(),h=canvas.getHeight();
  var prev=undo.peek().image();
  boolean together=sides!=null&&sides.length==2&&face==0;
  if(together)sides[1]=cloneImage(sides[1]);
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){
   int u=x,v=y;
   if(op==0||op==2&&x>=w/2||op==3&&x<w/2)u=w-1-x;
   if(op==1||op==4&&y>=h/2||op==5&&y<h/2)v=h-1-y;
   if(op==6&&w==h){u=y;v=h-1-x;}
   canvas.setRGB(x,y,prev.getRGB(u,v));
   if(together)sides[1].setRGB(x,y,undo.peek().sides()[1].getRGB(u,v));
  }
  status="Transform applied. Undo reverses it.";
 }
 private void studioButton(String label,int a,int b,int w,int h,boolean active,Runnable fn){
  boolean hovered=hit(a,b,w,h,fn),save=active&&(label.startsWith("Save")||label.equals("Browse packs"));
  boolean disabled=page==1&&(label.equals("Undo")&&undo.isEmpty()||label.equals("Redo")&&redo.isEmpty());
  int base=save?ac:active?tint(BG,ac,.24f):BTN;
  if(hovered&&!disabled)base=tint(base,save?contrast(base):ac,.11f);
  box(a,b,w,h,h,base);
  if(hovered&&!disabled||active&&!save)rim(a,b,w,h,h,tint(base,ac,hovered?.76f:.42f));
  int fg=save?contrast(base):disabled?tint(BG,TEXT,.39f):active?tint(ac,TEXT,.33f):TEXT;
  int size=save?(label.length()>13?14:16):w<90?13:14;
  g.setFont(new Font("Segoe UI",Font.BOLD,size));
  boolean check=save&&label.equals("Save & apply");
  int start=a+Math.max(4,(w-g.getFontMetrics().stringWidth(label)-(check?28:0))/2);
  if(check){symbol(start,b+h/2-12,7,fg);start+=28;}
  text(label,start,b+h/2+size/3,size,fg,true,a+w-start-3);
 }
 private void caption(String title,int x,int y){text(title,x,y,12,DIM,true,200);}
 private void studio(){
  DIM=tint(BG,TEXT,.64f);LINE=tint(BG,TEXT,.115f);
  box(5,70,199,466,26,CARD);rim(5,70,199,466,26,LINE);
  box(650,70,306,466,26,CARD);rim(650,70,306,466,26,LINE);
  box(215,70,424,466,26,tint(BG,TEXT,.024f));rim(215,70,424,466,26,LINE);
  box(12,542,936,54,24,CARD);
  text("Pixel studio",17,43,24,TEXT,true,155);
  text("/   "+Catalog.title(artKey),176,42,16,DIM,false,140);
  boolean confirm=resetUntil>System.currentTimeMillis();
  boolean hoverReset=hit(325,17,152,36,this::resetApplied);
  int warn=contrast(BG)==0xff09090c?0xffa43d12:0xffffb480;
  box(325,17,152,36,36,confirm?warn:tint(BG,warn,hoverReset?.24f:.12f));
  rim(325,17,152,36,36,warn);
  symbol(335,23,8,confirm?BG:warn);
  centered(confirm?"Confirm reset":"Reset texture",412,40,14,confirm?BG:warn,true);
  button("Paint",487,17,75,36,!studioModel,()->setModel(false));
  button("3D",566,17,60,36,studioModel,()->setModel(true));
  if(editingClip!=null)button(still?"Restore":"Still",630,17,91,36,still,this::toggleStill);
  else if((artKey.startsWith(Library.ITEM)||artKey.startsWith(Catalog.BLOCK))&&canvas.getWidth()==canvas.getHeight())
   button("Animate",630,17,91,36,false,()->editStrip(1,0));
  button("Textures",727,17,110,36,false,this::browse);
  button("Back",845,17,91,36,false,this::close);
  toolShelf();
  caption(studioModel?"3D PREVIEW":onEdge()?"SIDE PIXELS":cubeArt()?"FACE   /   "+Faces.LABEL[face].toUpperCase(Locale.ROOT):"CANVAS",239,95);
  String info=canvas.getWidth()+" × "+canvas.getHeight()+" px";
  g.setFont(new Font("Segoe UI",Font.PLAIN,13));
  text(info,623-g.getFontMetrics().stringWidth(info),95,13,DIM,false,152);
  editor();
  box(21,566,8,8,8,dirty?ac:DIM);
  String note=status.isBlank()?(dirty?"Unsaved changes":"Left paint   ·   Right erase   ·   Middle sample"):status;
  text(note,41,575,14,status.startsWith("Error")?0xffff878d:DIM,false,drafts.isEmpty()?(dirty?465:580):300);
  if(!drafts.isEmpty())button("Next draft ("+drafts.size()+")",350,551,158,39,false,()->resumeDrawing(drafts.firstEntry().getKey()));
  if(dirty)button(discard?"Confirm":"Discard",652,551,102,39,discard,this::resetDrawing);
  button("Save & apply",763,551,173,39,true,this::saveArt);
 }
 private void setModel(boolean show){
  studioModel=show;picking=false;resetModel();
  status=show?(cubeArt()?"Click a face to paint   ·   Drag to rotate   ·   Scroll to zoom":"Drag to rotate   ·   Scroll to zoom   ·   Right-click to reset"):onEdge()?"Paint the bright outline   ·   Erase to restore":"Left paint   ·   Right erase   ·   Middle sample";
 }
 private boolean freehand;
 private PaintStroke gesture;
 private double cursorX,cursorY;
 private boolean smoothInk(){return freehand&&!onEdge();}
 private boolean expandInk(){
  return editingClip==null&&canvas.getWidth()==canvas.getHeight()&&canvas.getWidth()<256
   &&(artKey.startsWith(Catalog.BLOCK)||artKey.startsWith(Library.ITEM));
 }
 private void drawingMode(boolean smoothMode){
  if(onEdge()&&smoothMode)layer(0);
  freehand=smoothMode;studioModel=false;picking=false;
  status=freehand?(expandInk()?"Grid off   ·   First stroke expands this texture to 256 × 256.":"Grid off   ·   Smooth strokes at the current resolution."):"Pixel brush   ·   Toggle Grid beside the brush.";
 }
 private final Glide studioScroll=new Glide();
 private List<Catalog.Choice> studioOptions;
 private String studioKey="";
 private void studioSources(){
  if(!artKey.equals(studioKey)||studioOptions==null){
   studioOptions=Catalog.options(lib,artKey).stream().filter(c->switch(c.mode()){
    case 2 -> lib.saved.contains(artKey);
    case 3 -> c.pack().all.containsKey(artKey);
    default -> true;
   }).toList();studioKey=artKey;studioScroll.reset();
  }
  caption("DRAG ONTO MODEL",16,98);
  studioScroll.limit(studioOptions.size()*48-192);
  viewport(108,300);
  for(int i=studioScroll.pos()/48;i<studioOptions.size();i++){
   int b=108+48*i-studioScroll.pos(),index=i;if(b>=300)break;
   var choice=studioOptions.get(i);
   var key=artKey;
   var icon=sample(key,choice);
   boolean hot=hit(15,b,175,44,()->arm(4,index,choice.label(),icon,()->importSource(key,choice)));
   box(15,b,175,44,15,hot?tint(BTN,ac,.14f):BTN);
   fit(icon,20,b+6,32,32);text(choice.label(),58,b+27,13,TEXT,true,127);
  }
  endViewport(studioScroll,194);
 }
 private void importSource(String key,Catalog.Choice choice){
  try{
   if(!key.equals(artKey))throw new IOException("Choose the matching texture part first.");
   var data=Catalog.image(key,choice,lib);
   var loaded=choice.mode()==2?Faces.load(lib,key):null;
   snapshot();frameEdits.clear();artMeta=data.meta();editingClip=Timeline.parse(data.image(),artMeta);
   editTile=editingClip==null?0:editingClip.tile();still=false;flatTransform=false;
   canvas=cloneImage(editingClip==null?data.image():editingClip.frame(editTile));
   nativeWidth=canvas.getWidth();nativeHeight=canvas.getHeight();
   face=0;faceCopy=false;sides=loaded!=null?loaded:initialFaces(choice);
   if(sides!=null)canvas=sides[0];
   fitView();status=choice.label()+"   ·   Undo or Save & apply";
  }catch(Exception e){error(e);}
 }
 private void toolShelf(){
  if(studioModel)studioSources();else{
  button("Pixels",16,78,85,30,!smoothInk(),()->drawingMode(false));
  button("Freehand",106,78,85,30,smoothInk(),()->drawingMode(true));
  for(int i=0;i<3;i++){int j=i;button(new String[]{"Pen","Fill","Erase"}[i],16+i*60,114,55,31,i==tool&&!picking,()->{picking=false;tool=j;studioModel=false;});}
  if(!smoothInk()){
   button(round?"Round":"Square",16,152,85,31,round,()->{round=!round;saveSettings();});
   button("Grid",106,152,85,31,grid,()->{grid=!grid;saveSettings();});
  }
  caption("SYMMETRY",16,215);
  for(int i=0;i<2;i++){
   int bit=1<<i;button(i==0?"Left/right":"Up/down",16+90*i,228,85,35,(mirror&bit)!=0,()->mirror^=bit);
  }
  button("Flip X",16,270,85,34,false,()->transform(0));
  button("Flip Y",106,270,85,34,false,()->transform(1));
  }
  boolean can=cubeArt();
  caption(can||edgeArt()?"LAYER":"COPY HALF",16,338);
  if(edgeArt()){
   button("Sprite",16,346,85,34,face==0,()->layer(0));
   button("Edges",106,346,85,34,onEdge(),()->layer(1));
   if(onEdge()){
    box(16,389,57,55,12,BG);
    new ModelView(g,16,389,57,55,.85,.39,1.1,false).renderTexture(artKey,canvas,sides);
    text("Side pixels",84,410,14,TEXT,true,108);
    text("Live preview",84,430,13,DIM,false,110);
    hit(16,389,175,55,()->setModel(true));
    button("Color all edges",16,451,175,34,false,()->{
     snapshot();
     for(int y=0;y<canvas.getHeight();y++)for(int x=0;x<canvas.getWidth();x++)
      if(Edges.exposed(sides[0],x,y))canvas.setRGB(x,y,(opacity<<24)|(ink&0xffffff));
    });
    button("Reset edges",16,493,175,34,false,this::clearLayer);
    return;
   }
  }
  if(can){
   button("Faces",16,346,85,34,!flatTransform,()->flatTransform=false);
   button("Halves",106,346,85,34,flatTransform,()->{flatTransform=true;faceCopy=false;});
  }

  if(can&&!flatTransform){
   for(int i=0;i<6;i++){
    int j=i,a=16+90*(i%2),b=386+29*(i/2);
    boolean hover=hit(a,b,85,26,()->changeFace(j));
    box(a,b,85,26,10,i==face?tint(BG,ac,.24f):hover?LINE:BTN);
    rim(a,b,85,26,10,i==face||hover?ac:LINE);
    fit(sides==null?canvas:sides[i],a+5,b+4,18,18);
    text(Faces.LABEL[i],a+29,b+18,13,i==face?ac:TEXT,true,49);
   }
   button(faceCopy?"Choose face":"Copy face to…",16,474,175,26,faceCopy,()->{faceCopy=!faceCopy;status=faceCopy?"Choose a face to receive this drawing.":"";});
   if(sides!=null)button("Copy to all faces",16,505,175,26,false,()->{snapshot();Arrays.fill(sides,canvas);faceCopy=false;status="Copied to all six faces.";});
  }else{
   for(int i=0;i<4;i++){int j=i;button(new String[]{"Left → right","Right → left","Top → bottom","Bottom → top"}[i],16,(can||edgeArt()?386:348)+i*(can||edgeArt()?29:37),175,can||edgeArt()?26:32,false,()->transform(2+j));}
   if(canvas!=null&&canvas.getWidth()==canvas.getHeight())button("Rotate 90°",16,503,175,28,false,()->transform(6));
  }
 }
 private void point(int u,int v,int color,boolean fill){
  int w=canvas.getWidth(),h=canvas.getHeight();
  if(u<0||v<0||u>=w||v>=h)return;
  for(int n=0;n<4;n++){
   if((mirror&n)!=n)continue;
   int x=(n&1)!=0?w-1-u:u,y=(n&2)!=0?h-1-v:v;
   if(onEdge()&&!Edges.exposed(sides[0],x,y))continue;
   if(fill)flood(x,y,color);else canvas.setRGB(x,y,color);
  }
 }
 private void flood(int x,int y,int color){
  int w=canvas.getWidth(),h=canvas.getHeight(),old=canvas.getRGB(x,y);
  int visible=onEdge()?Edges.color(sides,x,y):old;
  if(old==color)return;
  int[] queue=new int[w*h];int head=0,end=1;queue[0]=y*w+x;canvas.setRGB(x,y,color);
  while(head<end){
   int v=queue[head++],a=v%w,b=v/w;
   for(int i=0;i<4;i++){
    int u=a+(i==0?-1:i==1?1:0),j=b+(i==2?-1:i==3?1:0);
    if(u<0||j<0||u>=w||j>=h||canvas.getRGB(u,j)!=old)continue;
    if(onEdge()&&(!Edges.exposed(sides[0],u,j)||Edges.color(sides,u,j)!=visible))continue;
    canvas.setRGB(u,j,color);queue[end++]=j*w+u;
   }
  }
 }


 private void fitView(){zoom=1;panX=panY=0;}
 private double scale(){return 384.*zoom/Math.max(canvas.getWidth(),canvas.getHeight());}
 private double originX(){return 431+panX-canvas.getWidth()*scale()/2;}
 private double originY(){return 299+panY-canvas.getHeight()*scale()/2;}
 private int px(int a){return (int)Math.floor((a-originX())/scale());}
 private int py(int a){return (int)Math.floor((a-originY())/scale());}
 private void clampView(){
  double vx=Math.max(0,canvas.getWidth()*scale()/2-192),vy=Math.max(0,canvas.getHeight()*scale()/2-192);
  panX=Math.clamp(panX,-vx,vx);panY=Math.clamp(panY,-vy,vy);
 }
 private void zoomAt(double factor){
  double next=Math.clamp(zoom*factor,1.,Math.max(4.,Math.max(canvas.getWidth(),canvas.getHeight())/10.));
  panX=mx-431-(mx-431-panX)*next/zoom;panY=my-299-(my-299-panY)*next/zoom;
  zoom=next;clampView();refresh=true;
 }
 private boolean over(int a,int b){return !studioModel&&canvas!=null&&a>=239&&a<623&&b>=107&&b<491&&px(a)>=0&&py(b)>=0&&px(a)<canvas.getWidth()&&py(b)<canvas.getHeight();}
 private double drawX(){return smoothInk()?(cursorX-originX())/scale():px(mx)+.5;}
 private double drawY(){return smoothInk()?(cursorY-originY())/scale():py(my)+.5;}
 private void moveGesture(){
  gesture.move(Math.clamp(drawX(),0.,canvas.getWidth()),Math.clamp(drawY(),0.,canvas.getHeight()));
  gesture.paint(canvas);refresh=true;
 }
 private void stroke(int button){
  int brush=onEdge()?edgeBrush:Menu.brush;
  int i=px(mx),j=py(my);
  int steps=Math.max(1,Math.max(Math.abs(prevX-i),Math.abs(prevY-j)));
  for(int k=1;k<=steps;k++)for(int l=0;l<brush;l++)for(int r=0;r<brush;r++){
   int u=prevX+(i-prevX)*k/steps+l-brush/2,v=prevY+(j-prevY)*k/steps+r-brush/2;
   if(round&&Math.pow(l+.5-brush*.5,2)+Math.pow(r+.5-brush*.5,2)>brush*brush*.25)continue;
   point(u,v,button==1||tool==2?0:(opacity<<24)|(ink&0xffffff),false);
  }
  prevX=i;prevY=j;refresh=true;
 }
 private void resizeArt(int w){
  int h=Math.max(1,(int)Math.round(w*(double)nativeHeight/nativeWidth));
  if(h>4096||(long)w*h>4194304){status="This sheet would be too tall. Choose a smaller width.";return;}
  if(canvas.getWidth()==w&&canvas.getHeight()==h)return;
  snapshot();
  if(sides!=null){
   for(int a=0;a<sides.length;a++){BufferedImage next=new BufferedImage(w,h,2);var pen=next.createGraphics();
    pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    pen.drawImage(sides[a],0,0,w,h,null);pen.dispose();sides[a]=next;}
   canvas=sides[face];fitView();return;
  }
  var resized=new BufferedImage(w,h,2);var gg=resized.createGraphics();
  gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  gg.drawImage(canvas,0,0,w,h,null);gg.dispose();canvas=resized;fitView();
  status="Resized to "+w+" × "+h+" pixels. Undo reverses this.";
 }
 private void checker(int x,int y,int w,int h,int pitch){
  box(x,y,w,h,0,0xff1b1c27);
  for(int i=0;i<w;i+=pitch)for(int j=0;j<h;j+=pitch)if(((i/pitch+j/pitch)&1)==0)
    box(x+i,y+j,Math.min(w-i,pitch),Math.min(h-j,pitch),0,0xff232431);
 }
 private void clearLayer(){
  snapshot();canvas=new BufferedImage(canvas.getWidth(),canvas.getHeight(),2);
  if(sides!=null)sides[face]=canvas;
  if(editingClip!=null)frameEdits.put(editTile,canvas);
 }
 private void editor(){
  BufferedImage shown=playback==null?canvas:playback.current();
  int brush=onEdge()?edgeBrush:Menu.brush;
  if(canvas==null)return;
  int w=canvas.getWidth(),h=canvas.getHeight();
  if(studioModel){
   box(239,107,384,384,18,tint(BG,ac,.04f));
   boolean cube=artKey.startsWith(Catalog.BLOCK);
   if(creative==null)creative=new Creative(client);
   var entry=creative.entries.get(selectedCard);
   var bound=sides!=null||cubeArt()?null:model(entry!=null&&entry.parts().contains(artKey)?entry:null,artKey,shown,null);
   if(bound!=null){
    Arrays.fill(((java.awt.image.DataBufferInt)studioSurface.getRaster().getDataBuffer()).getData(),0);
    bound.model().draw(studioSurface,studioDepth,bound.images(),0,0,384,384,yaw,pitch,modelZoom);
    g.drawImage(studioSurface,239,107,null);
   }else new ModelView(g,239,107,384,384,yaw,pitch,modelZoom,cube).renderTexture(artKey,shown,sides);
   hit(239,107,384,384,()->{pickingFace=cubeArt();faceStartX=mx;faceStartY=my;turning=true;lastX=mx;lastY=my;});
  }else{
  var clip=g.getClip();g.clipRect(239,107,384,384);
  box(239,107,384,384,0,0xff090910);
  int left=(int)Math.round(originX()),top=(int)Math.round(originY());
  int wide=(int)Math.round(w*scale()),high=(int)Math.round(h*scale());
  g.clipRect(left,top,Math.max(1,wide),Math.max(1,high));checker(239,107,384,384,12);
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  g.drawImage(onEdge()?Edges.preview(sides,true):shown,left,top,Math.max(1,wide),Math.max(1,high),null);
  if(!smoothInk()&&grid&&scale()>=10){
   stroke(.6f,0x28ffffff);
   for(int i=Math.max(0,px(239));i<=Math.min(w,px(623)+1);i++){int x=(int)Math.round(originX()+i*scale());g.drawLine(x,107,x,491);}
   for(int i=Math.max(0,py(107));i<=Math.min(h,py(491)+1);i++){int y=(int)Math.round(originY()+i*scale());g.drawLine(239,y,623,y);}
  }
  if(mirror!=0){stroke(1.35f,ac);if((mirror&1)!=0)g.drawLine(left+wide/2,107,left+wide/2,491);if((mirror&2)!=0)g.drawLine(239,top+high/2,623,top+high/2);}
  if(over(mx,my)&&!panning&&!painting&&playback==null&&tool!=1){
   if(smoothInk()){
    int n=Math.max(3,(int)Math.round(brush*(expandInk()?scale()*w/256:scale())));
    rim(mx-n/2,my-n/2,n,n,n,0xffffffff);
   }else{
   int l=(int)(originX()+(px(mx)-brush/2)*scale()),b=(int)(originY()+(py(my)-brush/2)*scale()),n=Math.max(2,(int)Math.round(brush*scale()));
   box(l,b,n,n,round?n:0,(ink&0xffffff)|0x44000000);rim(l,b,n,n,round?n:0,0xffffffff);
   }
  }
  g.setClip(clip);rim(238,106,386,386,4,LINE);
  }
  button("Undo",239,499,90,32,false,()->history(false));
  button("Redo",337,499,90,32,false,()->history(true));
  button("Clear",435,499,90,32,false,this::clearLayer);
  button(studioModel?"Reset view":"Fit "+Math.round(zoom)+"×",533,499,90,32,false,()->{fitView();resetModel();});
  caption("COLOR",665,101);
  wheel(730,179,65,false);
  button(focus==2?"#"+input+"|":String.format("#%06X",ink&0xffffff),665,255,275,34,false,()->{focus=2;input="";status="Type six hex digits, then Enter.";});
  t("Brush",665,321,14,TEXT);text(brush+" px",893,321,14,ac,true,55);bar(665,335,275,(brush-1)/31f,1);
  t("Opacity",665,370,14,TEXT);text(Math.round(opacity*100/255f)+"%",893,370,14,ac,true,55);bar(665,384,275,(opacity-1)/254f,5);
  box(665,406,275,1,0,LINE);
  if(editingClip!=null){
   animationBar();
  }else{
   caption("RESOLUTION",665,435);
   button("Native size",839,413,101,30,false,()->resizeArt(nativeWidth));
   for(int j=0;j<SIZES.length;j++){
    int val=SIZES[j];button(""+val,665+j*56,456,51,34,w==val,()->resizeArt(val));
   }
   text("Original   "+nativeWidth+" × "+nativeHeight+" px",665,517,13,DIM,false,271);
  }
 }
 private long resetUntil;
 private void resetApplied(){
  if(!lib.art||!lib.saved.contains(artKey)||lib.off.contains(artKey)){
   if(!dirty){status="No applied edit to reset.";return;}
   if(resetUntil<=System.currentTimeMillis()){
    resetUntil=System.currentTimeMillis()+4500;status="Reset this draft to its starting texture?";return;
   }
   resetUntil=0;discard=true;resetDrawing();return;
  }
  if(resetUntil<=System.currentTimeMillis()){
   resetUntil=System.currentTimeMillis()+4500;
   status=dirty?"Discard changes and reset?":"Reset to active packs? Saved art stays available.";return;
  }
  resetUntil=0;
  var off=new HashSet<>(lib.off);
  try{
   var base=new Catalog.Choice("Active packs",null,4);
   var data=Catalog.image(artKey,base,lib);
   if(Flames.is(artKey))Variants.all(artKey).forEach(lib::restore);
   else lib.restore(artKey);
   apply();
   if(status.startsWith("Error")){lib.off.clear();lib.off.addAll(off);return;}
   MixDraft.picks.remove(Variants.root(artKey));
   openArt(artKey,data);setSides(initialFaces(base));
   viewing=null;editRequested=false;preview();
   status="Restored "+Catalog.title(artKey)+"   ·   Saved art is still available.";
  }catch(Exception e){lib.off.clear();lib.off.addAll(off);error(e);}
 }
 private void saveArt(){
  try{
   if(playback!=null)playStrip();
   if(sides!=null)sides[face]=canvas;
   BufferedImage exported=saveSheet();
   var savedMeta=metadata();lib.storeArt(artKey,exported,savedMeta,sides);
   if(Flames.is(artKey))lib.restore(Flames.other(artKey));
   lib.labels.setProperty(Variants.root(artKey),"Pixel studio");
   MixDraft.picks.remove(Variants.root(artKey));
   if(editingClip!=null){
    artMeta=savedMeta;editingClip=Timeline.parse(exported,artMeta);frameEdits.clear();playback=null;confirmFlatten=0;still=false;undo.clear();redo.clear();
    if(editingClip==null)editTile=0;
    restrict=null;motionOnly=false;
   }
   studioOptions=null;original=state();baseline=canvas;shapes.clear();cache.clear();dirty=false;discard=false;
   apply();preview();
   if(status.startsWith("Mix applied"))status="Saved "+Catalog.title(artKey)+"   ·   "+canvas.getWidth()+" × "+canvas.getHeight()+" px";
  }catch(Exception e){error(e);}
 }
 private static BufferedImage disk;
 private int wx,wy,wr;
 private boolean themeWheel;private int opacity=255;
 private float vh=0,vs=1,vb=1;
 private void wheel(int x,int y,int radius,boolean theme){
  wx=x;wy=y;wr=radius;themeWheel=theme;
  makeDisk();
  int c=theme?color():ink;
  if(slider!=3&&slider!=4){
   float[] hsv=Color.RGBtoHSB(c>>16&255,c>>8&255,c&255,null);
   if(hsv[2]>0){vh=hsv[0];vs=hsv[1];}vb=hsv[2];
  }
  renderWheel(x,y,radius,theme);
 }
 private void makeDisk(){
  if(disk==null){
   disk=new BufferedImage(384,384,2);
   for(int j=0;j<384;j++)for(int i=0;i<384;i++){
    double dx=i-191.5,dy=j-191.5,d=Math.hypot(dx,dy);
    if(d<=192)disk.setRGB(i,j,Color.HSBtoRGB((float)(Math.atan2(dy,dx)/Math.PI/2),(float)(d/192),1));
   }
  }
 }
 private void renderWheel(int x,int y,int radius,boolean theme){int c=theme?color():ink;
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  g.drawImage(disk,x-radius,y-radius,radius*2,radius*2,null);
  int dx=x+(int)(Math.cos(vh*2*Math.PI)*vs*(radius-2)),dy=y+(int)(Math.sin(vh*2*Math.PI)*vs*(radius-2));
  stroke(3,0xff000000);g.drawOval(dx-5,dy-5,10,10);stroke(1.6f,0xffffffff);g.drawOval(dx-5,dy-5,10,10);
  gradient(x+radius+14,y-radius,18,2*radius,14,Color.HSBtoRGB(vh,vs,1),0xff000000);
  int pos=y+radius-(int)(vb*radius*2);
  box(x+radius+11,pos-2,24,5,4,0xffffffff);rim(x+radius+10,pos-3,26,7,5,0xff17171b);
  if(!theme){
   box(846,114,94,50,14,c);rim(846,114,94,50,14,LINE);hit(846,114,94,50,()->copyHex(ink));
   button(picking?"Cancel":"Pick",846,172,94,32,picking,()->{picking=!picking;studioModel=false;status=picking?"Click a pixel to pick and copy its color.":"";});
   button("Copy hex",846,212,94,32,false,()->copyHex(ink));
  }
  hit(x-radius,y-radius,2*radius,2*radius,()->{slider=3;adjustWheel();});
  hit(x+radius+9,y-radius,28,2*radius,()->{slider=4;adjustWheel();});
 }
 private void adjustWheel(){
  if(slider==3){vh=(float)(Math.atan2(my-wy,mx-wx)/(2*Math.PI));vs=(float)Math.min(1,Math.hypot(mx-wx,my-wy)/wr);if(vb<.01f)vb=1;}
  else vb=Math.clamp(.5f-(my-wy)/(wr*2f),0f,1f);
  int newColor=Color.HSBtoRGB(vh,vs,vb);
  if(themeWheel)setColor(newColor);else ink=newColor;refresh=true;
 }

 private void theme(boolean white){
  surface=white?0xfffaf9f6:0xff0e0e10;
  controls=white?0xffe6e5e3:0xff1b1b20;
  letters=white?0xff1b1b1e:0xfff0efed;
  accent=white?0xff202024:0xffededef;chroma=false;
  saveSettings();refresh=true;
 }
 private void preferences(){
  box(239,101,692,174,18,CARD);rim(239,101,692,174,18,LINE);
  text("Menu colors",258,133,20,TEXT,true,222);
  for(int j=0;j<4;j++){
   int k=j;
   button(new String[]{"Accent","Surface","Buttons","Text"}[j],258+(j%2)*151,149+(j/2)*45,142,38,colorSlot==j,()->{colorSlot=k;status="Drag the wheel or type a six-digit hex color.";});
  }
  symbol(259,241,8,ac);text("Defaults",290,259,15,ac,true,95);
  hit(260,231,124,39,()->{accent=0xffededef;surface=0xff0e0e10;controls=0xff1b1b20;letters=0xfff0efed;chroma=false;saveSettings();});
  wheel(651,189,69,true);
  hit(780,121,125,70,()->copyHex(color()));box(780,121,125,70,12,color());rim(780,121,125,70,12,LINE);
  button(focus==3?"#"+input+"|":String.format("#%06X",color()&0xffffff),777,204,131,45,false,()->{focus=3;input="";status="Type six hex digits, then Enter.";});
  box(239,288,692,113,18,CARD);rim(239,288,692,113,18,LINE);
  text("Render quality",258,323,18,TEXT,true,262);
  for(int i=0;i<3;i++){int j=i;button(QUALITY[i],258+103*i,343,96,39,resolution==i,()->quality(j));}
  text("Layout",593,323,18,TEXT,true,168);
  button("Grid",592,343,153,39,!columns,()->layout(0));
  button("ClickGUI",754,343,155,39,columns,()->layout(1));
  box(239,414,692,119,18,CARD);rim(239,414,692,119,18,LINE);
  t("Chroma wave",258,450,17,TEXT);toggleSwitch(404,429,chroma,()->{chroma=!chroma;saveSettings();});
  t(String.format(Locale.ROOT,"%.2f Hz",speed),480,450,16,DIM);bar(559,440,345,(speed-.05f)/.95f,2);
  box(255,468,654,1,0,LINE);
  t("Menu key",258,507,17,TEXT);
  t("Theme",558,507,16,TEXT);
  boolean white=contrast(BG)==0xff09090c;
  button("Dark",642,480,126,40,!white,()->theme(false));
  button("White",779,480,126,40,white,()->theme(true));
  String name=hot>=290&&hot<=314?"F"+(hot-289):hot>=32&&hot<=126?""+(char)hot:"Key "+hot;
  button(binding?"Press a key":name,368,479,159,42,binding,()->{binding=true;status="Press a letter, number or function key. Esc cancels.";});
 }

 private static boolean columns=false;
 private static int resolution=0,surface=0xff0e0e10,controls=0xff1b1b20,letters=0xfff0efed;
 private static final String[] QUALITY={"1080p","1440p","4K"};
 private static final int[] HEIGHT={1080,1440,2160};
 private static int[] cx={10,330,650},cy={172,172,172};
 private static boolean[] folded=new boolean[3];
 private final int[] order={0,1,2};
 private final int[] recent={1,1,1};
 private int drag=-1,ox,oy,originX,originY,colorSlot;
 private BufferedImage panorama;
 private Library.Source sample;
 private static int tint(int a,int b,float f){
  int c=0xff000000;for(int s=0;s<24;s+=8)c|=Math.round(((a>>>s)&255)*(1-f)+((b>>>s)&255)*f)<<s;return c;
 }
 private void sampleSky(){
  if(lib==null)return;
  var s=lib.get(2);if(sample==s)return;sample=s;panorama=null;
  if(s==null)return;
  String key=s.sky[0]==null?s.sky[1]:s.sky[0];if(key==null)return;
  try(var stream=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(s.read(key)))){
   var reader=ImageIO.getImageReadersByFormatName("png").next();
   try{
    reader.setInput(stream);int dim=reader.getWidth(0)/3;var param=reader.getDefaultReadParam();
    param.setSourceRegion(new Rectangle(dim,dim+dim/6,dim,dim*2/5));
    int skip=Math.max(1,dim/800);param.setSourceSubsampling(skip,skip,0,0);
    panorama=reader.read(0,param);
   }finally{reader.dispose();}
  }catch(Exception ignored){}
 }
 private void setColor(int value){
  switch(colorSlot){
   case 0 -> {accent=value;chroma=false;}
   case 1 -> {surface=value;}
   case 2 -> controls=value;
   case 3 -> letters=value;
  }
 }
 private int color(){return new int[]{accent,surface,controls,letters}[colorSlot];}
 private boolean dashboard(){return columns&&!modeGrid&&page==0&&selected<0&&lib!=null&&pending==null;}
 private void quality(int id){resolution=id;saveSettings();status="";}
 private boolean modeGrid;
 private void layout(int style){
  columns=style==1;modeGrid=false;nav(0);saveSettings();status="";
 }


 private void openList(int k){
  fromWeapons=false;focus=0;selected=k;query="";choicesScroll.reset();status="Search or scroll. Select a pack to use it.";
 }
 private void enable(int k){
  if(lib.get(k)!=null){recent[k]=lib.pick[k];lib.pick[k]=0;}
  else if(lib.choices.get(k).size()>1)lib.pick[k]=Math.min(recent[k],lib.choices.get(k).size()-1);
  else {status="No sky pack found in resourcepacks.";return;}
  chosen(k);
 }
 private void resetMix(){
  if(System.currentTimeMillis()>deadline)taps=0;
  deadline=System.currentTimeMillis()+3500;
  if(++taps==3){packChanged=true;MixDraft.picks.clear();shapes.clear();cache.clear();Arrays.fill(lib.pick,0);lib.art=false;taps=0;preview();status="Apply to reset. Art stays saved.";}else status="Click Reset three times to clear.";
 }
 private void dashboardUi(float phase){
  frame(10,76,940,74,22);
  box(11,77,136,72,21,BG);box(120,77,27,72,0,BG);
  text("Game modes",26,120,18,TEXT,true,135);
  text(status,166,119,15,DIM,false,440);
  quiet(taps>0?"Reset "+taps+"/3":"Reset",8,622,92,124,false,this::resetMix);
  button(MixDraft.picks.isEmpty()?"Apply mix":"Save ("+MixDraft.picks.size()+")",750,90,135,46,true,this::saveMix);
  quiet("",6,891,92,49,false,this::close);
  int base=hits.size();
  for(int k:order){
   int start=hits.size();
   int a=cx[k],b=cy[k],h=folded[k]?57:338;
   int hue=chroma?Color.HSBtoRGB(phase+k*.13f,.48f,1):ac;
   frame(a,b,300,h,11);
   box(a+1,b+54,298,2,0,hue);
   boolean over=mx>=a&&mx<a+300&&my>=b&&my<b+57;
   if(drag==k||over)rim(a,b,300,h,21,tint(BG,hue,.7f));
   text(new String[]{"Workspace","Sky & packs","Appearance"}[k],a+21,b+36,20,TEXT,true,222);
   symbol(a+257,b+17,folded[k]?12:11,over?TEXT:DIM);
   if(!folded[k]){

    if(k==0){
     String[] titles={"Textures","Game modes","Favorites","Pixel studio","Custom skies","Saved textures"};
     Runnable[] actions={this::browse,()->{modeGrid=true;nav(0);},()->go(5),()->nav(1),()->openList(2),()->browseMode(2,null)};
     for(int i=0;i<titles.length;i++){
      int y=b+63+i*44;
      boolean hover=hit(a+7,y,286,42,actions[i]);
      if(hover)box(a+7,y,286,42,5,tint(BG,hue,.16f));
      text(titles[i],a+22,y+27,17,hover?hue:TEXT,false,230);symbol(a+251,y+8,10,hover?hue:DIM);
     }
    }else if(k==1){
     var sky=lib.get(2);
     text("Custom sky",a+19,b+98,18,TEXT,true,193);
     toggleSwitch(a+223,b+78,sky!=null,()->enable(2));
     boolean hover=hit(a+17,b+121,266,196,()->openList(2));
     miniSky(a+17,b+121,266,196);
     gradient(a+17,b+208,266,109,18,0x00060913,0xf1050810);
     rim(a+17,b+121,266,196,18,hover?ac:0x3cffffff);
     text(sky==null?"Choose sky pack":sky.title().replaceFirst(" [0-9]+([.][0-9]+){2,}$",""),a+31,b+291,17,0xffffffff,true,205);
     symbol(a+244,b+273,10,0xffffffff);
    }else{
     text("Resolution",a+20,b+87,16,TEXT,false,135);
     text(HEIGHT[resolution]*16/9+" × "+HEIGHT[resolution],a+177,b+87,13,DIM,false,112);
     box(a+17,b+99,266,42,13,tint(BG,0xff000000,.46f));rim(a+17,b+99,266,42,13,LINE);
     for(int i=0;i<3;i++){
      int j=i,xx=a+21+87*i;
      boolean hover=hit(xx,b+102,84,36,()->quality(j));
      if(resolution==i||hover)box(xx,b+102,84,36,10,resolution==i?tint(BG,ac,.2f):CARD);
      text(QUALITY[i],xx+(i==2?32:19),b+126,15,resolution==i?ac:TEXT,true,65);
     }
     text("Chroma wave",a+20,b+211,17,TEXT,false,187);toggleSwitch(a+223,b+191,chroma,()->{chroma=!chroma;saveSettings();});
     hit(a+18,b+221,265,46,()->nav(2));
     text("Menu color",a+20,b+251,16,TEXT,false,150);
     box(a+183,b+229,92,32,14,ac);text(String.format("#%06X",ac&0xffffff),a+194,b+251,14,contrast(ac),true,77);
     action("Colors & settings",2,a+17,b+275,266,43,false,()->nav(2));
    }
   }
   hit(a,b,300,h,()->{});
   Collections.rotate(hits.subList(base,hits.size()),hits.size()-start);
  }
 }


 private void panelHeader(int k,int button){
  if(button==1||mx>=cx[k]+242){folded[k]=!folded[k];if(!folded[k])cy[k]=Math.min(247,cy[k]);saveSettings();return;}
  if(button!=0)return;
  drag=k;originX=cx[k];originY=cy[k];ox=mx-cx[k];oy=my-cy[k];
  for(int i=0;i<2;i++)if(order[i]==k){order[i]=order[i+1];order[i+1]=k;}
 }

 public boolean keyPressed(KeyInput key){
  if(carry!=0){if(key.key()==256)cancelCarry();return true;}
  int k=key.key();
  if(painting&&gesture!=null){
   if(k==256){gesture=null;painting=false;history(false);}
   return true;
  }
  if(!binding&&(key.modifiers()&2)!=0&&(k==70||k==75)&&pending==null&&lib!=null){
   if(selected>=0)focus=1;
   else if(page==0||page>=4){if(page==6)go(0);if(page==0){reviewing=false;modeGrid=columns;}focus=5;}
   else {if(page!=3)browseMode(1,null);search();}
   refresh=true;return true;
  }
  refresh=true;
  if(k==256){
   if(page==3&&sourceList){sourceList=false;return true;}
   if(page==0&&selected<0&&(reviewing||!packQuery.isEmpty())){clearFind();return true;}
   close();return true;
  }
  if(binding){
   if(k>=65&&k<=90||k>=48&&k<=57||k>=290&&k<=314){hot=k;saveSettings();binding=false;status="Menu key saved.";}return true;
  }
  if(focus==5){
   if(page==0&&(k==264||k==265)&&!packQuery.isBlank()){
    collectResults();
    if(!foundRows.isEmpty()){
     cursor=Math.clamp(cursor+(k==264?1:-1),0,foundRows.size()-1);
     if(cursor*55<findScroll.to)findScroll.to=cursor*55;
     if(cursor*55+49>findScroll.to+389)findScroll.to=cursor*55+49-389;
    }
    return true;
   }
   if(k==259)cursor=0;
   if(k==259&&!packQuery.isEmpty())packQuery=packQuery.substring(0,packQuery.length()-1);
   if(k==257||k==335){
    focus=0;
    if(page==0&&!packQuery.isBlank()){collectResults();if(!foundRows.isEmpty())foundRows.get(Math.min(cursor,foundRows.size()-1)).open().run();}
   }
   findScroll.reset();packsScroll.reset();return true;
  }
  if(focus==4){
   if(k==259&&!filter.isEmpty()){details=false;filter=filter.substring(0,filter.length()-1);results(true);}
   if(k==257||k==335)focus=0;return true;
  }
  if(focus!=0){
   if(k==259){
    if(focus==1&&!query.isEmpty()){query=query.substring(0,query.length()-1);choicesScroll.reset();}
    else if(!input.isEmpty())input=input.substring(0,input.length()-1);
   }
   if(k==257||k==335){
    if(focus==1){focus=0;return true;}
    if(input.length()!=6){status="Enter all six hex digits.";return true;}
    int color=0xff000000|Integer.parseInt(input,16);
    if(focus==2)ink=color;else{setColor(color);saveSettings();}
    focus=0;status="Color updated.";
   }
   return true;
  }
  if(edit&&(key.modifiers()&2)!=0){
   if(k==90||k==89){history(k==89||(key.modifiers()&1)!=0);return true;}
   if(k==83){saveArt();return true;}
  }
  return super.keyPressed(key);
 }
 public boolean charTyped(CharInput key){
  if(focus==0)return false;refresh=true;
  if(focus==5){cursor=0;findScroll.reset();if(packQuery.length()<36)packQuery+=key.asString();packsScroll.reset();return true;}
  if(focus==4){details=false;if(filter.length()<48){filter+=key.asString();results(true);}return true;}
  if(focus==1&&query.length()<32){query+=key.asString();choicesScroll.reset();}
  if(focus>1&&input.length()<6&&key.asString().matches("[a-fA-F0-9]"))input+=key.asString().toUpperCase(Locale.ROOT);
  return true;
 }
 private void pointer(double a,double b){
  int u=mx,v=my;
  cursorX=(a-x)*960/ww+inset();cursorY=(b-y)*600/hh;
  mx=(int)Math.floor(cursorX);my=(int)Math.floor(cursorY);
  if(page==1&&canvas!=null&&smoothInk()&&(over(mx,my)||over(u,v))&&(u!=mx||v!=my))refresh=true;
  if(mx!=u||my!=v){
   if(edit&&canvas!=null&&(over(mx,my)!=over(u,v)||over(mx,my)&&(px(mx)!=px(u)||py(my)!=py(v)))||drag>=0||slider!=0)refresh=true;
   else for(var r:hits)if(r.inside(u,v)!=r.inside(mx,my)){refresh=true;break;}
  }
 }
 private void resetModel(){yaw=.64;pitch=.41;modelZoom=1;refresh=true;}
 private boolean overModel(){
  return (page==1&&edit&&studioModel&&mx>=239&&mx<623&&my>=107&&my<491);
 }
 public boolean mouseClicked(Click click,boolean twice){
  if(carry!=0)cancelCarry();
  if(switching||lastView!=viewKey()||gesture!=null&&painting)return true;
  pointer(click.x(),click.y());smoothX=aimX=mx;smoothY=aimY=my;dragTime=System.nanoTime();painting=false;refresh=true;focus=0;binding=false;
  if(page==1&&(my<17||my>=53||mx<325||mx>=477))resetUntil=0;
  sectionUntil=0;
  dots.pulse(click.x(),click.y());
  if(page==3&&click.button()==1&&pending==null&&my>=117&&my<537){
   for(var card:visibleCards)if(mx>=card.x()&&mx<card.x()+card.w()&&my>=card.y()&&my<card.y()+117){
    String key=texture(card.key());
    toggleOverride(key);
    return true;
   }
  }
  if(click.button()==1&&overModel()){resetModel();return true;}
  if(pending!=null)return true;
  if(dashboard()){
   for(int i=2;i>=0;i--){
    int k=order[i];if(mx<cx[k]||mx>=cx[k]+300||my<cy[k]||my>=cy[k]+(folded[k]?57:338))continue;
    if(my<cy[k]+57){panelHeader(k,click.button());return true;}break;
   }
  }
  if(page==1&&edit&&over(mx,my)&&canvas!=null&&pending==null){
   if(playback!=null){playStrip();return true;}
   if(onEdge()&&(click.modifiers()&1)==0&&!Edges.exposed(sides[0],px(mx),py(my))){
    status="Select a bright outline pixel to change its side color.";return true;
   }
   if((click.modifiers()&1)!=0){panning=true;lastX=mx;lastY=my;return true;}
   prevX=px(mx);prevY=py(my);
   if(click.button()==2||picking){picking=false;tool=0;int sampleColor=onEdge()?Edges.color(sides,prevX,prevY):canvas.getRGB(prevX,prevY);opacity=Math.max(1,sampleColor>>>24);ink=sampleColor|0xff000000;copyHex(ink);return true;}
   if(smoothInk()&&!(tool==1&&click.button()==0)){
    if(smoothInk()&&expandInk()){
     double z=zoom,ox=panX,oy=panY;
     resizeArt(256);zoom=z;panX=ox;panY=oy;
     status="256 × 256   ·   Undo the stroke, then undo again to restore the previous size.";
    }
    snapshot();
    boolean erase=click.button()==1||tool==2;
    gesture=new PaintStroke(undo.peek().image(),mirror,(opacity<<24)|(ink&0xffffff),
       erase,brush,drawX(),drawY());
    painting=true;moveGesture();return true;
   }
   discard=false;snapshot();
   if(tool==1&&click.button()==0){point(prevX,prevY,(opacity<<24)|(ink&0xffffff),true);return true;}
   painting=true;stroke(click.button());return true;
  }
  if(click.button()==0)for(Hit h:hits)if(h.inside(mx,my)){h.fn.run();return true;}
  return true;
 }
 private static boolean smooth=true;
 private long burst;
 private int burstX,burstY;
 // Draw just the small feedback overlay without re-uploading the menu texture.
 private void feedback(DrawContext c,long now){
  float t=(now-burst)/280000000f;
  if(t<0||t>=1||!smooth||switching)return;
  int col=(ac&0xffffff)|(Math.round(198*(1-t)*(1-t))<<24);
  for(int i=0;i<8;i++){
   double a=i*Math.PI/4,d=6+18*(1-(1-t)*(1-t));
   int u=x+(int)((burstX-inset()+Math.cos(a)*d)*ww/960),v=y+(int)((burstY+Math.sin(a)*d)*hh/600);
   int n=Math.max(1,ww/400);
   c.fill(u,v,u+n,v+n,col);
  }
 }
 private long dragTime;
 private double smoothX,smoothY;
 private int aimX,aimY;
 private void advanceDrag(boolean finish){
  int rawX=mx,rawY=my;
  long now=System.nanoTime();
  double f=finish?1:1-Math.exp(-(now-dragTime)/46000000.);
  dragTime=now;smoothX+=(aimX-smoothX)*f;smoothY+=(aimY-smoothY)*f;
  mx=(int)Math.round(smoothX);my=(int)Math.round(smoothY);
  if(turning||panning||drag>=0||slider!=0)moveControl();
  mx=rawX;my=rawY;
 }
 public boolean mouseDragged(Click click,double dx,double dy){
  pointer(click.x(),click.y());
  if(carry!=0){motion();return true;}
  if(pickingFace&&Math.hypot(mx-faceStartX,my-faceStartY)>4)pickingFace=false;
  if(turning||panning||drag>=0||slider!=0){
   aimX=mx;aimY=my;
   if(!smooth||slider==6)advanceDrag(true);
   return true;
  }
  if(edit&&painting&&gesture!=null)moveGesture();
  else if(edit&&painting&&over(mx,my))stroke(click.button());return true;
 }
 private boolean moveControl(){
  if(turning){yaw+=(mx-lastX)*.022;pitch=Math.clamp(pitch+(my-lastY)*.02,-1.54,1.54);lastX=mx;lastY=my;refresh=true;return true;}
  if(panning){panX+=mx-lastX;panY+=my-lastY;clampView();lastX=mx;lastY=my;refresh=true;return true;}
  if(drag>=0){cx[drag]=Math.clamp(mx-ox,0,660);cy[drag]=Math.clamp(my-oy,157,folded[drag]?456:247);refresh=true;return true;}
  if(slider!=0){slide();refresh=true;}return true;
 }
 public boolean mouseReleased(Click click){
  if(carry!=0&&click.button()==0){pointer(click.x(),click.y());motion();finishCarry();return true;}
  if(gesture!=null&&painting){
   pointer(click.x(),click.y());moveGesture();gesture=null;painting=false;return true;
  }
  if(turning||panning||drag>=0||slider!=0){pointer(click.x(),click.y());aimX=mx;aimY=my;advanceDrag(true);}
  if(drag>=0){
   for(int i=0;i<3;i++)if(i!=drag&&Math.abs(cx[drag]-cx[i])<146&&Math.abs(cy[drag]-cy[i])<48){
    cx[drag]=cx[i];cy[drag]=cy[i];cx[i]=originX;cy[i]=Math.min(folded[i]?456:247,originY);break;
   }
   refresh=true;
  }
  if(pickingFace&&turning&&studioModel&&Math.hypot(mx-faceStartX,my-faceStartY)<=4){
   int id=ModelView.pick(mx-431,my-299,yaw,pitch,modelZoom);
   if(id>=0)changeFace(id);
  }
  pickingFace=false;
  turning=false;panning=false;if(slider==1||slider==2||((slider==3||slider==4)&&themeWheel)||drag>=0)saveSettings();drag=-1;slider=0;painting=false;return true;
 }
 // One wheel gesture can continue through sections until the pointer moves or rests.
 private static final String[] TAB_NAME={"Game modes","Pixel studio","Appearance","Textures","Packs","Favorites","Home","Skies"};
 private static final int[] TAB_WIDTH={104,94,104,78,66,84,64,58};
 private static void restoreOrder(String order){
  try{
   int[] parsed=Arrays.stream(order.replace("[","").replace("]","").split(",")).mapToInt(v->Integer.parseInt(v.strip())).toArray();
   if(parsed.length==8&&Arrays.stream(parsed).distinct().count()==8&&Arrays.stream(parsed).allMatch(v->v>=0&&v<8))
    System.arraycopy(parsed,0,SECTIONS,0,8);
  }catch(NumberFormatException ignored){}
 }
 private static int sectionIndex(int id){
  for(int i=0;i<SECTIONS.length;i++)if(SECTIONS[i]==id)return i;
  return 0;
 }
 private int tabSlot(){
  int a=inset()+154;
  for(int i=0;i<8;i++){a+=TAB_WIDTH[SECTIONS[i]];if(mx<a)return i;}
  return 7;
 }
 private int carry,carried,pickX,pickY,frameFirst;
 private boolean moving;
 private String carryLabel;
 private BufferedImage carryIcon;
 private Runnable tap;
 private long edgeTime;
 private void arm(int kind,int index,String label,BufferedImage icon,Runnable click){
  carry=kind;carried=index;pickX=mx;pickY=my;carryLabel=label;carryIcon=icon;tap=click;moving=false;
 }
 private void motion(){
  if(!moving&&Math.hypot(mx-pickX,my-pickY)>4)moving=true;
  if(moving)refresh=true;
 }
 private void cancelCarry(){carry=0;tap=null;carryIcon=null;moving=false;refresh=true;}
 private boolean dropZone(){
  return carry==3&&mx>=708&&mx<=938&&my>=128&&my<=302||
         carry==4&&mx>=239&&mx<623&&my>=107&&my<491;
 }
 private int frameSlot(){return Math.clamp(frameFirst+Math.clamp((mx-697)/43,0,4),0,editingClip.order.length-1);}
 private void finishCarry(){
  try{
   if(!moving){tap.run();return;}
   if(carry==1&&my<16){
    int from=sectionIndex(carried),to=tabSlot();
    if(from<to)System.arraycopy(SECTIONS,from+1,SECTIONS,from,to-from);
    if(from>to)System.arraycopy(SECTIONS,to,SECTIONS,to+1,from-to);
    SECTIONS[to]=carried;saveSettings();
   }else if(carry==2&&my>=432&&my<=502&&mx>=659&&mx<945)moveFrame(carried,frameSlot());
   else if(dropZone())tap.run();
  }finally{cancelCarry();}
 }
 private void ghost(){
  if(!moving)return;
  int w=carry==1?TAB_WIDTH[carried]+12:carry==2?48:170;
  int a=Math.clamp(mx-w/2,inset()+4,inset()+956-w),b=Math.clamp(my-20,-57,553);
  if(dropZone())rim(carry==3?708:239,carry==3?128:107,carry==3?230:384,carry==3?174:384,18,ac);
  box(a,b,w,42,22,BG);rim(a,b,w,42,22,ac);
  if(carryIcon!=null)fit(carryIcon,a+7,b+5,32,32);
  if(carry==1)centered(carryLabel,a+w/2,b+26,13,TEXT,true);
  else if(carry!=2)text(carryLabel,a+45,b+26,13,TEXT,true,w-52);
 }
 private static final int[] SECTIONS={6,3,1,2,0,5,7,4};
 private long sectionUntil,nextWheel;
 private int wheelX,wheelY,direction=1;
 private double wheelAmount;
 private int section(){
  int id=selected==2?7:page;
  for(int i=0;i<SECTIONS.length;i++)if(SECTIONS[i]==id)return i;
  return 0;
 }
 private boolean sectionWheel(double v){
  long now=System.nanoTime();
  boolean chain=now<sectionUntil&&Math.hypot(mx-wheelX,my-wheelY)<18;
  boolean outside=mx<inset()||mx>=960+inset()||my<70||my>=600;
  boolean free=page==6||page==2||page==0&&selected<0&&!reviewing&&packQuery.isBlank()
    ||page==5&&!favoritePacks||page==1&&(mx<239||mx>=623||my<107||my>=491);
  if(!chain&&!outside&&!free)return false;
  if(focus!=0||binding||slider!=0||turning||panning||drag>=0)return true;
  if(now<nextWheel)return true;
  if(!chain||Math.signum(v)!=Math.signum(wheelAmount))wheelAmount=0;
  wheelAmount+=v;wheelX=mx;wheelY=my;sectionUntil=now+920000000L;
  if(Math.abs(wheelAmount)<.65)return true;
  wheelAmount=0;
  int i=section()+(v<0?1:-1);
  if(i<0||i>=SECTIONS.length)return true;
  nextWheel=now+310000000L;
  if(page==1&&playback!=null)playStrip();
  switch(SECTIONS[i]){
   case 3 -> browseMode(0,null);
   case 7 -> {go(0);openList(2);}
   case 5 -> {favoritePacks=false;go(5);}
   default -> go(SECTIONS[i]);
  }
  refresh=true;
  return true;
 }
 public boolean mouseScrolled(double a,double b,double h,double v){
  pointer(a,b);
  if(carry!=0)return true;
  if(pending!=null||lib==null||switching||painting||v==0)return true;
  if(page==1&&studioModel&&mx>=10&&mx<201&&my>=100&&my<305){studioScroll.move(-v*48);return true;}
  if(sectionWheel(v))return true;
  if(selected>=0){choicesScroll.move(-v*72);return true;}
  if(page==0&&(reviewing||!packQuery.isBlank())){findScroll.move(-v*60);return true;}
  if(page==3&&sourceList&&mx>=692){sourceScroll.move(-v*55);return true;}
  if(overModel()){modelZoom=Math.clamp(modelZoom*Math.pow(1.16,v),.5,3.5);refresh=true;return true;}
  if(page==4||page==5&&favoritePacks){packsScroll.move(-v*94);return true;}
  if(page==3){
   if(mx<rail()-8&&mx>=0&&sidebarSlide.pos()<45){
    stepMode(v);
   }else if(details&&mx>=700&&my>=345&&my<=397&&!matches.isEmpty()){
    source(-(int)Math.signum(v));refresh=true;
   }else cards.move(-v*92);
   return true;
  }
  if(edit&&canvas!=null){zoomAt(Math.pow(1.35,v));return true;}
  return false;
 }
 public void renderBackground(DrawContext c,int a,int b,float d){}
 private int viewKey(){
  int layout=page==0?(modeGrid?3:columns?1:0):0;
  return page*100+10*(selected+1)+layout+(page==5&&favoritePacks?1:0);
 }
 private int lastView=-1,renderInset;
 private long entered,leaving;
 private int lastSection;
 private boolean switching;
 private static float ease(float t){t=Math.clamp(t,0f,1f);return t*t*(3-2*t);}
 int light(long now){
  if(switching)return Math.round(255*(1-ease((now-leaving)/105000000f)));
  return Math.round(255*ease((now-entered)/210000000f));
 }
 private void transition(long now){
  int next=viewKey();
  if(lastView<0||screen==null){lastSection=section();lastView=next;entered=now;refresh=true;return;}
  if(next==lastView){switching=false;return;}
  if(!switching){direction=section()>=lastSection?1:-1;switching=true;leaving=now;}
  if(now-leaving>=105000000L){
   lastSection=section();lastView=next;switching=false;refresh=true;entered=now;
  }
 }

 public void render(DrawContext c,int a,int b,float delta){
  pointer(client.mouse.getScaledX(client.getWindow()),client.mouse.getScaledY(client.getWindow()));
  long now=System.nanoTime();
  if(moving&&carry==2&&now>edgeTime&&my>=440&&my<=502){
   int side=mx<697?-1:mx>=910?1:0;
   if(side!=0){frameFirst=Math.clamp(frameFirst+side,0,Math.max(0,editingClip.order.length-5));edgeTime=now+170000000L;refresh=true;}
  }
  transition(now);glide(now);
  if(page==1&&playback!=null&&playback.advance(now))refresh=true;
  if(smooth&&(drag>=0||turning||panning||slider!=0)&&(Math.round(smoothX)!=aimX||Math.round(smoothY)!=aimY))advanceDrag(false);
  if(undoUntil>0&&System.currentTimeMillis()>undoUntil){undoUntil=0;refresh=true;}
  if(resetUntil>0&&System.currentTimeMillis()>resetUntil){resetUntil=0;refresh=true;}
  if(taps>0&&System.currentTimeMillis()>deadline){taps=0;refresh=true;}
  if(!switching&&(refresh||(chroma&&page!=3&&now-last>(resolution==2?125000000L:80000000L)))){
   renderInset=inset();drawUi();Panel.upload(screen);if(entered==now)entered=System.nanoTime();refresh=false;last=now;
  }
  if(!switching)animatePreview(now);
  {
   int light=light(now);
   float fade=1-light/255f;
   c.fill(0,0,width,height,BG);
   dots.draw(c,width,height,client.mouse.getScaledX(client.getWindow()),client.mouse.getScaledY(client.getWindow()),TEXT,now,255);
   int top=hh/10,tw=screen.getWidth(),th=screen.getHeight(),header=th/11;
   c.drawTexture(RenderPipelines.GUI_TEXTURED,Panel.ID,x,y-top,0f,0f,ww,top,tw,header,tw,th,0xffffffff);
   float lift=direction*(switching?-1:1)*height*.047f*fade*fade;
   var matrix=c.getMatrices();matrix.pushMatrix();
   matrix.translate(0,lift);
   c.drawTexture(RenderPipelines.GUI_TEXTURED,Panel.ID,x,y,0f,(float)header,ww,hh,tw,th-header,tw,th,light<<24|0xffffff);
   if(pending==null)spin.draw(c,x-(int)Math.round(renderInset*ww/960.),y,ww,hh,now,light);
   feedback(c,now);matrix.popMatrix();
  }
 }
}

