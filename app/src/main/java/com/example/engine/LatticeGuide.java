package com.example.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Sparse structural carrier markings. These are surface annotations, not
 * colliders or objective arrows: every strip is on a real, accessible deck. */
public final class LatticeGuide {
    private LatticeGuide(){}
    public static final int TRACK=8, GUARD=9, THRESHOLD=10, TREAD=11, OUTLINE=12;
    public static final float LIFT=.035f;
    public static final class Strip {
        public final int floor,role,group;
        public final float x,z,xx,zz,y;
        Strip(int floor,int role,int group,float x,float z,float xx,float zz){
            this.floor=floor;this.role=role;this.group=group;
            this.x=x;this.z=z;this.xx=xx;this.zz=zz;y=DistrictPlan.height(floor)+LIFT;
        }
    }
    private static void add(List<Strip> list,int floor,int role,int group,float x,float z,float xx,float zz){
        int n=Math.max(1,(int)Math.ceil(Math.hypot(xx-x,zz-z)/.12f));
        for(int i=0;i<=n;i++){
            float t=i/(float)n;
            if(DistrictPlan.blocked(x+(xx-x)*t,z+(zz-z)*t,floor,.10f))return;
        }
        if(DistrictPlan.sweptWallBlocked(x,z,xx,zz,DistrictPlan.height(floor),DistrictPlan.height(floor),.10f,.05f))return;
        list.add(new Strip(floor,role,group,x,z,xx,zz));
    }
    private static void bridge(List<Strip> out,int group,int floor,float x,float z,float xx,float zz){
        float len=(float)Math.hypot(xx-x,zz-z),ux=(xx-x)/len,uz=(zz-z)/len;
        for(float a=.45f;a<len-.45f;a+=2.4f){
            float b=Math.min(a+1.5f,len-.45f);
            if(b-a<.4f)continue;
            for(float side:new float[]{-1.05f,1.05f}){
                float dx=uz*side,dz=-ux*side;
                add(out,floor,TRACK,group,x+ux*a+dx,z+uz*a+dz,x+ux*b+dx,z+uz*b+dz);
            }
        }
    }
    private static List<Strip> build(){
        List<Strip> out=new ArrayList<>();
        bridge(out,0,0,32,0,40,0);
        bridge(out,1,0,0,32,0,40);
        bridge(out,2,1,26,8,46,8);
        bridge(out,3,1,0,28,0,48);
        bridge(out,4,2,0,30,0,46);
        // Two cross-tunnels and the high observation loop. Their tracks use
        // the same support/obstacle validation as district causeways.
        bridge(out,5,DistrictPlan.BASEMENT,60,-19,78,-19);
        bridge(out,6,DistrictPlan.BASEMENT,60,12,78,12);
        bridge(out,7,2,60,-13,80,-13);
        bridge(out,8,2,60,14,80,14);
        bridge(out,9,1,-7,60,7,60);
        bridge(out,10,2,-6,70,6,70);
        int group=11;
        for(var c:DistrictPlan.connectors()){
            for(int end=0;end<=1;end++){
                int f=end==0?c.lower:c.upper;
                float along=end==0?-.34f:c.length+.34f;
                float x=c.x0+c.ux*along,z=c.z0+c.uz*along;
                float w=c.halfWidth*.67f;
                add(out,f,THRESHOLD,group,x-c.uz*w,z+c.ux*w,x+c.uz*w,z-c.ux*w);
                group++;
            }
        }
        return Collections.unmodifiableList(out);
    }
    private static final List<Strip> STRIPS=build();
    public static List<Strip> strips(){return STRIPS;}
    /** A broad, bounded response field baked at deck-face centres. No light
     * leaks between floors; the actual strips supply the precise contact cue. */
    public static float influence(float x,float z,int floor){
        float nearest=25f;
        for(Strip s:STRIPS)if(s.floor==floor){
            float dx=s.xx-s.x,dz=s.zz-s.z;
            float t=Math.max(0f,Math.min(1f,((x-s.x)*dx+(z-s.z)*dz)/(dx*dx+dz*dz)));
            float a=x-(s.x+t*dx),b=z-(s.z+t*dz);
            nearest=Math.min(nearest,a*a+b*b);
        }
        float t=Math.max(0f,1f-nearest/25f);
        return t*t*(3f-2f*t);
    }
    public static boolean isGuide(int role){return role==TRACK||role==THRESHOLD||role==TREAD||role==GUARD;}
    public static boolean added(int role){return role==TRACK||role==THRESHOLD;}
    // Inlaid face markings are one-sided. The low-resolution depth tolerance
    // must not reveal a guide from the underside of an elevated floor.
    public static boolean visibleFrom(int role,float markY,float eyeY){
        return !added(role)||eyeY>=markY-LIFT;
    }
    public static int classic(int role){
        if(role==TREAD)return 0;
        if(role==THRESHOLD)return 1;
        if(role>=TRACK)return 3;
        return role;
    }
}
