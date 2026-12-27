package com.example.engine;

/** Three bounded district networks driven solely by settled source identities.
 * No unlocking order, persistent secondary flags, wall-clock timers, or allocations per tick.
 */
public final class Reconstitution {
    private static final String[] IDS={"source_archive","source_conduit","source_crown",
        "source_kiln","source_relay","source_root","source_canopy"};
    public static final int ALL=127;
    private static final int[] LOCAL={7,24,96};
    private static final int EAST=(1<<1)|(1<<4), NORTH=(1<<2)|(1<<5);
    private final float[] structure=new float[3], power=new float[3], life=new float[3], memory=new float[3];
    public static int bit(String id) {
        for(int i=0;i<IDS.length;i++) if(IDS[i].equals(id)) return 1<<i;
        return 0;
    }
    public static boolean east(int mask){return (mask&EAST)==EAST;}
    public static boolean north(int mask){return (mask&NORTH)==NORTH;}
    private static boolean complete(int mask,int d){return (mask&LOCAL[d])==LOCAL[d];}
    private static float structuralTarget(int mask,int d){
        return complete(mask,d)?1f:0.25f*Integer.bitCount(mask&LOCAL[d])/Integer.bitCount(LOCAL[d]);
    }
    private static float powerTarget(int mask,int d){
        return d==0?((east(mask)?0.5f:0f)+(north(mask)?0.5f:0f)):
            (d==1?east(mask):north(mask))?1f:0f;
    }
    private static float memoryTarget(int mask,int d){return complete(mask,d)&&powerTarget(mask,d)>0f?1f:0f;}
    private static float lifeTarget(int mask,int d){return complete(mask,d)&&east(mask)&&north(mask)?1f:0f;}
    private static float approach(float old,float target,float step){
        return old<target?Math.min(target,old+step):Math.max(target,old-step);
    }
    public void snap(int mask){
        for(int d=0;d<3;d++){
            structure[d]=structuralTarget(mask,d);power[d]=powerTarget(mask,d);
            memory[d]=memoryTarget(mask,d);life[d]=lifeTarget(mask,d);
        }
    }
    public void tick(int mask,float dt){
        if(!Float.isFinite(dt)||dt<=0f)return;
        for(int d=0;d<3;d++){
            float st=structuralTarget(mask,d), pt=powerTarget(mask,d);
            structure[d]=approach(structure[d],st,dt*0.42f);
            power[d]=approach(power[d],pt,dt*0.34f);
            boolean ready=structure[d]>=st&&power[d]>=pt;
            memory[d]=approach(memory[d],ready?memoryTarget(mask,d):memory[d],dt*0.65f);
            life[d]=approach(life[d],ready?lifeTarget(mask,d):life[d],dt*0.28f);
        }
    }
    public float structure(int d){return structure[d];}
    public float power(int d){return power[d];}
    public float life(int d){return life[d];}
    public float memory(int d){return memory[d];}
    public boolean memoryReady(int d){return memory[d]>=1f;}
    public boolean allLiving(){return life[0]>=1f&&life[1]>=1f&&life[2]>=1f;}
    public String stage(int d){
        if(life[d]>=1f)return "LIVING";
        if(life[d]>0f)return "GERMINATING";
        if(power[d]>0.01f)return "LINKED";
        if(structure[d]>=1f)return "STRUCTURED";
        return structure[d]>0.01f?"RECONSTRUCTING":"DORMANT";
    }
    private static float smooth(float t){
        t=Math.max(0f,Math.min(1f,t));return t*t*(3f-2f*t);
    }
    public static float eastWeight(float x){return smooth((x-32f)/8f);}
    public static float northWeight(float z){return smooth((z-32f)/8f);}
    public float baseline(int d){return 0.70f*structure[d]+0.19f*power[d]+0.11f*life[d];}
    private static float blend(float[] field,float x,float z){
        // Four metre ramps on either side of the district boundary. No popping
        // when a player walks continuously across the two physical causeways.
        float e=eastWeight(x),n=northWeight(z);
        return field[0]*(1f-e)*(1f-n)+field[1]*e+field[2]*(1f-e)*n;
    }
    public float baselineAt(float x,float z){
        float e=eastWeight(x),n=northWeight(z);
        return baseline(0)*(1f-e)*(1f-n)+baseline(1)*e+baseline(2)*(1f-e)*n;
    }
    public float carrierAt(float x,float z){return blend(power,x,z);}
    /** Stable identity, distinct pursuit styles. Existing pulse still multiplies
     * all locomotion/deformation by the same 0.35 and freezes all profiles. */
    public enum Sentinel {
        FOLD(1.82f,3.6f,0.90f,0.48f,0xF09B79),
        ARC(1.35f,2.7f,1.20f,0.25f,0xD695F3),
        COIL(2.15f,3.05f,0.78f,0.65f,0xE977A5);
        public final float patrol,pursuit,detection,susceptibility;
        public final int color;
        Sentinel(float patrol,float pursuit,float detection,float susceptibility,int color){
            this.patrol=patrol;this.pursuit=pursuit;this.detection=detection;
            this.susceptibility=susceptibility;this.color=color;
        }
        public float speed(boolean alert,float coherence){
            return (alert?pursuit:patrol)*(1f-susceptibility*Math.max(0f,Math.min(1f,coherence)));
        }
    }
    private static final Sentinel[] CLASSES=Sentinel.values();
    public static Sentinel sentinel(int variant){return CLASSES[Math.floorMod(variant,3)];}
}
