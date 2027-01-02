package mix;

// Standalone timing checks. Run with java -ea after compiling alongside UiMotion.
public final class UiMotionTest {
 public static void main(String[] args){
  for(int hz:new int[]{30,60,144,240}){
   var m=new UiMotion();
   var scroll=new UiMotion.Scroll();
   scroll.limit(500);scroll.move(200);
   long origin=1000000000L;
   m.frame(origin,false);
   assert m.fade("card",true,200)==0;
   for(int i=1;i<=hz;i++){
    double t=i/(double)hz;
    m.frame(origin+Math.round(t*1e9),false);
    float v=m.fade("card",true,200);
    assert Math.abs(v-UiMotion.cubic((float)t*5,false))<.00001;
    scroll.step(m.dt);
    if(t<.2)assert Math.abs(scroll.at-200*(1-(1+32*t)*Math.exp(-32*t)))<.001;
   }
   assert scroll.at==200&&scroll.velocity==0;
   assert m.fade("card",false,120)==1;
   m.frame(origin+1060000000L,false);
   assert Math.abs(m.fade("card",true,120)-.875)<.00001;
   m.frame(origin+3060000000L,false);
   assert m.dt==.1;
   assert m.position("row",10,210)==10;
   assert m.position("row",20,210)==10;
   m.frame(origin+3070000000L,true);
   assert m.position("row",20,210)==20;
   System.out.println("Passed "+hz+" Hz");
  }
 }
}
