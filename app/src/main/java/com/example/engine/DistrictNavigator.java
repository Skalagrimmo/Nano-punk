package com.example.engine;

import java.util.Arrays;
import java.util.PriorityQueue;

/** Rectangular-grid A* for the larger district world. Exact octile heuristic,
 * no corner cutting, reusable work arrays; all geometry comes from DistrictPlan. */
public final class DistrictNavigator {
    private final int floor, size=DistrictPlan.SPAN, cells=size*size;
    private final boolean[] walkable=new boolean[cells];
    private final float[] costs=new float[cells];
    private final int[] parent=new int[cells], stamps=new int[cells];
    private int stamp;
    private static final int[] DX={1,-1,0,0,1,1,-1,-1};
    private static final int[] DZ={0,0,1,-1,1,-1,1,-1};
    private static final float DIAGONAL=1.41421356f;
    private static final class Node implements Comparable<Node> {
        final int index;
        final float g,f;
        Node(int index,float g,float f){this.index=index;this.g=g;this.f=f;}
        public int compareTo(Node o) {
            int c=Float.compare(f,o.f);
            return c!=0?c:Float.compare(o.g,g);
        }
    }
    public DistrictNavigator(int floor){
        this.floor=floor;
        for(int z=0;z<size;z++)for(int x=0;x<size;x++)
            walkable[index(x,z)]=!DistrictPlan.blocked(x+DistrictPlan.MIN,z+DistrictPlan.MIN,floor,0.25f);
    }
    private int index(int x,int z){return z*size+x;}
    private int grid(float value){return Math.max(0,Math.min(size-1,Math.round(value-DistrictPlan.MIN)));}
    public boolean walkable(int x,int z){return x>=0&&z>=0&&x<size&&z<size&&walkable[index(x,z)];}
    private int nearest(int x,int z){
        if(walkable(x,z))return index(x,z);
        int best=-1;int distance=Integer.MAX_VALUE;
        for(int rz=0;rz<size;rz++)for(int rx=0;rx<size;rx++) {
            int d=(rx-x)*(rx-x)+(rz-z)*(rz-z);
            if(d<distance&&walkable(rx,rz)){distance=d;best=index(rx,rz);}
        }
        return best;
    }
    private float heuristic(int x,int z,int gx,int gz){
        int dx=Math.abs(x-gx),dz=Math.abs(z-gz);
        int min=Math.min(dx,dz),max=Math.max(dx,dz);
        return max+(DIAGONAL-1f)*min;
    }
    /** Interleaved integer world x/z coordinates, inclusive of start and goal. */
    public int[] route(float fromX,float fromZ,float toX,float toZ){
        if(!Float.isFinite(fromX)||!Float.isFinite(fromZ)||!Float.isFinite(toX)||!Float.isFinite(toZ))return new int[0];
        // Do not turn impossible far/out-of-world targets into a giant boundary scan.
        if(toX<DistrictPlan.MIN||toX>DistrictPlan.MAX||toZ<DistrictPlan.MIN||toZ>DistrictPlan.MAX)return new int[0];
        int start=nearest(grid(fromX),grid(fromZ)),goal=nearest(grid(toX),grid(toZ));
        if(start<0||goal<0)return new int[0];
        if(++stamp==0){Arrays.fill(stamps,0);stamp=1;}
        PriorityQueue<Node> queue=new PriorityQueue<>();
        int gx=goal%size,gz=goal/size;
        stamps[start]=stamp;costs[start]=0;parent[start]=-1;
        queue.add(new Node(start,0,heuristic(start%size,start/size,gx,gz)));
        while(!queue.isEmpty()){
            Node current=queue.poll();
            if(current.g>costs[current.index])continue;
            if(current.index==goal){
                int n=0;for(int i=goal;i!=-1;i=parent[i])n++;
                int[] path=new int[n*2];int at=path.length-2;
                for(int i=goal;i!=-1;i=parent[i]){
                    path[at]=i%size+DistrictPlan.MIN;path[at+1]=i/size+DistrictPlan.MIN;at-=2;
                }
                return path;
            }
            int x=current.index%size,z=current.index/size;
            for(int k=0;k<8;k++){
                int nx=x+DX[k],nz=z+DZ[k];
                if(!walkable(nx,nz))continue;
                boolean diagonal=k>=4;
                if(diagonal&&(!walkable(nx,z)||!walkable(x,nz)))continue;
                // Half-cell sample also catches a zero-width partition between grid nodes.
                if(DistrictPlan.blocked((x+nx)*0.5f+DistrictPlan.MIN,(z+nz)*0.5f+DistrictPlan.MIN,floor,0.25f))continue;
                if(DistrictPlan.sweptWallBlocked(x+DistrictPlan.MIN,z+DistrictPlan.MIN,nx+DistrictPlan.MIN,nz+DistrictPlan.MIN,
                    DistrictPlan.height(floor),DistrictPlan.height(floor),.25f,1.65f))continue;
                int next=index(nx,nz);float g=current.g+(diagonal?DIAGONAL:1f);
                if(stamps[next]!=stamp||g<costs[next]){
                    stamps[next]=stamp;costs[next]=g;parent[next]=current.index;
                    queue.add(new Node(next,g,g+heuristic(nx,nz,gx,gz)));
                }
            }
        }
        return new int[0];
    }
}
