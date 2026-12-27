package com.example.engine;

/**
 * A continuous procedural lattice. The same indexed mesh bends through
 * angular, arcuate and helical poses; there are no discrete joint objects.
 * Geometry is a visual envelope only, not a replacement for NPC collision.
 */
public final class Morphogenesis {
    private Morphogenesis() {}
    public static final int STATIONS = 9;
    public static final int SIDES = 6;
    public static final int VERTICES = STATIONS * SIDES;
    public static final float BOUND = 1.8f;
    public static final float DETAIL_DISTANCE = 15f;
    private static final float PI = (float) Math.PI;
    private static final float TAU = 2f * PI;
    private static final float THIRD = TAU / 3f;
    private static final float[] FOLD = {-0.32f, 0.54f, -0.56f, 0.52f, -0.28f};
    private static final int[] RAIL_FINE = rails(1), RAIL_COARSE = rails(2);
    private static final int[] WEB_FINE = web(1), WEB_COARSE = web(2);

    public static String formName(int variant) {
        switch (Math.floorMod(variant,3)) {
            case 0: return "Fold";
            case 1: return "Arc";
            default: return "Coil";
        }
    }
    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float smooth(float v) { float t=clamp(v); return t*t*(3f-2f*t); }
    private static float lerp(float a,float b,float t) { return a+(b-a)*t; }
    private static float sin(float x) { return (float)Math.sin(x); }
    private static float cos(float x) { return (float)Math.cos(x); }
    private static float wrap(float x) { return x - TAU * (float)Math.floor(x / TAU); }
    private static float approach(float a,float b,float limit) {
        return a + Math.max(-limit, Math.min(limit, b-a));
    }

    /** All motion is driven by game ticks, including deformation, form changes,
     * alert extension and heading. Freeze leaves every field bit-identical. */
    public static final class State {
        private float phase, cycle, alert, heading;
        public State(int variant,int seed) {
            int v=Math.floorMod(variant,3);
            cycle=v*THIRD;
            phase=Math.floorMod(seed,1024)*TAU/1024f;
            heading=Math.floorMod(seed/1024,1024)*TAU/1024f;
        }
        public float phase() { return phase; }
        public float cycle() { return cycle; }
        public float alert() { return alert; }
        public float heading() { return heading; }
        public void advance(float dt,float timeScale,boolean alerted,float dx,float dz) {
            if(!(dt>0f) || !(timeScale>0f)) return;
            final float elapsed=dt*clamp(timeScale);
            alert=approach(alert,alerted?1f:0f,elapsed*1.9f);
            phase=wrap(phase+elapsed*(0.88f+alert*0.66f));
            cycle=wrap(cycle+elapsed*(0.26f+alert*0.10f));
            if(dx*dx+dz*dz>0.000001f) {
                float target=(float)Math.atan2(dx,dz);
                float delta=(float)Math.atan2(Math.sin(target-heading),Math.cos(target-heading));
                heading=wrap(heading+Math.max(-elapsed*3.4f,Math.min(elapsed*3.4f,delta)));
            }
        }
    }

    private static int[] rails(int step) {
        int[] a=new int[((STATIONS-1)/step)*SIDES*2];
        int n=0;
        for(int r=0;r<STATIONS-1;r+=step) for(int side=0;side<SIDES;side++) {
            a[n++]=r*SIDES+side; a[n++]=(r+step)*SIDES+side;
        }
        return a;
    }
    private static int[] web(int step) {
        // Staggered diagonal membrane, not rigid hoops at the articulation.
        // Transverse crosslinks exist only at the tapered tips.
        int[] a=new int[(((STATIONS-1)/step)*(SIDES/2)+2*SIDES)*2];
        int n=0;
        for(int r=0;r<STATIONS-1;r+=step) {
            int parity=(r/step)&1;
            for(int side=parity;side<SIDES;side+=2) {
                a[n++]=r*SIDES+side;
                a[n++]=(r+step)*SIDES+(side+(parity==0?1:SIDES-1))%SIDES;
            }
        }
        for(int r:new int[]{0,STATIONS-1}) for(int side=0;side<SIDES;side++) {
            a[n++]=r*SIDES+side; a[n++]=r*SIDES+(side+1)%SIDES;
        }
        return a;
    }
    private static int[] edgeSet(boolean fine,boolean membrane) {
        return membrane?(fine?WEB_FINE:WEB_COARSE):(fine?RAIL_FINE:RAIL_COARSE);
    }
    public static int edgeCount(boolean fine,boolean membrane) { return edgeSet(fine,membrane).length/2; }
    public static int edgeVertex(boolean fine,boolean membrane,int edge,int end) {
        return edgeSet(fine,membrane)[edge*2+end];
    }

    private static void center(int form,float u,float phase,float alert,float[] out) {
        final float stretch=1f+alert*0.12f;
        final float y, x, z;
        if(form==0) {
            // Four connected straight portions can bend at sharp angles.
            float k=(u+1f)*2f;
            int i=Math.min(3,(int)k);
            float bend=lerp(FOLD[i],FOLD[i+1],k-i);
            x=bend*(0.86f+0.15f*sin(phase));
            y=u*0.91f*stretch;
            z=0.20f*sin(u*PI+phase)+u*alert*0.18f;
        } else if(form==1) {
            // A horizontal, gradually arching serpentine body.
            x=0.44f*sin(u*2.6f+phase);
            y=0.37f*cos(u*PI)+0.19f*sin(u*PI+phase);
            z=u*1.04f*stretch;
        } else {
            // A vertical moving helix with no hard links.
            float angle=u*PI*1.28f+phase;
            float radius=0.37f+0.075f*sin(phase*2f+u*2.6f);
            x=radius*cos(angle);
            y=u*0.91f*stretch;
            z=radius*sin(angle)+u*alert*0.16f;
        }
        out[0]=x; out[1]=y; out[2]=z;
    }

    /** Scratch arrays live in the renderer, not in each frame. Local vertices
     * are oriented to the movement heading and remain inside a small envelope. */
    public static final class Mesh {
        private final float[] centers=new float[STATIONS*3];
        private final float[] source=new float[3], target=new float[3];
        public final float[] xyz=new float[VERTICES*3];
        public void build(State state) {
            float phase=state.phase(), cycle=state.cycle(), alert=state.alert();
            int form=Math.min(2,(int)(cycle/THIRD));
            float fraction=(cycle-form*THIRD)/THIRD;
            // Hold a coherent silhouette, then migrate continuously to the next.
            float mix=smooth((fraction-0.22f)/0.78f);
            for(int r=0;r<STATIONS;r++) {
                float u=2f*r/(STATIONS-1)-1f;
                center(form,u,phase,alert,source);
                center((form+1)%3,u,phase,alert,target);
                for(int j=0;j<3;j++) centers[r*3+j]=lerp(source[j],target[j],mix);
            }
            float ch=cos(state.heading()), sh=sin(state.heading());
            // Regularize the cross-section frame toward the smoothly blended
            // longitudinal axis. A strongly folded centerline can otherwise
            // align with X and make a tangent-only frame flip at an inflection.
            float arcWeight=lerp(form==1?1f:0f,(form+1)%3==1?1f:0f,mix);
            for(int r=0;r<STATIONS;r++) {
                int a=Math.max(0,r-1)*3, b=Math.min(STATIONS-1,r+1)*3;
                float tx=centers[b]-centers[a];
                float ty=centers[b+1]-centers[a+1]+0.85f*(1f-arcWeight);
                float tz=centers[b+2]-centers[a+2]+0.85f*arcWeight;
                float len=(float)Math.sqrt(tx*tx+ty*ty+tz*tz);
                if(len<0.00001f) { tx=0;ty=1;tz=0;len=1; }
                tx/=len; ty/=len; tz/=len;
                // Project a common transverse reference onto the tangent plane.
                // The regularized axis prevents the reference from becoming singular.
                float nx=1f-tx*tx, ny=-tx*ty, nz=-tx*tz;
                len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
                if(len<0.00001f) { nx=0;ny=1;nz=0;len=1; }
                nx/=len; ny/=len; nz/=len;
                float bx=ty*nz-tz*ny, by=tz*nx-tx*nz, bz=tx*ny-ty*nx;
                float f=r/(float)(STATIONS-1), u=2f*f-1f;
                float radius=(0.045f+0.30f*sin(PI*f))*(1f+0.11f*sin(phase*2f+u*4f));
                float twist=phase+u*(1.0f+0.55f*sin(phase))+0.22f*sin(phase+u*5f);
                float elliptical=0.70f+0.22f*sin(phase+u*2f);
                for(int j=0;j<SIDES;j++) {
                    float angle=twist+j*TAU/SIDES;
                    float s=sin(angle)*radius*elliptical, c=cos(angle)*radius;
                    float x=centers[r*3]+nx*c+bx*s;
                    float y=centers[r*3+1]+ny*c+by*s;
                    float z=centers[r*3+2]+nz*c+bz*s;
                    int v=(r*SIDES+j)*3;
                    xyz[v]=x*ch+z*sh; xyz[v+1]=y; xyz[v+2]=-x*sh+z*ch;
                }
            }
        }
    }
}
