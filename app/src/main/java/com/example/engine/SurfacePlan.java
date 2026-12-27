package com.example.engine;

import java.util.ArrayList;
import java.util.List;

/** Physical deck and wall faces, derived from the same data as collision.
 * Rectangles never bridge separate platforms or authored door gaps.
 */
public final class SurfacePlan {
    private SurfacePlan(){}
    public static final int DECK=0, WALL_X=1, WALL_Z=2, RAMP=3, RISER=4, BASE=5;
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
    private static float[] point(DistrictPlan.ConnectorSpec c,float d,float side,float y){
        return new float[]{c.x0+c.ux*d+c.uz*side,y,c.z0+c.uz*d-c.ux*side};
    }
    private static Panel connectorPanel(DistrictPlan.ConnectorSpec c,float[] a,float[] b,float[] d,float[] e){
        return new Panel(BASE,c.lower,a[0],a[1],a[2],b[0],b[1],b[2],d[0],d[1],d[2],e[0],e[1],e[2]);
    }
    /** Visible closed stair bases: stepped walls for stairs, inclined walls for
     * ramps, with a rear cap. No extra invisible collider under a bridge. */
    public static List<Panel> connectorShell(){
        List<Panel> out=new ArrayList<>();
        for(var c:DistrictPlan.connectors()){
            float base=DistrictPlan.height(c.lower),w=c.halfWidth;
            int n=c.stairs?24:(int)Math.ceil(c.length/4f);
            for(int i=0;i<n;i++){
                float a=c.length*i/n,b=c.length*(i+1)/n,ya=c.height(a),yb=c.stairs?ya:c.height(b);
                if(ya<=base&&yb<=base)continue;
                for(float side:new float[]{-w,w}){
                    out.add(connectorPanel(c,point(c,a,side,base),point(c,b,side,base),
                        point(c,b,side,yb),point(c,a,side,ya)));
                }
            }
            float d=c.length,y=c.height(d);
            out.add(connectorPanel(c,point(c,d,-w,base),point(c,d,w,base),point(c,d,w,y),point(c,d,-w,y)));
        }
        return out;
    }

    public static List<Panel> connectorTops(){
        List<Panel> out=new ArrayList<>();
        for(var c:DistrictPlan.connectors()){
            int n=c.stairs?24:(int)Math.ceil(c.length/4f);float w=c.halfWidth;
            for(int i=0;i<n;i++){
                float a=c.length*i/n,b=c.length*(i+1)/n;
                float ya=c.height(a),yb=c.height(b);
                float[] p=point(c,a,-w,ya),q=point(c,a,w,ya),
                    r=point(c,b,w,c.stairs?ya:yb),s=point(c,b,-w,c.stairs?ya:yb);
                out.add(new Panel(RAMP,c.lower,p[0],p[1],p[2],q[0],q[1],q[2],r[0],r[1],r[2],s[0],s[1],s[2]));
                if(c.stairs){
                    p=point(c,b,-w,ya);q=point(c,b,w,ya);r=point(c,b,w,yb);s=point(c,b,-w,yb);
                    out.add(new Panel(RISER,c.lower,p[0],p[1],p[2],q[0],q[1],q[2],r[0],r[1],r[2],s[0],s[1],s[2]));
                }
            }
        }
        return out;
    }

    public static List<Panel> architecture(){
        List<Panel> result=new ArrayList<>();
        for(int f=0;f<DistrictPlan.FLOORS;f++){
            float y=DistrictPlan.height(f);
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
                    result.add(new Panel(dx==0?WALL_X:WALL_Z,f,x,y,z,xx,y,zz,xx,y+DistrictPlan.wallHeight(f),zz,x,y+DistrictPlan.wallHeight(f),z));
                }
            }
        }
        return result;
    }
}
