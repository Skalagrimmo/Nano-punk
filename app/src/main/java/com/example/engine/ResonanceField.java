package com.example.engine;

/** Transient, bounded deck-local vibration stimuli. No audio capture or per-frame geometry. */
public final class ResonanceField {
    public static final float DEVICE_DELAY=1.2f, DEVICE_COOLDOWN=12f;
    private static final int CAPACITY=12;
    public static final class Event {
        public final long serial;
        public final int floor;
        public final float x,z,radius;
        private final float expires;
        private Event(long serial,int floor,float x,float z,float radius,float expires){
            this.serial=serial;this.floor=floor;this.x=x;this.z=z;this.radius=radius;this.expires=expires;
        }
    }
    public static final class Device {
        public final String id;
        public final int floor;
        public final float x,z;
        public Device(String id,int floor,float x,float z){this.id=id;this.floor=floor;this.x=x;this.z=z;}
    }
    private static final Device[] DEVICES={
        new Device("resonator_genesis_plaza",0,18,19),
        new Device("resonator_genesis_terrace",1,12,2),
        new Device("resonator_foundry_bay",0,60,-20),
        new Device("resonator_foundry_gantry",1,72,8),
        new Device("resonator_nursery_atrium",0,14,66),
        new Device("resonator_nursery_canopy",2,-16,66)
    };
    public static Device[] devices(){return DEVICES.clone();}
    public static boolean isDevice(String id){return deviceIndex(id)>=0;}
    private static int deviceIndex(String id){
        for(int i=0;i<DEVICES.length;i++)if(DEVICES[i].id.equals(id))return i;
        return -1;
    }
    private final Event[] events=new Event[CAPACITY];
    private final float[] pending=new float[DEVICES.length], ready=new float[DEVICES.length], power=new float[DEVICES.length];
    private long serial;
    private int next;
    private float time;
    public void reset(){
        java.util.Arrays.fill(events,null);java.util.Arrays.fill(pending,0);
        java.util.Arrays.fill(ready,0);java.util.Arrays.fill(power,0);
        time=0;next=0;serial=0;
    }
    public static float sensitivity(int variant){return variant==1?1.25f:variant==2?.8f:1f;}
    public static float stepRadius(float movement,float coherence){
        return damp(2f+5f*Math.min(1f,Math.max(0f,movement)),coherence);
    }
    public static float damp(float radius,float coherence){
        return radius*(1f-Math.max(0f,Math.min(1f,coherence)));
    }
    public long emit(int floor,float x,float z,float radius,float lifetime){
        if(radius<.5f||lifetime<=0f||!DistrictPlan.supported(x,z,floor))return serial;
        Event event=new Event(++serial,floor,x,z,radius,time+lifetime);
        events[next]=event;next=(next+1)%CAPACITY;
        return serial;
    }
    public boolean arm(String id,float coherence){
        int i=deviceIndex(id);
        if(i<0||ready[i]>time)return false;
        pending[i]=time+DEVICE_DELAY;ready[i]=time+DEVICE_COOLDOWN;
        power[i]=damp(19f,coherence);
        return true;
    }
    public float remaining(String id){int i=deviceIndex(id);return i<0?0:Math.max(0,ready[i]-time);}
    public boolean armed(String id){int i=deviceIndex(id);return i>=0&&pending[i]>0;}
    public void tick(float dt){
        if(!(dt>0))return;
        time+=dt;
        for(int i=0;i<DEVICES.length;i++)if(pending[i]>0&&time>=pending[i]){
            Device d=DEVICES[i];pending[i]=0;
            emit(d.floor,d.x,d.z,power[i],2.2f);
        }
    }
    /** Same supported deck only. A partition attenuates vibration; a void isolates it. */
    public static float transmission(int floor,float x,float z,float xx,float zz){
        return transmission(floor,x,z,xx,zz,null);
    }
    public static float transmission(int floor,float x,float z,float xx,float zz,GenesisCollision.Obstacle obstacle){
        if(!DistrictPlan.supported(x,z,floor)||!DistrictPlan.supported(xx,zz,floor))return 0;
        int n=Math.max(1,(int)Math.ceil(Math.hypot(xx-x,zz-z)/.45f));
        for(int i=1;i<n;i++){
            float t=i/(float)n;
            if(!DistrictPlan.supported(x+(xx-x)*t,z+(zz-z)*t,floor))return 0;
        }
        float y=DistrictPlan.height(floor);
        return (DistrictPlan.sweptWallBlocked(x,z,xx,zz,y,y,.12f,1.4f)||
            (obstacle!=null&&obstacle.blocks(x,z,xx,zz,y,y,.12f,1.4f)))?.42f:1f;
    }
    public Event listen(int floor,float x,float z,int variant,long after){
        return listen(floor,x,z,variant,after,null);
    }
    public Event listen(int floor,float x,float z,int variant,long after,GenesisCollision.Obstacle obstacle){
        Event best=null;float bestScore=0;
        for(Event e:events){
            if(e==null||e.serial<=after||e.expires<=time||floor!=e.floor)continue;
            float radius=e.radius*sensitivity(variant),dx=e.x-x,dz=e.z-z,d2=dx*dx+dz*dz;
            if(d2>=radius*radius)continue;
            radius*=transmission(floor,x,z,e.x,e.z,obstacle);
            if(radius<=0||d2>=radius*radius)continue;
            float score=radius-(float)Math.sqrt(d2);
            if(score>bestScore||(score==bestScore&&best!=null&&e.serial>best.serial)){best=e;bestScore=score;}
        }
        return best;
    }
}
