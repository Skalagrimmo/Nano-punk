package com.example.ui.render;

import com.example.engine.LatticeGuide;
import com.example.engine.SurfacePlan;

/** Spectral response of the material itself. The guide/guard hierarchy is
 * independent of restoration state. All color lookup is view-independent;
 * no lamps, shadow maps, screen flashes, or extra raster pass. */
public final class LatticeLighting {
    private LatticeLighting(){}
    private static float clamp(float t){return Math.max(0f,Math.min(1f,t));}
    private static float smooth(float t){t=clamp(t);return t*t*(3f-2f*t);}
    private static int mix(int a,int b,float t){
        t=clamp(t);
        int r=Math.round(((a>>16)&255)*(1f-t)+((b>>16)&255)*t);
        int g=Math.round(((a>>8)&255)*(1f-t)+((b>>8)&255)*t);
        int bl=Math.round((a&255)*(1f-t)+(b&255)*t);
        return 0xff000000|(r<<16)|(g<<8)|bl;
    }
    // Pale mineral/copper/living chlorophyll; blend across physical causeways.
    private static int spectral(int a,int b,int c,float east,float north){
        float e=clamp(east),n=Math.min(1f-e,clamp(north)),g=1f-e-n;
        int r=Math.round(((a>>16)&255)*g+((b>>16)&255)*e+((c>>16)&255)*n);
        int gg=Math.round(((a>>8)&255)*g+((b>>8)&255)*e+((c>>8)&255)*n);
        int bl=Math.round((a&255)*g+(b&255)*e+(c&255)*n);
        return 0xff000000|(r<<16)|(gg<<8)|bl;
    }
    // DECK, X-facing wall, Z-facing wall, step top, riser, solid base.
    private static final int[] DARK={0x3c3849,0x493c50,0x3b3046,0x56505c,0x393243,0x292532};
    private static final int[] GENESIS={0x45636a,0x45525e,0x35434d,0x668b8c,0x3b5960,0x27373e};
    private static final int[] FOUNDRY={0x685942,0x625344,0x493e36,0x9a8059,0x5c4e3b,0x393129};
    private static final int[] NURSERY={0x46674e,0x3c5148,0x314039,0x6d946d,0x3f5c46,0x293c31};
    public static int orderedFace(int role,float east,float north){
        int k=Math.max(0,Math.min(DARK.length-1,role));
        return spectral(GENESIS[k],FOUNDRY[k],NURSERY[k],east,north);
    }
    public static int face(int role,int ordered,float stable,float front,float emission,float guide,float distance){
        int k=Math.max(0,Math.min(DARK.length-1,role));
        float s=clamp(stable);
        int c=mix(DARK[k],ordered,s);
        // An advancing conversion front makes the old material incandescent.
        boolean walk=k==SurfacePlan.DECK||k==SurfacePlan.RAMP;
        c=mix(c,0xe4ba83,clamp(front)*(walk?.27f:.16f));
        c=mix(c,0xe2ead4,clamp(emission)*(walk?.15f:.10f));
        // Guide material excites nearby floor lattice mildly; not a separate
        // lighting pass. Only deck patches receive this baked response.
        if(k==SurfacePlan.DECK)c=mix(c,0xd5efdc,clamp(guide)*(.035f+.065f*s));
        c=mix(c,SurfaceRaster.VOID,Math.min(.71f,Math.max(0f,distance)/65f));
        return mix(c,SurfaceRaster.VOID,smooth((distance-46f)/8f));
    }
    /** The physical underside of a deck is darker. This depends on which
     * side of the plane the viewer occupies, never on the camera direction. */
    public static int underside(int color){
        return mix(color,SurfaceRaster.VOID,.44f);
    }
    public static int orderedWire(int role,float east,float north){
        if(role==LatticeGuide.GUARD)return 0xffe4ad78; // hazard rim, always warm
        if(role==1)return spectral(0xd3f6ea,0xffdb9e,0xcaf6bb,east,north);
        if(role==LatticeGuide.TRACK||role==LatticeGuide.THRESHOLD||role==LatticeGuide.TREAD)
            return spectral(0xc7fff1,0xffe0a4,0xc9ffc1,east,north);
        if(role==LatticeGuide.OUTLINE)return spectral(0xb3e5e1,0xd8b991,0xa9d5ae,east,north);
        return spectral(0x8bbfbe,0xc2a985,0x92b89a,east,north);
    }
    public static float distanceFade(float distance){
        // Fade to zero exactly at the existing radial cull.
        return (0.22f+0.78f*clamp(1f-distance/54f))*(1f-smooth((distance-39f)/7f));
    }
    public static int wire(int role,int ordered,float stable,float front,float emission,float distance,float carrier){
        float s=clamp(stable),f=clamp(front),e=clamp(emission);
        int dark;
        float alpha;
        switch(role){
            case LatticeGuide.TRACK: case LatticeGuide.THRESHOLD: case LatticeGuide.TREAD:
                dark=0xc3c7b7;
                alpha=.77f+.14f*s+.045f*s*clamp(carrier);
                break;
            case LatticeGuide.GUARD:
                dark=0xb77c69;
                alpha=.62f+.11f*s;
                break;
            case 1: // source beacon frames, never blue arrows
                dark=0xe5a95f;
                alpha=.81f+.12f*s;
                break;
            case LatticeGuide.OUTLINE:
                dark=0x9e88aa;
                alpha=.57f+.20f*s;
                break;
            case 3: // ribs/pier frame, intentionally subordinate
                dark=0x9983a3;
                alpha=.39f+.20f*s;
                break;
            default: // regular mesh, below guide/outline hierarchy
                dark=0x808598;
                alpha=.34f+.22f*s;
        }
        int c=mix(dark,ordered,s);
        c=mix(c,0xf3c481,f*(LatticeGuide.isGuide(role)?.28f:.68f));
        c=mix(c,0xecfff7,e*(LatticeGuide.isGuide(role)?.12f:.18f));
        alpha=clamp(alpha+(.05f*e+.08f*f))*distanceFade(distance);
        return (Math.round(255f*alpha)<<24)|(c&0xffffff);
    }
    public static float width(int role){
        switch(role){
            case LatticeGuide.THRESHOLD:return 2.45f;
            case LatticeGuide.TRACK:return 2.10f;
            case LatticeGuide.TREAD:return 1.55f;
            case LatticeGuide.GUARD:return 1.48f;
            case LatticeGuide.OUTLINE:return 1.32f;
            case 1:return 1.75f;
            case 3:return 1.0f;
            default:return .94f;
        }
    }
}
