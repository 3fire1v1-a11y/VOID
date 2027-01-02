package mix;

import java.util.HashMap;

/** One monotonic clock per menu. Keys describe controls, never animation frames. */
final class UiMotion {
 static final int QUICK=120, CHANGE=210, PANEL=250;
 private static final class Track {
  double start;
  long seen;
  float from,to;
  int duration;
  boolean exit;
  Track(float initial){from=to=initial;}
  float value(double now){
   if(duration==0)return to;
   float t=(float)((now-start)*1000/duration);
   if(t>=.999999f){duration=0;return to;}
   return from+(to-from)*cubic(t,exit);
  }
 }
 private final HashMap<String,Track> tracks=new HashMap<>();
 private long last;
 private long generation;
 double time,dt;
 boolean reduced,redraw;
 void frame(long nanos,boolean reduce){
  dt=last==0?0:Math.clamp((nanos-last)*1e-9,0,.1);
  last=nanos;time+=dt;reduced=reduce;redraw=false;
 }
 // Only retire controls after they leave the cached layout. Idle frames retain state.
 void layout(){
  generation++;
  if(generation%30==0)tracks.values().removeIf(t->generation-t.seen>60);
 }
 static float cubic(float t,boolean exit){
  t=Math.clamp(t,0f,1f);
  float u=1-t;
  return exit?t*t*t:1-u*u*u;
 }
 float to(String id,float initial,float goal,int ms,boolean exit){
  Track t=tracks.computeIfAbsent(id,k->new Track(initial));
  t.seen=generation;
  float v=t.value(time);
  if(ms==0){t.duration=0;return t.to=goal;}
  if(goal!=t.to){
   t.from=v;t.to=goal;t.start=time;t.duration=ms;t.exit=exit;
  }
  redraw|=t.duration!=0;
  return v;
 }
 float fade(String id,boolean on,int ms){return to(id,0,on?1:0,ms,!on);}
 float position(String id,float goal,int ms){return to(id,goal,goal,reduced?0:ms,false);}
 void reset(String id){tracks.remove(id);}
 // Exact critically damped spring, preserving velocity on wheel direction changes.
 static final class Scroll {
  double at,to,max,velocity;
  int pos(){return (int)Math.round(at);}
  void reset(){at=to=velocity=0;}
  void limit(int size){max=Math.max(0,size);to=Math.clamp(to,0,max);at=Math.clamp(at,0,max);}
  void move(double delta){to=Math.clamp(to+delta,0,max);}
  boolean step(double dt){
   int before=pos();
   if(dt<0||at==to){at=to;velocity=0;}
   else{
    double d=at-to,v=velocity+32*d,k=Math.exp(-32*dt);
    at=to+(d+v*dt)*k;velocity=(velocity-32*v*dt)*k;
    if(Math.abs(at-to)<.15&&Math.abs(velocity)<5||at<0||at>max){
     at=Math.clamp(at,0,max);if(Math.abs(at-to)<.15)at=to;velocity=0;
    }
   }
   return before!=pos();
  }
 }
}
