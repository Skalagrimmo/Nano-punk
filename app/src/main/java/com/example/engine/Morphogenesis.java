package com.example.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Three continuously deforming, connected visual families, with independent
 * indexed topologies. Geometry does not replace the shared movement collider. */
public final class Morphogenesis {
    private Morphogenesis(){}
    public static final int FORMS=3, VERTICES=56;
    public static final float BOUND=2.4f, DETAIL_DISTANCE=15f;
    private static final float PI=(float)Math.PI, TAU=2f*PI;
    private static final int[] COUNTS={46,56,54};
    private static final int[][][][] EDGES=buildEdges();
    private static float clamp(float x){return Math.max(0f,Math.min(1f,x));}
    private static float sin(float x){return (float)Math.sin(x);}
    private static float cos(float x){return (float)Math.cos(x);}
    private static float wrap(float x){return x-TAU*(float)Math.floor(x/TAU);}
    private static float approach(float a,float b,float max){return a+Math.max(-max,Math.min(max,b-a));}
    public static String formName(int v){return new String[]{"Fold","Arc","Coil"}[Math.floorMod(v,FORMS)];}
    public static String description(int v){return new String[]{"Articulated crawler","Radial hovering crown","Contracting ring"}[Math.floorMod(v,FORMS)];}

    /** Shape family is stable; cycle changes articulation within that family. */
    public static final class State {
        private final int variant;
        private float phase,cycle,alert,heading,motion;
        public State(int variant,int seed){
            this.variant=Math.floorMod(variant,FORMS);
            cycle=this.variant*(TAU/3f);
            phase=Math.floorMod(seed,1024)*TAU/1024f;
            heading=Math.floorMod(seed/1024,1024)*TAU/1024f;
        }
        public int variant(){return variant;}
        public float phase(){return phase;}
        public float cycle(){return cycle;}
        public float alert(){return alert;}
        public float heading(){return heading;}
        public float motion(){return motion;}
        public void sweep(float dt,float scale){
            if(dt>0f&&scale>0f)heading=wrap(heading+dt*clamp(scale)*(variant==1?.90f:.62f));
        }
        public void advance(float dt,float timeScale,boolean alerted,float dx,float dz){
            if(!(dt>0f)||!(timeScale>0f))return;
            float elapsed=dt*clamp(timeScale);
            alert=approach(alert,alerted?1f:0f,elapsed*1.9f);
            motion=approach(motion,clamp((float)Math.hypot(dx,dz)/Math.max(.001f,dt*1.3f)),elapsed*3.6f);
            phase=wrap(phase+elapsed*(.88f+alert*.66f));
            cycle=wrap(cycle+elapsed*(.26f+alert*.10f));
            if(dx*dx+dz*dz>1e-6f){
                float target=(float)Math.atan2(dx,dz);
                float delta=(float)Math.atan2(Math.sin(target-heading),Math.cos(target-heading));
                heading=wrap(heading+Math.max(-elapsed*3.4f,Math.min(elapsed*3.4f,delta)));
            }
        }
    }
    private static void link(List<Integer> list,int a,int b){list.add(a);list.add(b);}
    private static int[] pack(List<Integer> list){return list.stream().mapToInt(Integer::intValue).toArray();}
    private static int[][][][] buildEdges(){
        int[][][][] out=new int[FORMS][2][2][];
        for(int v=0;v<FORMS;v++)for(int lod=0;lod<2;lod++){
            boolean fine=lod==1;
            List<Integer> rails=new ArrayList<>(),web=new ArrayList<>();
            if(v==0){
                // Diamond torso + four two-railed limbs. The angular bends
                // are part of continuous ribbons, not visible hinged objects.
                for(int i=2;i<6;i++){link(rails,0,i);link(rails,1,i);}
                for(int i=2;i<6;i++)link(web,i,2+(i-1)%4);
                for(int leg=0;leg<4;leg++){
                    int start=6+leg*10;
                    link(rails,2+(leg%2==0?0:2),start);
                    link(rails,2+(leg<2?1:3),start+1);
                    int[] stages=fine?new int[]{0,1,2,3,4}:new int[]{0,2,4};
                    for(int k=0;k<stages.length-1;k++){
                        int a=start+stages[k]*2,b=start+stages[k+1]*2;
                        link(rails,a,b);link(rails,a+1,b+1);
                        if(fine||k==0)link(web,a+(k&1),b+1-(k&1));
                    }
                    link(web,start+8,start+9);
                }
            }else if(v==1){
                // Eight-vertex crystalline nucleus, six broad radial petals.
                for(int i=0;i<6;i++){
                    int r=2+i;
                    link(rails,0,r);link(rails,1,r);link(web,r,2+(i+1)%6);
                    int start=8+i*8;
                    link(rails,r,start);link(rails,r,start+1);
                    int[] stages=fine?new int[]{0,1,2,3}:new int[]{0,2,3};
                    for(int k=0;k<stages.length-1;k++){
                        int a=start+2*stages[k],b=start+2*stages[k+1];
                        link(rails,a,b);link(rails,a+1,b+1);
                        if(fine||k==0)link(web,a+(k&1),b+1-(k&1));
                    }
                    link(web,start+6,start+7);
                }
            }else{
                // Nine stations around an open, flexing vertical ring.
                int step=fine?1:2;
                for(int r=0;r<8;r+=step)for(int j=0;j<6;j++){
                    link(rails,r*6+j,(r+step)*6+j);
                    if(j%2==0)link(web,r*6+j,(r+step)*6+(j+1)%6);
                }
                for(int r:new int[]{0,8})for(int j=0;j<6;j++)link(web,r*6+j,r*6+(j+1)%6);
            }
            out[v][lod][0]=pack(rails);out[v][lod][1]=pack(web);
        }
        return out;
    }
    private static int[] set(int variant,boolean fine,boolean web){return EDGES[Math.floorMod(variant,FORMS)][fine?1:0][web?1:0];}
    public static int vertexCount(int v){return COUNTS[Math.floorMod(v,FORMS)];}
    public static int edgeCount(int v,boolean fine,boolean web){return set(v,fine,web).length/2;}
    public static int edgeVertex(int v,boolean fine,boolean web,int e,int end){return set(v,fine,web)[2*e+end];}
    public static int maxEdgeCount(boolean fine,boolean web){
        int max=0;for(int v=0;v<FORMS;v++)max=Math.max(max,edgeCount(v,fine,web));return max;
    }
    private static final boolean[][][] USED=used();
    private static boolean[][][] used(){
        boolean[][][] a=new boolean[FORMS][2][VERTICES];
        for(int v=0;v<FORMS;v++)for(int f=0;f<2;f++)for(int[] edges:EDGES[v][f])for(int n:edges)a[v][f][n]=true;
        return a;
    }
    public static boolean used(int v,boolean fine,int vertex){return USED[Math.floorMod(v,FORMS)][fine?1:0][vertex];}

    public static final class Mesh {
        public final float[] xyz=new float[VERTICES*3];
        private float ch,sh;
        private void put(int i,float x,float y,float z){xyz[i*3]=x*ch+z*sh;xyz[i*3+1]=y;xyz[i*3+2]=-x*sh+z*ch;}
        public void build(State s){
            ch=cos(s.heading());sh=sin(s.heading());Arrays.fill(xyz,0f);
            if(s.variant()==0)fold(s);else if(s.variant()==1)arc(s);else coil(s);
        }
        private void fold(State s){
            float p=s.phase(),a=s.alert(),m=s.motion();
            float breath=.04f*sin(2*p),body=-.26f+breath-.10f*a;
            float stretch=1+.19f*a;
            put(0,0,body+.40f,0);put(1,0,body-.24f,0);
            put(2,.49f,body,0);put(3,0,body,.60f*stretch);
            put(4,-.49f,body,0);put(5,0,body,-.60f*stretch);
            for(int leg=0;leg<4;leg++){
                float sx=leg%2==0?1:-1,sz=leg<2?1:-1;
                float stride=sin(p*4f+((leg==0||leg==3)?0:PI))*m;
                float lift=Math.max(0f,cos(p*4f+((leg==0||leg==3)?0:PI)))*m;
                float bend=.09f*sin(s.cycle()+leg*1.57f);
                for(int k=0;k<5;k++){
                    float x,y,z;
                    if(k==0){x=sx*.33f;y=body;z=sz*.38f*stretch;}
                    else if(k==1){x=sx*(.69f+bend);y=body+.13f;z=sz*.55f;}
                    else if(k==2){x=sx*(1.00f+.13f*a);y=-.48f+.14f*lift;z=sz*.70f+stride*.16f;}
                    else if(k==3){x=sx*(1.05f+.10f*a);y=-1.00f+.25f*lift;z=sz*.82f+stride*.29f;}
                    else{x=sx*(1.03f+.10f*a);y=-1.40f+.40f*lift;z=sz*.84f+stride*.35f;}
                    float w=k==4?.025f:.072f;
                    int i=6+leg*10+k*2;
                    put(i,x-w,y,z);put(i+1,x+w,y,z);
                }
            }
        }
        private void arc(State s){
            float p=s.phase(),a=s.alert(),c=s.cycle();
            float bob=.10f*sin(p*2f),r=.36f+.025f*cos(p*2f);
            put(0,0,bob+.48f,0);put(1,0,bob-.46f,0);
            for(int j=0;j<6;j++){
                float angle=j*TAU/6f+.14f*sin(c);
                float dx=cos(angle),dz=sin(angle),tx=-dz,tz=dx;
                put(2+j,r*dx,bob,r*dz);
                float curl=.20f*sin(p*2f+j*1.047f);
                float raise=(j%2==0?.18f:-.18f)+.18f*sin(c+j);
                for(int k=0;k<4;k++){
                    float u=k/3f,rr=.35f+u*(.79f+.22f*a);
                    float y=bob+u*(raise+.34f*sin(PI*u)+curl*u+.16f*a);
                    if(k==3)y+=j%2==0?.40f:-.30f;
                    float width=.035f+.21f*sin(PI*u)*(1f+.18f*a);
                    float twist=.20f*sin(p+j+u*PI)*u;
                    int i=8+j*8+k*2;
                    put(i,rr*dx+tx*(twist-width),y+.10f*u,rr*dz+tz*(twist-width));
                    put(i+1,rr*dx+tx*(twist+width),y-.10f*u,rr*dz+tz*(twist+width));
                }
            }
        }
        private void coil(State s){
            float phase=s.phase(),a=s.alert(),motion=s.motion();
            float radius=.68f+.11f*sin(s.cycle())+.12f*a;
            float spin=phase*2f;
            for(int k=0;k<9;k++){
                float u=k/8f,angle=(u-.5f)*(5.05f+.44f*a)+spin;
                float rr=radius*(1f+.13f*sin(phase*3f+u*TAU));
                float y=-.24f+rr*cos(angle),z=rr*sin(angle)*(1f+.15f*motion);
                float x=.19f*sin(u*TAU+phase)+.10f*cos(s.cycle()+u*PI);
                float tube=.08f+.17f*sin(PI*u);
                for(int j=0;j<6;j++){
                    float theta=j*TAU/6f+phase+u*PI;
                    float q=tube*sin(theta);
                    put(k*6+j,x+tube*cos(theta),y+q*cos(angle),z+q*sin(angle));
                }
            }
        }
    }
}
