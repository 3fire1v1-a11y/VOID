package mix;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

// A gesture is drawn from its original canvas. Drag previews and slow strokes never build up opacity.
final class PaintStroke {
 static final int LINE=3, RECT=4, OVAL=5, TRIANGLE=6, DIAMOND=7, STAR=8;
 static final String[] NAMES={"Line","Rectangle","Ellipse","Triangle","Diamond","Star"};
 private final BufferedImage before;
 private final int tool,mirror,color;
 private final boolean smooth,filled,erase;
 private final float width;
 private final double startX,startY;
 private double x,y;
 private final Path2D.Double path=new Path2D.Double();

 PaintStroke(BufferedImage before,int tool,int mirror,int color,boolean smooth,boolean filled,
             boolean erase,int width,double x,double y){
  this.before=before;this.tool=tool;this.mirror=mirror;this.color=color;
  this.smooth=smooth;this.filled=filled;this.erase=erase;this.width=width;
  this.x=startX=x;this.y=startY=y;
  path.moveTo(x,y);
 }
 static Shape shape(int tool,double x,double y,double ex,double ey){
  double left=Math.min(x,ex),top=Math.min(y,ey),w=Math.abs(ex-x),h=Math.abs(ey-y);
  if(tool==LINE||w==0||h==0)return new Line2D.Double(x,y,ex,ey);
  if(tool==RECT)return new Rectangle2D.Double(left,top,w,h);
  if(tool==OVAL)return new Ellipse2D.Double(left,top,w,h);
  Path2D.Double p=new Path2D.Double();
  if(tool==TRIANGLE){
   p.moveTo(left+w/2,y);p.lineTo(left,ey);p.lineTo(left+w,ey);
  }else{
   int count=tool==STAR?10:4;
   for(int i=0;i<count;i++){
    double angle=i*2*Math.PI/count,r=tool==STAR&&i%2==1?.44:1;
    double u=left+w*.5*(1+r*Math.sin(angle)),v=top+h*.5*(1-r*Math.cos(angle));
    if(i==0)p.moveTo(u,v);else p.lineTo(u,v);
   }
  }
  p.closePath();return p;
 }
 void move(double u,double v,boolean constrain){
  if(tool<LINE){
   if(u==x&&v==y)return;
   path.quadTo(x,y,(x+u)/2,(y+v)/2);
  }else if(constrain){
   double dx=u-startX,dy=v-startY;
   if(tool==LINE){
    double a=Math.round(Math.atan2(dy,dx)*4/Math.PI)*Math.PI/4;
    double distance=Math.hypot(dx,dy);
    u=startX+distance*Math.cos(a);v=startY+distance*Math.sin(a);
   }else{
    double size=Math.min(Math.abs(dx),Math.abs(dy));
    u=startX+Math.copySign(size,dx);v=startY+Math.copySign(size,dy);
   }
  }
  x=u;y=v;
 }
 void paint(BufferedImage dest){
  int w=dest.getWidth(),h=dest.getHeight();
  var g=dest.createGraphics();
  try{
   g.setComposite(AlphaComposite.Src);g.drawImage(before,0,0,null);
   g.setComposite(erase?AlphaComposite.Clear:AlphaComposite.SrcOver);
   g.setColor(new Color(color,true));
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,smooth?RenderingHints.VALUE_ANTIALIAS_ON:RenderingHints.VALUE_ANTIALIAS_OFF);
   g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,smooth?RenderingHints.VALUE_STROKE_PURE:RenderingHints.VALUE_STROKE_NORMALIZE);
   var pen=new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
   Shape mark;
   boolean solid=tool>LINE&&filled&&x!=startX&&y!=startY;
   if(tool>=LINE)mark=shape(tool,startX,startY,x,y);
   else{
    var curve=(Path2D.Double)path.clone();
    curve.lineTo(x,y);mark=curve;
   }
   Area union=solid&&mirror!=0?new Area():null;
   Path2D.Double copies=new Path2D.Double(Path2D.WIND_NON_ZERO);
   for(int n=0;n<4;n++){
    if((n&mirror)!=n)continue;
    int a=(n&1)==0?1:-1,b=(n&2)==0?1:-1;
    var reflect=new AffineTransform(a,0,0,b,a<0?w:0,b<0?h:0);
    if(union!=null)union.add(new Area(reflect.createTransformedShape(mark)));
    else copies.append(mark.getPathIterator(reflect),false);
   }
   g.fill(solid?(union==null?copies:union):pen.createStrokedShape(copies));
  }finally{g.dispose();}
 }
}
