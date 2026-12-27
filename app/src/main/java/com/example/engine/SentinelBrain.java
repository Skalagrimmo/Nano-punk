package com.example.engine;

import java.util.Collections;
import java.util.List;

/** Sensor/memory/locomotion for authored sentinels only. No omniscient target:
 * the caller supplies an observed position or an observed connector exit. */
public final class SentinelBrain {
    private SentinelBrain(){}
    public enum Mode { PATROL, TRACK, SEARCH, INVESTIGATE, RETURN }
    public static final class Target {
        public final int floor;public final float x,z;public final boolean transition;
        public Target(int floor,float x,float z,boolean transition){this.floor=floor;this.x=x;this.z=z;this.transition=transition;}
    }
    public static float memorySeconds(int variant){return variant==1?12f:variant==2?6f:8f;}
    public static float patrolPause(int variant){return variant==1?1.55f:variant==2?.12f:.40f;}
    /** Arc scans in every direction; others have identifiable front sectors,
     * plus short-range sensing regardless of heading. */
    public static boolean senses(int variant,float heading,float dx,float dz,float range){
        float d=(float)Math.hypot(dx,dz);
        if(d>range)return false;
        if(d<=2.2f||variant==1)return true;
        float cos=(dx*(float)Math.sin(heading)+dz*(float)Math.cos(heading))/d;
        return cos>=(variant==2?.05f:-.35f);
    }
    /** Coil alternates gathering and forward rushes; Fold and Arc remain
     * evenly paced. The pulse multiplier is applied outside this function. */
    public static float cadence(int variant,boolean alerted,float phase){
        return variant==2&&alerted?.88f+.25f*(float)Math.cos(phase*2f):1f;
    }
    public static boolean clearDeck(int floor,float x,float z,float xx,float zz){
        return clearDeck(floor,x,z,xx,zz,null);
    }
    public static boolean clearDeck(int floor,float x,float z,float xx,float zz,GenesisCollision.Obstacle obstacle){
        float y=DistrictPlan.height(floor);
        if(obstacle!=null&&obstacle.blocks(x,z,xx,zz,y+1.4f,y+1.4f,.12f,.1f))return false;
        if(DistrictPlan.sweptWallBlocked(x,z,xx,zz,y,y,.12f,1.4f))return false;
        int samples=Math.max(1,(int)Math.ceil(Math.hypot(xx-x,zz-z)/.20f));
        for(int i=1;i<samples;i++){
            float t=i/(float)samples;
            if(DistrictPlan.blocked(x+(xx-x)*t,z+(zz-z)*t,floor,.12f))return false;
        }
        return true;
    }
    public static final class Agent {
        public final int variant,homeFloor;
        private final Target[] patrol;
        private final Target home;
        public int floor;
        public float x,z,height;
        public String connector;
        public Mode mode=Mode.PATROL;
        private Target last,planned,sound;
        public long lastHeardSerial;
        private float suspicion;
        private float memory,wait,cooldown;
        private int cursor,routeRevision=-1;
        private List<SentinelNavigator.Point> route=Collections.emptyList();
        private int index;
        public Agent(int variant,int floor,float x,float z,Target[] patrol){
            this.variant=Math.floorMod(variant,3);homeFloor=floor;this.floor=floor;this.x=x;this.z=z;
            height=DistrictPlan.height(floor);home=new Target(floor,x,z,false);
            this.patrol=patrol.length==0?new Target[]{home}:patrol.clone();
        }
        public float memory(){return memory;}
        public Target lastKnown(){return last;}
        public boolean alerted(){return mode==Mode.TRACK||mode==Mode.SEARCH;}
        public boolean investigating(){return mode==Mode.INVESTIGATE;}
        private void clearSound(){sound=null;suspicion=0;}
        public void interrupt(){
            clearSound();
            memory=0;last=null;mode=floor==homeFloor?Mode.PATROL:Mode.RETURN;wait=0;
            // A pulse on a slope stops every motion, but retains the physical
            // connector identity and the remaining exit leg for safe thaw.
            if(connector==null){route=Collections.emptyList();index=0;planned=null;cooldown=0;}
        }
        private boolean at(Target t,float radius){
            return connector==null&&floor==t.floor&&Math.hypot(t.x-x,t.z-z)<=radius;
        }
        private boolean changed(Target a,Target b){
            return a==null||a.floor!=b.floor||Math.hypot(a.x-b.x,a.z-b.z)>1.25f;
        }
        private void forget(){memory=0;last=null;mode=floor==homeFloor?Mode.PATROL:Mode.RETURN;}
        /** Tick is not called while frozen. When crossing, the current route
         * leg remains valid even if memory expires or mode changes. */
        public void tick(float dt,Target seen,float coherence,float speed,SentinelNavigator nav){
            tick(dt,seen,null,coherence,speed,nav);
        }
        public void tick(float dt,Target seen,Target heard,float coherence,float speed,SentinelNavigator nav){
            if(!(dt>0f))return;
            cooldown=Math.max(0f,cooldown-dt);wait=Math.max(0f,wait-dt);
            boolean wasAlert=alerted(), wasInvestigating=investigating();
            if(seen!=null&&coherence<.83f){
                clearSound();last=seen;memory=seen.transition?Math.max(14f,memorySeconds(variant)):memorySeconds(variant);
                mode=Mode.TRACK;wait=0;
            }else if(last!=null&&coherence<.83f){
                memory=Math.max(0f,memory-dt);
                if(memory>0f)mode=Mode.SEARCH;else forget();
            }else if(last!=null)forget();
            if(!alerted()){
                if(coherence>=.83f)clearSound();
                else if(heard!=null&&connector==null&&heard.floor==floor){
                    sound=heard;suspicion=variant==1?9f:variant==2?5.5f:7f;wait=0;
                }else if(sound!=null){
                    suspicion=Math.max(0,suspicion-dt);
                    if(suspicion<=0)clearSound();
                }
                if(sound!=null)mode=Mode.INVESTIGATE;
                else if(investigating())mode=floor==homeFloor?Mode.PATROL:Mode.RETURN;
            }
            if(connector==null){
                if(routeRevision!=nav.revision()){route=Collections.emptyList();index=0;planned=null;cooldown=0;routeRevision=nav.revision();}
                if(wasAlert!=alerted()||wasInvestigating!=investigating()){route=Collections.emptyList();index=0;planned=null;cooldown=0;}
                if(!alerted()&&!investigating()&&floor!=homeFloor)mode=Mode.RETURN;
                else if(!alerted()&&!investigating())mode=Mode.PATROL;
                Target goal=alerted()?last:investigating()?sound:mode==Mode.RETURN?home:patrol[cursor];
                if(at(goal,.30f)){
                    if(mode==Mode.PATROL){
                        cursor=(cursor+1)%patrol.length;
                        wait=patrolPause(variant);
                        route=Collections.emptyList();index=0;planned=null;
                    }else if(mode==Mode.INVESTIGATE){
                        suspicion=Math.min(suspicion,2.2f);
                    }else if(mode==Mode.RETURN){
                        mode=Mode.PATROL;wait=patrolPause(variant);
                        route=Collections.emptyList();index=0;planned=null;
                    }
                    // Searching at the last observation is deliberately
                    // stationary until memory expires or a fresh sighting.
                    return;
                }
                if(!alerted()&&wait>0f)return;
                if(cooldown<=0f&&(changed(planned,goal)||index>=route.size())){
                    route=nav.route(floor,x,z,goal.floor,goal.x,goal.z,alerted()||mode==Mode.RETURN);
                    planned=goal;index=0;cooldown=.72f;
                    if(route.isEmpty()){
                        if(mode==Mode.PATROL){cursor=(cursor+1)%patrol.length;wait=patrolPause(variant);}
                        return;
                    }
                }
            }
            float remaining=Math.max(0f,speed*dt);
            for(int cap=0;cap<6&&remaining>.000001f&&index<route.size();cap++){
                var p=route.get(index);
                float dx=p.x-x,dz=p.z-z,d=(float)Math.hypot(dx,dz);
                if(d<.0001f){index++;continue;}
                float step=Math.min(d,remaining),ratio=step/d;
                float nx=x+dx*ratio,nz=z+dz*ratio;
                var pose=GenesisCollision.step(floor,connector,x,z,nx,nz,nav.obstacle());
                if(pose==null){
                    // Canonical route is static; an unexpected block fails
                    // closed without moving or teleporting.
                    if(connector==null){route=Collections.emptyList();index=0;planned=null;cooldown=.72f;}
                    return;
                }
                floor=pose.floor;connector=pose.connector;height=pose.height;x=nx;z=nz;remaining-=step;
                if(step>=d-.0001f)index++;
                else break;
            }
        }
    }
}
