package com.example.engine;

import java.util.ArrayList;
import java.util.List;

/** Physical deck and wall faces, derived from the same data as collision.
 * Rectangles never bridge separate platforms or authored door gaps.
 */
public final class SurfacePlan {
    private SurfacePlan(){}
    public static final int DECK=0, WALL_X=1, WALL_Z=2, RAMP=3;
    public static final class Panel {
        public final float[] xyz;
        public final int kind, floor, district;
        public final float x,y,z,radius;
        public Panel(int kind,int floor,float... xyz){
            if(xyz.length!=12)throw new IllegalArgumentException("quad");
            this.xyz=xyz.clone();this.kind=kind;this.floor=floor;
            x=(xyz[0]+xyz[3]+xyz[6]+xyz[9])*0.25f;
            y=(xyz[1]+xyz[4]+xyz[7]+xyz[10])*0.25f;
            z=(xyz[2]+xyz[5]+xyz[8]+xyz[11])*0.25f;
            district=DistrictPlan.district(x,z);
            float r=0;
            for(int i=0;i<12;i+=3){
                float dx=xyz[i]-x,dy=xyz[i+1]-y,dz=xyz[i+2]-z;
                r=Math.max(r,dx*dx+dy*dy+dz*dz);
            }
            radius=(float)Math.sqrt(r)+0.02f;
        }
    }
    public static List<Panel> architecture(){
        List<Panel> result=new ArrayList<>();
        for(int f=0;f<DistrictPlan.FLOORS;f++){
            float y=f*6f;
            for(float[] d:DistrictPlan.decks(f)){
                for(float x=d[0];x<d[2];x+=8f)for(float z=d[1];z<d[3];z+=8f){
                    float xx=Math.min(x+8f,d[2]),zz=Math.min(z+8f,d[3]);
                    result.add(new Panel(DECK,f,x,y,z,xx,y,z,xx,y,zz,x,y,zz));
                }
            }
            for(float[] w:DistrictPlan.walls(f)){
                float dx=w[2]-w[0],dz=w[3]-w[1];
                int n=Math.max(1,(int)Math.ceil(Math.hypot(dx,dz)/4f));
                for(int i=0;i<n;i++){
                    float a=i/(float)n,b=(i+1)/(float)n;
                    float x=w[0]+dx*a,z=w[1]+dz*a,xx=w[0]+dx*b,zz=w[1]+dz*b;
                    result.add(new Panel(dx==0?WALL_X:WALL_Z,f,x,y,z,xx,y,zz,xx,y+4f,zz,x,y+4f,z));
                }
            }
        }
        return result;
    }
}
