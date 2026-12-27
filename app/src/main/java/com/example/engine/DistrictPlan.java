package com.example.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Authored, continuous world footprint. Absolute X/Z in metres; three decks
 * separated by six metres. Collision, rendering and maps consume this plan.
 */
public final class DistrictPlan {
    private DistrictPlan() {}
    public static final int MIN=-32, MAX=96;
    public static final int FLOORS=3;
    public static final int SPAN=MAX-MIN+1;

    // x1,z1,x2,z2. Shared boundaries are traversable, unsupported gaps are not.
    private static final float[][][] RAW_DECKS={
        {
            {-32,-32,32,32}, {32,-5,40,5}, {40,-28,96,28},
            {-5,32,5,40}, {-28,40,28,96}
        },
        {
            {-26,-8,-8,15},{-10,2,10,10},{8,-8,26,16},{-4,8,4,24},{-8,20,8,28},
            // East mezzanine skybridge/Foundry gantries.
            {26,5,46,11},{46,-16,58,18},{58,4,88,12},{80,-18,92,20},
            // North service causeway and the two sides of a nursery atrium.
            {-3,28,3,48},{-21,48,-7,82},{7,48,21,82},{-7,48,7,54},{-7,76,7,82}
        },
        {
            {-10,15,10,30},{-18,20,-8,26},{8,20,18,26},
            // Crown-to-Nursery canopy aqueduct, elevated greenhouses.
            {-4,30,4,46},{-12,46,12,54},{-20,52,-6,84},{6,52,20,84},{-6,74,6,82}
        }
    };
    // Walls per floor, same absolute ordered endpoints as the original district.
    private static final float[][][] RAW_WALLS={
        {
            {-28,-14,-28,4},{-28,4,-12,4},{-28,-14,-22,-14},{-18,-14,-12,-14},
            {-12,-14,-12,-7},{-12,-3,-12,4},
            {8,-20,23,-20},{26,-20,26,-6},{8,-20,8,-13},{8,-9,8,-6},
            {8,-6,14,-6},{18,-6,26,-6},{-7,13,-7,22},{7,13,7,22},
            {-26,-2,-23,-2},{-19,-2,-14,-2},{9,-13,14,-13},{17,-13,21,-13},{15,-19,15,-16},
            // Foundry. Broken industrial bays: generous gates and interior turns.
            {48,-24,90,-24},{90,-24,90,-18},{90,-10,90,0},{90,6,90,22},
            {48,-24,48,-16},{48,-8,48,-3},{48,3,48,22},{48,22,64,22},{72,22,90,22},
            {62,-20,62,-13},{62,-6,62,16},{62,-6,71,-6},{79,-6,86,-6},
            {70,2,84,2},{70,2,70,14},{76,14,88,14},
            // Nursery. Broken chambers surround an open central atrium.
            {-24,48,-24,88},{24,48,24,88},{-24,48,-8,48},{8,48,24,48},
            {-24,88,-8,88},{8,88,24,88},
            {-8,52,-8,64},{-8,70,-8,82},{8,52,8,64},{8,70,8,82},
            {-20,72,-15,72},{-11,72,-8,72},{8,72,12,72},{18,72,20,72}
        },
        {
            {-24,-5,-12,-5},{-24,-5,-24,2},{12,11,24,11},{24,1,24,11},
            {48,-15,48,-5},{48,0,48,3},{82,-16,82,-8},{82,-2,82,2},
            {86,14,90,14},
            {-19,55,-12,55},{-19,67,-19,74},{12,57,19,57},{19,67,19,74}
        },
        {
            {-7,19,-7,27},{7,19,7,27},{-7,27,-2,27},{2,27,7,27},
            {-19,59,-12,59},{-19,72,-19,80},{12,59,19,59},{19,72,19,80}
        }
    };
    /** Connector geometry is canonical here, consumed by movement, collision,
     * A*, map and both render modes. Each upper deck has a real open shaft
     * from the lower end of the connector through its top landing seam. */
    public static final class ConnectorSpec {
        public final String id,label;
        public final int lower,upper;
        public final float x0,z0,x1,z1,halfWidth,length,ux,uz;
        public final boolean stairs;
        ConnectorSpec(String id,String label,int lower,int upper,float x0,float z0,float x1,float z1,float halfWidth,boolean stairs){
            this.id=id;this.label=label;this.lower=lower;this.upper=upper;this.x0=x0;this.z0=z0;this.x1=x1;this.z1=z1;
            this.halfWidth=halfWidth;this.stairs=stairs;
            length=(float)Math.hypot(x1-x0,z1-z0);ux=(x1-x0)/length;uz=(z1-z0)/length;
            if(x0!=x1&&z0!=z1)throw new IllegalArgumentException("shaft partition requires axis-aligned connector");
        }
        public float along(float x,float z){return (x-x0)*ux+(z-z0)*uz;}
        public float lateral(float x,float z){return (x-x0)*uz-(z-z0)*ux;}
        public float height(float d){return lower*6f+(upper-lower)*6f*Math.max(0f,Math.min(1f,d/length));}
        public float[] shaft(){
            float clearance=halfWidth+0.10f;
            return new float[]{Math.min(x0,x1)-Math.abs(uz)*clearance,Math.min(z0,z1)-Math.abs(ux)*clearance,
                Math.max(x0,x1)+Math.abs(uz)*clearance,Math.max(z0,z1)+Math.abs(ux)*clearance};
        }
    }
    private static final ConnectorSpec[] CONNECTORS={
        new ConnectorSpec("west_ramp","West service ramp",0,1,-10.5f,-25f,-10.5f,-7f,1.5f,false),
        new ConnectorSpec("east_stairs","East maintenance stair",0,1,24.5f,-24f,24.5f,-7f,1.25f,true),
        new ConnectorSpec("crown_stairs","Crown access stair",1,2,2.3f,3f,2.3f,16.5f,1.3f,true),
        new ConnectorSpec("foundry_ramp","Foundry intake incline",0,1,42f,-11f,56f,-11f,1.5f,false),
        new ConnectorSpec("nursery_ramp","Nursery root ramp",0,1,-17f,50f,-17f,66f,1.5f,false),
        new ConnectorSpec("nursery_stairs","Canopy gallery stair",1,2,16f,58f,16f,74f,1.4f,true)
    };
    public static ConnectorSpec[] connectors(){return CONNECTORS.clone();}
    /** Subtract rectangle interiors; shared edges remain closed landing seams.
     * The result also eliminates overlapping coplanar deck faces (z-fighting).
     */
    private static void rect(List<float[]> out,float x1,float z1,float x2,float z2){
        if(x2-x1>0.00001f&&z2-z1>0.00001f)out.add(new float[]{x1,z1,x2,z2});
    }
    private static List<float[]> subtract(List<float[]> in,float[] cut){
        List<float[]> out=new ArrayList<>();
        for(float[] p:in){
            float x1=Math.max(p[0],cut[0]),z1=Math.max(p[1],cut[1]);
            float x2=Math.min(p[2],cut[2]),z2=Math.min(p[3],cut[3]);
            if(x2<=x1||z2<=z1){out.add(p);continue;}
            rect(out,p[0],p[1],x1,p[3]);rect(out,x2,p[1],p[2],p[3]);
            rect(out,x1,p[1],x2,z1);rect(out,x1,z2,x2,p[3]);
        }
        return out;
    }
    private static float[][][] buildDecks(){
        float[][][] result=new float[FLOORS][][];
        for(int f=0;f<FLOORS;f++){
            List<float[]> unique=new ArrayList<>();
            for(float[] raw:RAW_DECKS[f]){
                List<float[]> pieces=new ArrayList<>();pieces.add(raw);
                for(ConnectorSpec c:CONNECTORS)if(c.upper==f)pieces=subtract(pieces,c.shaft());
                for(float[] existing:unique)pieces=subtract(pieces,existing);
                unique.addAll(pieces);
            }
            result[f]=unique.toArray(new float[0][]);
        }
        return result;
    }
    /** Remove unsupported wall portions crossing a shaft, not its jambs. */
    private static List<float[]> cutWall(List<float[]> in,float[] cut){
        List<float[]> out=new ArrayList<>();
        for(float[] w:in){
            boolean vertical=w[0]==w[2];int along=vertical?1:0,side=vertical?0:1;
            float s=w[side];
            if(s<=cut[side]||s>=cut[side+2]){out.add(w);continue;}
            float lo=Math.max(w[along],cut[along]),hi=Math.min(w[along+2],cut[along+2]);
            if(hi<=lo){out.add(w);continue;}
            if(w[along]<lo){float[] a=w.clone();a[along+2]=lo;out.add(a);}
            if(hi<w[along+2]){float[] b=w.clone();b[along]=hi;out.add(b);}
        }
        return out;
    }
    private static float[][][] buildWalls(){
        float[][][] result=new float[FLOORS][][];
        for(int f=0;f<FLOORS;f++){
            List<float[]> walls=new ArrayList<>();
            for(float[] raw:RAW_WALLS[f])walls.add(raw);
            for(ConnectorSpec c:CONNECTORS)if(c.upper==f)walls=cutWall(walls,c.shaft());
            result[f]=walls.toArray(new float[0][]);
        }
        return result;
    }
    private static final float[][][] DECKS=buildDecks(),WALLS=buildWalls();
    public static float[][] originalDecks(int floor){return copy(RAW_DECKS[floor]);}
    public static boolean shaftInterior(float x,float z,int floor){
        for(ConnectorSpec c:CONNECTORS)if(c.upper==floor){
            float[] s=c.shaft();if(x>s[0]&&x<s[2]&&z>s[1]&&z<s[3])return true;
        }
        return false;
    }
    // Snapshot copies are only needed once when authoring renderer geometry.
    private static float[][] copy(float[][] data) {
        float[][] out=new float[data.length][];
        for(int i=0;i<data.length;i++)out[i]=data[i].clone();
        return out;
    }
    public static float[][] decks(int floor) { return copy(DECKS[floor]); }
    public static float[][] walls(int floor) { return copy(WALLS[floor]); }
    public static boolean supported(float x,float z,int floor) {
        if(floor<0 || floor>=FLOORS || !Float.isFinite(x)||!Float.isFinite(z))return false;
        for(float[] p:DECKS[floor]) if(x>=p[0]&&x<=p[2]&&z>=p[1]&&z<=p[3])return true;
        return false;
    }
    public static boolean blocked(float x,float z,int floor,float radius) {
        if(!supported(x,z,floor)||!supported(x-radius,z,floor)||!supported(x+radius,z,floor)||
           !supported(x,z-radius,floor)||!supported(x,z+radius,floor))return true;
        return wallBlocked(x,z,floor,radius)||connectorBaseBlocked(x,z,floor,radius);
    }
    public static boolean wallBlocked(float x,float z,int floor,float radius){
        if(floor<0||floor>=FLOORS)return true;
        final float rr=radius*radius;
        for(float[] w:WALLS[floor]) {
            float dx=x-Math.max(w[0],Math.min(w[2],x));
            float dz=z-Math.max(w[1],Math.min(w[3],z));
            if(dx*dx+dz*dz<rr)return true;
        }
        return false;
    }
    /** Solid enclosed stair/ramp base. The only open boundary is the foot;
     * the player can approach it without colliding with an invisible lip. */
    public static boolean connectorBaseBlocked(float x,float z,int floor,float radius){
        for(ConnectorSpec c:CONNECTORS)if(c.lower==floor){
            float d=c.along(x,z);
            if(d<=0f||d>=c.length+radius)continue;
            float side=Math.max(0f,Math.abs(c.lateral(x,z))-c.halfWidth);
            float rear=Math.max(0f,d-c.length);
            if(side*side+rear*rear<radius*radius)return true;
        }
        return false;
    }
    private static float pointSegmentDistance2(float px,float pz,float ax,float az,float bx,float bz){
        float dx=bx-ax,dz=bz-az,len=dx*dx+dz*dz;
        float t=len==0f?0f:Math.max(0f,Math.min(1f,((px-ax)*dx+(pz-az)*dz)/len));
        float x=px-(ax+t*dx),z=pz-(az+t*dz);
        return x*x+z*z;
    }
    /** Continuous swept player cylinder against the actual wall planes, including
     * their endpoints. Clip the sweep to the wall's vertical extent first. */
    public static boolean sweptWallBlocked(float x,float z,float xx,float zz,float feet,float nextFeet,float radius,float bodyHeight){
        final float rr=radius*radius,dh=nextFeet-feet;
        for(int f=0;f<FLOORS;f++){
            float bottom=f*6f-bodyHeight,top=f*6f+4f;
            if(Math.min(feet,nextFeet)>top||Math.max(feet,nextFeet)<bottom)continue;
            float a=0f,b=1f;
            if(dh!=0f){
                float t0=(bottom-feet)/dh,t1=(top-feet)/dh;
                a=Math.max(a,Math.min(t0,t1));b=Math.min(b,Math.max(t0,t1));
                if(a>b)continue;
            }
            float ax=x+(xx-x)*a,az=z+(zz-z)*a,bx=x+(xx-x)*b,bz=z+(zz-z)*b;
            for(float[] w:WALLS[f]){
                if(Math.max(ax,bx)+radius<w[0]||Math.min(ax,bx)-radius>w[2]||
                   Math.max(az,bz)+radius<w[1]||Math.min(az,bz)-radius>w[3])continue;
                // A running segment can cross a wall even when both endpoints are clear.
                if(w[0]==w[2]&&bx!=ax){
                    float t=(w[0]-ax)/(bx-ax);
                    if(t>=0f&&t<=1f){float at=az+t*(bz-az);if(at>=w[1]&&at<=w[3])return true;}
                }else if(w[1]==w[3]&&bz!=az){
                    float t=(w[1]-az)/(bz-az);
                    if(t>=0f&&t<=1f){float at=ax+t*(bx-ax);if(at>=w[0]&&at<=w[2])return true;}
                }
                if(pointSegmentDistance2(ax,az,w[0],w[1],w[2],w[3])<rr||
                   pointSegmentDistance2(bx,bz,w[0],w[1],w[2],w[3])<rr||
                   pointSegmentDistance2(w[0],w[1],ax,az,bx,bz)<rr||
                   pointSegmentDistance2(w[2],w[3],ax,az,bx,bz)<rr)return true;
            }
        }
        return false;
    }
    // Assign the midpoint of a causeway to its destination; no teleport or map load.
    public static int district(float x,float z) { return x>=36f?1:z>=36f?2:0; }
}
