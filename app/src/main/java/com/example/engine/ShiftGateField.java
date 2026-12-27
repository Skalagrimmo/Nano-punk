package com.example.engine;

/** Authored local shutters. The same moving opaque panel supplies collision,
 * sensor occlusion and A* filtering. Nothing is baked into static topology. */
public final class ShiftGateField implements GenesisCollision.Obstacle {
    public static final float HEIGHT=3.6f, TRAVEL=1.1f, GUARD=.72f;
    public static final class Gate {
        public final String id,label,controlA,controlB;
        public final int floor;
        public final float x1,z1,x2,z2,x,z,nx,nz;
        public final boolean initiallyOpen;
        Gate(String id,String label,int floor,float x1,float z1,float x2,float z2,boolean open){
            this.id=id;this.label=label;this.floor=floor;this.x1=x1;this.z1=z1;this.x2=x2;this.z2=z2;
            x=(x1+x2)*.5f;z=(z1+z2)*.5f;nx=x1==x2?1:0;nz=z1==z2?1:0;
            controlA=id+"_a";controlB=id+"_b";initiallyOpen=open;
        }
        public float controlX(int side){return x+side*nx*1.35f;}
        public float controlZ(int side){return z+side*nz*1.35f;}
        public boolean near(float x,float z,float feet){
            float y=DistrictPlan.height(floor);
            return Math.abs(feet-y)<.8f&&x>=x1-GUARD&&x<=x2+GUARD&&z>=z1-GUARD&&z<=z2+GUARD;
        }
    }
    private static final Gate[] GATES={
        new Gate("shift_archive","Archive shutter",0,-22,-14,-18,-14,false),
        new Gate("shift_workshop","Workshop shutter",0,8,-13,8,-9,true),
        new Gate("shift_kiln","Kiln bypass shutter",0,62,-13,62,-6,false),
        new Gate("shift_underworks","Underworks shutter",3,53,-15,57,-15,true),
        new Gate("shift_root","Root gallery shutter",0,-8,64,-8,70,true),
        new Gate("shift_incubator","Incubator shutter",0,12,72,18,72,false)
    };
    private final float[] opening=new float[GATES.length];
    private final boolean[] targetOpen=new boolean[GATES.length];
    private int revision;
    public ShiftGateField(){reset();}
    public static Gate[] gates(){return GATES.clone();}
    public static int count(){return GATES.length;}
    public static Gate gate(int i){return GATES[i];}
    public static int controlIndex(String id){
        for(int i=0;i<GATES.length;i++)if(GATES[i].controlA.equals(id)||GATES[i].controlB.equals(id))return i;
        return -1;
    }
    public void reset(){
        for(int i=0;i<GATES.length;i++){targetOpen[i]=GATES[i].initiallyOpen;opening[i]=targetOpen[i]?1:0;}
        revision++;
    }
    public float opening(int i){return opening[i];}
    public float lower(int i){return DistrictPlan.height(GATES[i].floor)+HEIGHT*opening[i];}
    public float upper(int i){return DistrictPlan.height(GATES[i].floor)+HEIGHT;}
    public boolean targetOpen(int i){return targetOpen[i];}
    public boolean moving(int i){return targetOpen[i]?opening[i]<1f:opening[i]>0f;}
    public boolean passable(int i){return HEIGHT*opening[i]>GenesisCollision.BODY_HEIGHT+.001f;}
    @Override public int revision(){return revision;}
    public interface Occupancy {boolean occupied(Gate gate);}
    /** Refuse to begin closing on a body. If one enters later, safely reopen. */
    public boolean toggle(int i,Occupancy occupancy){
        if(i<0||i>=GATES.length)return false;
        if(targetOpen[i]&&occupancy.occupied(GATES[i]))return false;
        targetOpen[i]=!targetOpen[i];return true;
    }
    /** Return count of safety reversals, for contextual feedback. */
    public int tick(float dt,Occupancy occupancy){
        if(!(dt>0))return 0;
        int reversed=0;
        for(int i=0;i<GATES.length;i++){
            if(!moving(i))continue;
            boolean before=passable(i);
            if(!targetOpen[i]&&occupancy.occupied(GATES[i])){targetOpen[i]=true;reversed++;}
            opening[i]=Math.max(0,Math.min(1,opening[i]+(targetOpen[i]?dt:-dt)/TRAVEL));
            if(before!=passable(i))revision++;
        }
        return reversed;
    }
    /** Segment vs expanded axis-aligned shutter rectangle. Conservative radius
     * at the jamb ends, aligned with the neighbouring permanent walls. */
    @Override public boolean blocks(float x,float z,float xx,float zz,float feet,float nextFeet,float radius,float bodyHeight){
        for(int i=0;i<GATES.length;i++){
            if(opening[i]>=1f)continue;
            Gate g=GATES[i];
            if(Math.max(x,xx)<g.x1-radius||Math.min(x,xx)>g.x2+radius||
               Math.max(z,zz)<g.z1-radius||Math.min(z,zz)>g.z2+radius)continue;
            float bottom=lower(i)-bodyHeight,top=upper(i);
            if(Math.max(feet,nextFeet)<bottom||Math.min(feet,nextFeet)>top)continue;
            float a=0,b=1,dh=nextFeet-feet,dx=xx-x,dz=zz-z;
            if(dh!=0){float p=(bottom-feet)/dh,q=(top-feet)/dh;a=Math.max(a,Math.min(p,q));b=Math.min(b,Math.max(p,q));}
            if(dx!=0){float p=(g.x1-radius-x)/dx,q=(g.x2+radius-x)/dx;a=Math.max(a,Math.min(p,q));b=Math.min(b,Math.max(p,q));}
            else if(x<g.x1-radius||x>g.x2+radius)continue;
            if(dz!=0){float p=(g.z1-radius-z)/dz,q=(g.z2+radius-z)/dz;a=Math.max(a,Math.min(p,q));b=Math.min(b,Math.max(p,q));}
            else if(z<g.z1-radius||z>g.z2+radius)continue;
            if(a<=b)return true;
        }
        return false;
    }
}
