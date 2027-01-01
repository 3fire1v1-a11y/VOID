package mix;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

// A gesture is drawn from its original canvas. Slow strokes never build up opacity.
final class PaintStroke {
 private final BufferedImage before;
 private final int mirror,color;
 private final boolean erase;
 private final float width;
 private double x,y;
 private final Path2D.Double path=new Path2D.Double();

 PaintStroke(BufferedImage before,int mirror,int color,
             boolean erase,int width,double x,double y){
  this.before=before;this.mirror=mirror;this.color=color;
  this.erase=erase;this.width=width;
  this.x=x;this.y=y;
  path.moveTo(x,y);
 }
 void move(double u,double v){
  if(u==x&&v==y)return;
  path.quadTo(x,y,(x+u)/2,(y+v)/2);
  x=u;y=v;
 }
 void paint(BufferedImage dest){
  int w=dest.getWidth(),h=dest.getHeight();
  var g=dest.createGraphics();
  try{
   g.setComposite(AlphaComposite.Src);g.drawImage(before,0,0,null);
   g.setComposite(erase?AlphaComposite.Clear:AlphaComposite.SrcOver);
   g.setColor(new Color(color,true));
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
   var pen=new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
   var mark=(Path2D.Double)path.clone();
   mark.lineTo(x,y);
   Path2D.Double copies=new Path2D.Double(Path2D.WIND_NON_ZERO);
   for(int n=0;n<4;n++){
    if((n&mirror)!=n)continue;
    int a=(n&1)==0?1:-1,b=(n&2)==0?1:-1;
    var reflect=new AffineTransform(a,0,0,b,a<0?w:0,b<0?h:0);
    copies.append(mark.getPathIterator(reflect),false);
   }
   g.fill(pen.createStrokedShape(copies));
  }finally{g.dispose();}
 }
}
