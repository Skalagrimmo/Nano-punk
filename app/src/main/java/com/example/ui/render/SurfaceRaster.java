package com.example.ui.render;

import java.util.Arrays;

/** Bounded software depth/color layer for opaque architectural plates.
 * All coordinates passed into quad() are camera space. Reciprocal depth is
 * interpolated in screen space, so crossing planes do not depend on draw order.
 * Existing high-resolution line strokes are clipped against this depth grid.
 */
public final class SurfaceRaster {
    public static final int MAX_DIM=256;
    public static final int MAX_LINE_FLOATS=(MAX_DIM+2)*4;
    public static final float NEAR=0.1001f;
    public static final int VOID=0xff080910;
    private int width,height;
    private float sx,sy,screenW,screenH;
    private float[] depth=new float[0];
    private int[] color=new int[0];
    // Convex quad has <=9 geometric corners after clipping. Reserve
    // additional slots for vertices exactly on multiple clipping planes.
    private final float[] clipA=new float[48],clipB=new float[48],projected=new float[48];
    private float slopeX,slopeY;
    private float lo,hi;
    public int width(){return width;}
    public int height(){return height;}
    public int[] pixels(){return color;}
    public void begin(float screenWidth,float screenHeight){
        screenW=Math.max(1,screenWidth);screenH=Math.max(1,screenHeight);
        float scale=MAX_DIM/Math.max(screenW,screenH);
        int w=Math.max(1,Math.round(screenW*scale)),h=Math.max(1,Math.round(screenH*scale));
        if(w!=width||h!=height){
            width=w;height=h;depth=new float[w*h];color=new int[w*h];
        }
        sx=width/screenW;sy=height/screenH;
        slopeX=screenW/800f;slopeY=screenH/800f;
        Arrays.fill(depth,0f);Arrays.fill(color,VOID);
    }
    private float plane(float x,float y,float z,int side){
        switch(side){
            case 0:return z-NEAR;
            case 1:return x+z*slopeX;
            case 2:return z*slopeX-x;
            case 3:return y+z*slopeY;
            default:return z*slopeY-y;
        }
    }
    /** Clip to the full view pyramid in camera space before perspective
     * division. Side clipping avoids huge near-camera triangles and unstable
     * edge arithmetic; reciprocal depth remains perspective-correct. */
    public void quad(float[] view,int rgb){
        float[] in=clipA,out=clipB;
        System.arraycopy(view,0,in,0,12);
        int n=12;
        for(int side=0;side<5;side++){
            int k=0;
            for(int a=0;a<n;a+=3){
                int b=(a+3)%n;
                float da=plane(in[a],in[a+1],in[a+2],side),db=plane(in[b],in[b+1],in[b+2],side);
                if(da>=0){
                    out[k++]=in[a];out[k++]=in[a+1];out[k++]=in[a+2];
                }
                if((da>=0)!=(db>=0)){
                    float t=da/(da-db);
                    out[k++]=in[a]+(in[b]-in[a])*t;
                    out[k++]=in[a+1]+(in[b+1]-in[a+1])*t;
                    out[k++]=in[a+2]+(in[b+2]-in[a+2])*t;
                }
            }
            if(k<9)return;
            float[] tmp=in;in=out;out=tmp;n=k;
        }
        for(int i=0;i<n;i+=3){
            float q=1f/Math.max(NEAR,in[i+2]);
            projected[i]=Math.max(0,Math.min(width,width*0.5f+in[i]*q*400f*sx));
            projected[i+1]=Math.max(0,Math.min(height,height*0.5f-in[i+1]*q*400f*sy));
            projected[i+2]=q;
        }
        for(int i=3;i+3<n;i+=3)triangle(0,i,i+3,rgb|0xff000000);
    }
    private void triangle(int a,int b,int c,int rgb){
        float ax=projected[a],ay=projected[a+1],aq=projected[a+2];
        float bx=projected[b],by=projected[b+1],bq=projected[b+2];
        float cx=projected[c],cy=projected[c+1],cq=projected[c+2];
        float area=(bx-ax)*(cy-ay)-(by-ay)*(cx-ax);
        if(!Float.isFinite(area)||Math.abs(area)<0.0001f)return;
        if(area<0){float t=bx;bx=cx;cx=t;t=by;by=cy;cy=t;t=bq;bq=cq;cq=t;area=-area;}
        int x0=Math.max(0,(int)Math.floor(Math.min(ax,Math.min(bx,cx))));
        int x1=Math.min(width-1,(int)Math.ceil(Math.max(ax,Math.max(bx,cx))));
        int y0=Math.max(0,(int)Math.floor(Math.min(ay,Math.min(by,cy))));
        int y1=Math.min(height-1,(int)Math.ceil(Math.max(ay,Math.max(by,cy))));
        if(x0>x1||y0>y1)return;
        // Scanline bounds from the three half-planes. Avoid full bounding-box
        // overdraw for the very elongated triangles close to the near plane.
        float dqdx=((bq-aq)*(cy-ay)-(cq-aq)*(by-ay))/area;
        float dqdy=((bx-ax)*(cq-aq)-(cx-ax)*(bq-aq))/area;
        for(int y=y0;y<=y1;y++){
            float py=y+0.5f;
            float left=x0+0.5f,right=x1+0.5f;
            float ey=by-ay,ex=bx-ax;
            if(ey>0)right=Math.min(right,ax+ex*(py-ay)/ey);
            else if(ey<0)left=Math.max(left,ax+ex*(py-ay)/ey);
            else if(ex*(py-ay)<0)continue;
            ey=cy-by;ex=cx-bx;
            if(ey>0)right=Math.min(right,bx+ex*(py-by)/ey);
            else if(ey<0)left=Math.max(left,bx+ex*(py-by)/ey);
            else if(ex*(py-by)<0)continue;
            ey=ay-cy;ex=ax-cx;
            if(ey>0)right=Math.min(right,cx+ex*(py-cy)/ey);
            else if(ey<0)left=Math.max(left,cx+ex*(py-cy)/ey);
            else if(ex*(py-cy)<0)continue;
            int start=Math.max(x0,(int)Math.ceil(left-0.5001f));
            int end=Math.min(x1,(int)Math.floor(right-0.4999f));
            if(start>end)continue;
            int k=y*width+start;
            float q=aq+dqdx*(start+0.5f-ax)+dqdy*(py-ay);
            for(int x=start;x<=end;x++,k++,q+=dqdx){
                // Equal or almost equal coplanar depths retain the first
                // submitted material instead of changing due to float noise.
                if(q>depth[k]+Math.max(1e-8f,depth[k]*1e-5f)){depth[k]=q;color[k]=rgb;}
            }
        }
    }
    public float depthAt(float screenX,float screenY){
        if(screenX<0||screenX>=screenW||screenY<0||screenY>=screenH)return 0;
        return depth[Math.min(height-1,(int)(screenY*sy))*width+Math.min(width-1,(int)(screenX*sx))];
    }
    /** Conservative local pixel tolerance keeps coplanar wire and silhouettes
     * while rejecting a line well behind the physical face. */
    private boolean visibleQ(float x,float y,float q){
        int ix=Math.min(width-1,Math.max(0,(int)(x*sx)));
        int iy=Math.min(height-1,Math.max(0,(int)(y*sy)));
        float actual=depth[iy*width+ix];
        if(actual<=q*1.03f+q*q*0.055f)return true;
        // At a raster-cell edge use the nearer sample's adjacent coverage.
        float fx=x*sx-ix,fy=y*sy-iy;
        int jx=ix+(fx<0.5f?-1:1),jy=iy+(fy<0.5f?-1:1);
        if(jx>=0&&jx<width)actual=Math.min(actual,depth[iy*width+jx]);
        if(jy>=0&&jy<height)actual=Math.min(actual,depth[jy*width+ix]);
        return actual<=q*1.03f+q*q*0.055f;
    }
    public boolean visible(float x,float y,float z){
        return z>=NEAR&&x>=0&&x<screenW&&y>=0&&y<screenH&&visibleQ(x,y,1f/z);
    }
    private boolean clipAxis(float p,float d,float max){
        if(Math.abs(d)<0.00001f)return p>=0&&p<=max;
        float a=-p/d,b=(max-p)/d;if(a>b){float t=a;a=b;b=t;}
        lo=Math.max(lo,a);hi=Math.min(hi,b);return lo<=hi;
    }
    /** Append disjoint visible runs as native Canvas line pairs, in full-size
     * screen coordinates. Depth is interpolated using reciprocal camera Z. */
    public int line(float x0,float y0,float z0,float x1,float y1,float z1,float[] out,int n){
        if(z0<NEAR-0.0001f||z1<NEAR-0.0001f)return n;
        if(!Float.isFinite(x0)||!Float.isFinite(y0)||!Float.isFinite(x1)||!Float.isFinite(y1))return n;
        float dx=x1-x0,dy=y1-y0,q0=1f/z0,dq=1f/z1-q0;
        lo=0;hi=1;
        if(!clipAxis(x0,dx,screenW-0.001f)||!clipAxis(y0,dy,screenH-0.001f)||hi<=lo)return n;
        int steps=Math.max(1,Math.min(MAX_DIM+1,(int)Math.ceil(Math.max(Math.abs(dx)*sx,Math.abs(dy)*sy)*(hi-lo))));
        float step=(hi-lo)/steps,start=-1;
        for(int i=0;i<steps;i++){
            float t=lo+(i+0.5f)*step;
            boolean see=visibleQ(x0+dx*t,y0+dy*t,q0+dq*t);
            if(see&&start<0)start=lo+i*step;
            if(!see&&start>=0){
                if(n+4>out.length)return n;
                float end=lo+i*step;
                out[n++]=x0+dx*start;out[n++]=y0+dy*start;out[n++]=x0+dx*end;out[n++]=y0+dy*end;
                start=-1;
            }
        }
        if(start>=0&&n+4<=out.length){
            out[n++]=x0+dx*start;out[n++]=y0+dy*start;out[n++]=x0+dx*hi;out[n++]=y0+dy*hi;
        }
        return n;
    }
    private static int mix(int a,int b,float f){
        f=Math.max(0,Math.min(1,f));
        int r=Math.round(((a>>16)&255)*(1-f)+((b>>16)&255)*f);
        int g=Math.round(((a>>8)&255)*(1-f)+((b>>8)&255)*f);
        int bl=Math.round((a&255)*(1-f)+(b&255)*f);
        return 0xff000000|(r<<16)|(g<<8)|bl;
    }
    private static final int[] FLOOR={0x34585e,0x534b46,0x30594a};
    private static final int[] WALL={0x49757a,0x796446,0x43745b};
    public static int material(int district,int kind,float stable,float front,float light,float distance){
        boolean wall=kind==1||kind==2;
        int c=mix(wall?0x54475f:kind==3?0x4b424d:0x353343,
            wall?WALL[district]:FLOOR[district],stable);
        if(kind==2)c=mix(c,VOID,0.13f);
        if(kind==3)c=mix(c,0x98795c,0.16f); // supported ramps read differently from ordinary deck tiles
        c=mix(c,0xe4ba83,Math.max(0,front)*0.28f);
        c=mix(c,0xbbe6d8,Math.max(0,light)*0.12f);
        // Radial fog reaches the exact background before distance culling.
        // Turning the camera cannot change the base exposure of a plate.
        c=mix(c,VOID,Math.min(0.72f,Math.max(0,distance)/65f));
        float fade=Math.max(0f,Math.min(1f,(distance-46f)/8f));
        return mix(c,VOID,fade*fade*(3f-2f*fade));
    }
}
