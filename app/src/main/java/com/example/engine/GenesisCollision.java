package com.example.engine;

/** Shared movement policy: real feet height, closed stair bases and continuous
 * wall tests. Independent of Android, so every connector can be exercised on JDK. */
public final class GenesisCollision {
    private GenesisCollision(){}
    /** Optional per-world obstruction overlay; static terrain remains immutable. */
    public interface Obstacle {
        boolean blocks(float x,float z,float xx,float zz,float feet,float nextFeet,float radius,float bodyHeight);
        default int revision(){return 0;}
    }
    public static final float RADIUS=.25f, BODY_HEIGHT=1.65f;
    private static final float EPS=.001f;
    private static final DistrictPlan.ConnectorSpec[] CONNECTORS=DistrictPlan.connectors();
    public static final class Pose {
        public final int floor;
        public final float height;
        public final String connector;
        Pose(int floor,float height,String connector){this.floor=floor;this.height=height;this.connector=connector;}
    }
    private static DistrictPlan.ConnectorSpec find(String id){
        if(id!=null)for(var c:CONNECTORS)if(c.id.equals(id))return c;
        return null;
    }
    private static Pose on(DistrictPlan.ConnectorSpec c,float d){
        return new Pose(d<c.length*.5f?c.lower:c.upper,c.height(d),c.id);
    }
    private static Pose deck(int f){return new Pose(f,DistrictPlan.height(f),null);}
    private static boolean apron(DistrictPlan.ConnectorSpec c,float x,float z){
        return DistrictPlan.supported(x,z,c.upper)&&!DistrictPlan.wallBlocked(x,z,c.upper,RADIUS)&&
            !DistrictPlan.connectorBaseBlocked(x,z,c.upper,RADIUS);
    }
    private static Pose candidate(int floor,DistrictPlan.ConnectorSpec current,float ox,float oz,float x,float z){
        if(current!=null){
            float d=current.along(x,z);
            if(Math.abs(current.lateral(x,z))>current.halfWidth-RADIUS+EPS)return null;
            if(d<=0f||d>=current.length){
                int end=d<=0f?current.lower:current.upper;
                if(!DistrictPlan.blocked(x,z,end,RADIUS))return deck(end);
                if(d>=current.length&&d<=current.length+RADIUS+EPS&&apron(current,x,z))return on(current,d);
                return null;
            }
            return on(current,d);
        }
        for(var c:CONNECTORS){
            if(floor!=c.lower&&floor!=c.upper)continue;
            float old=c.along(ox,oz),next=c.along(x,z);
            float side=Math.abs(c.lateral(x,z)),oldSide=Math.abs(c.lateral(ox,oz));
            // Require approach through the mouth, with the entire player inside the rail span.
            if(side>c.halfWidth-RADIUS+EPS||oldSide>c.halfWidth-RADIUS+EPS)continue;
            if(floor==c.lower&&old<=0f&&next>0f&&next<=c.length)return on(c,next);
            if(floor==c.upper&&old>=c.length-EPS&&next<old&&next>=0f&&
                next<=c.length+RADIUS+EPS&&(next<c.length||apron(c,x,z)))return on(c,next);
        }
        if(DistrictPlan.blocked(x,z,floor,RADIUS))return null;
        return deck(floor);
    }

    /** All callers, including upgrades and dash, take bounded substeps. The
     * proposal is atomic: an obstructed path never changes the caller's pose. */
    public static Pose step(int floor,String connector,float ox,float oz,float x,float z){
        return step(floor,connector,ox,oz,x,z,null);
    }
    public static Pose step(int floor,String connector,float ox,float oz,float x,float z,Obstacle obstacle){
        if(floor<0||floor>=DistrictPlan.FLOORS||!Float.isFinite(ox)||!Float.isFinite(oz)||
            !Float.isFinite(x)||!Float.isFinite(z))return null;
        float distance=(float)Math.hypot(x-ox,z-oz);
        if(distance>DistrictPlan.SPAN*2f)return null;
        int count=Math.max(1,(int)Math.ceil(distance/.10f));
        var current=find(connector);
        if(connector!=null&&current==null)return null;
        Pose pose=current==null?deck(floor):on(current,current.along(ox,oz));
        float px=ox,pz=oz;
        for(int i=1;i<=count;i++){
            float t=i/(float)count,nx=ox+(x-ox)*t,nz=oz+(z-oz)*t;
            Pose next=candidate(pose.floor,current,px,pz,nx,nz);
            if(next==null||DistrictPlan.sweptWallBlocked(px,pz,nx,nz,pose.height,next.height,RADIUS,BODY_HEIGHT)||
                (obstacle!=null&&obstacle.blocks(px,pz,nx,nz,pose.height,next.height,RADIUS,BODY_HEIGHT)))return null;
            // A supported traversal uses the actual elevation, not a floor-index jump.
            pose=next;current=find(pose.connector);px=nx;pz=nz;
        }
        return pose;
    }
}
