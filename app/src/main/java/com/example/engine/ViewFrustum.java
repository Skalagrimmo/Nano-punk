package com.example.engine;

/** Exact conservative sphere/plane rejection for the perspective camera.
 * A side plane's normal is not unit-length. Multiplying the sphere radius by
 * sqrt(1+slope²) prevents clipping visible corner panels when turning. */
public final class ViewFrustum {
    private float w=-1,h=-1,f=-1,sx,sy,nx,ny;
    public void configure(float width,float height,float fov){
        if(w==width&&h==height&&f==fov)return;
        w=width;h=height;f=fov;
        sx=w/(2f*f);sy=h/(2f*f);
        nx=(float)Math.sqrt(1f+sx*sx);ny=(float)Math.sqrt(1f+sy*sy);
    }
    public boolean intersects(float x,float y,float z,float radius){
        if(z<0.1f-radius)return false;
        return Math.abs(x)<=sx*z+radius*nx && Math.abs(y)<=sy*z+radius*ny;
    }
}
