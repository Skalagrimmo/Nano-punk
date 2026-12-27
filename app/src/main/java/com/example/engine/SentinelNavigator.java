package com.example.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A* across the same physical grid and bidirectional stairs as the player.
 * Deck adjacency is lazily cached; primitive indexed heap and search buffers
 * are reused. Portal edges reconstruct exact approach/exit points, never a
 * teleport. Only the route planner sees other floors, not the sensor. */
public final class SentinelNavigator {
    private static final int S=DistrictPlan.SPAN,N=S*S,T=N*DistrictPlan.FLOORS;
    private static final int[] DX={1,-1,0,0,1,1,-1,-1}, DZ={0,0,1,-1,1,-1,1,-1};
    private final byte[] walk=new byte[T];
    private final short[] masks=new short[T];
    private final int[] stamps=new int[T],parent=new int[T],via=new int[T],heap=new int[T],pos=new int[T],heads=new int[T];
    private final float[] cost=new float[T],score=new float[T];
    private int stamp=0,heapSize=0;
    private final List<Link> links=new ArrayList<>();
    private final GenesisCollision.Obstacle obstacle;
    public GenesisCollision.Obstacle obstacle(){return obstacle;}
    public int revision(){return obstacle==null?0:obstacle.revision();}
    private boolean blocked(int f,float x,float z,float xx,float zz){
        float y=DistrictPlan.height(f);
        return obstacle!=null&&obstacle.blocks(x,z,xx,zz,y,y,.25f,1.65f);
    }
    public static final class Point {
        public final int floor; public final float x,z;
        Point(int floor,float x,float z){this.floor=floor;this.x=x;this.z=z;}
    }
    private static final class Link {
        final int to,next;
        final float cost;
        final Point entry,exit;
        Link(int to,int next,float cost,Point entry,Point exit){this.to=to;this.next=next;this.cost=cost;this.entry=entry;this.exit=exit;}
    }
    static int key(int floor,int x,int z){
        return floor*N+(z-DistrictPlan.MIN)*S+x-DistrictPlan.MIN;
    }
    static int floor(int i){return i/N;}
    static int x(int i){return i%S+DistrictPlan.MIN;}
    static int z(int i){return (i%N)/S+DistrictPlan.MIN;}
    static boolean inside(int x,int z){return x>=DistrictPlan.MIN&&x<=DistrictPlan.MAX&&z>=DistrictPlan.MIN&&z<=DistrictPlan.MAX;}
    private boolean valid(int f,int x,int z){
        if(f<0||f>=DistrictPlan.FLOORS||!inside(x,z))return false;
        int i=key(f,x,z);
        if(walk[i]==0)walk[i]=(byte)(DistrictPlan.blocked(x,z,f,.25f)?-1:1);
        return walk[i]==1;
    }
    private int nearest(int f,float x,float z,boolean dynamic){
        if(f<0||f>=DistrictPlan.FLOORS||!Float.isFinite(x)||!Float.isFinite(z)||DistrictPlan.blocked(x,z,f,.25f))return -1;
        int bx=Math.round(x),bz=Math.round(z),best=-1;float dist=Float.POSITIVE_INFINITY;
        for(int zz=bz-3;zz<=bz+3;zz++)for(int xx=bx-3;xx<=bx+3;xx++){
            float dx=x-xx,dz=z-zz,d=dx*dx+dz*dz;
            if(d>=dist||!valid(f,xx,zz)||(dynamic&&blocked(f,x,z,xx,zz)))continue;
            var to=GenesisCollision.step(f,null,x,z,xx,zz);
            var back=GenesisCollision.step(f,null,xx,zz,x,z);
            if(to!=null&&to.connector==null&&to.floor==f&&back!=null&&back.connector==null&&back.floor==f){
                best=key(f,xx,zz);dist=d;
            }
        }
        return best;
    }
    private void add(int from,int to,Point entry,Point exit,float c){
        int n=links.size();links.add(new Link(to,heads[from],c,entry,exit));heads[from]=n;
    }
    public SentinelNavigator(){this(null);}
    public SentinelNavigator(GenesisCollision.Obstacle obstacle){
        this.obstacle=obstacle;
        Arrays.fill(masks,(short)-1);Arrays.fill(heads,-1);
        for(var c:DistrictPlan.connectors()){
            Point a=new Point(c.lower,c.x0-.50f*c.ux,c.z0-.50f*c.uz);
            Point b=new Point(c.upper,c.x1+.50f*c.ux,c.z1+.50f*c.uz);
            int ai=nearest(a.floor,a.x,a.z,false),bi=nearest(b.floor,b.x,b.z,false);
            if(ai<0||bi<0)throw new IllegalStateException("No real navigation apron: "+c.id);
            float d=(float)(Math.hypot(x(ai)-a.x,z(ai)-a.z)+Math.hypot(x(bi)-b.x,z(bi)-b.z)+
                Math.hypot(c.length+1f,DistrictPlan.height(c.upper)-DistrictPlan.height(c.lower)));
            add(ai,bi,a,b,d);add(bi,ai,b,a,d);
        }
    }
    public int portalCount(){return links.size()/2;}
    private int mask(int i){
        if(masks[i]>=0)return masks[i];
        int f=floor(i),x=x(i),z=z(i),m=0;
        float y=DistrictPlan.height(f);
        for(int k=0;k<8;k++){
            int xx=x+DX[k],zz=z+DZ[k];
            if(!valid(f,xx,zz))continue;
            if(k>=4&&(!valid(f,x,zz)||!valid(f,xx,z)))continue;
            if(DistrictPlan.blocked((x+xx)*.5f,(z+zz)*.5f,f,.25f))continue;
            if(DistrictPlan.sweptWallBlocked(x,z,xx,zz,y,y,.25f,1.65f))continue;
            m|=1<<k;
        }
        masks[i]=(short)m;
        return m;
    }
    private float h(int a,int b){
        float dx=x(a)-x(b),dz=z(a)-z(b),dy=DistrictPlan.height(floor(a))-DistrictPlan.height(floor(b));
        return (float)Math.sqrt(dx*dx+dy*dy+dz*dz);
    }
    private void swap(int a,int b){int i=heap[a];heap[a]=heap[b];heap[b]=i;pos[heap[a]]=a;pos[heap[b]]=b;}
    private void up(int k){while(k>0){int p=(k-1)/2;if(score[heap[p]]<=score[heap[k]])break;swap(p,k);k=p;}}
    private void push(int i){pos[i]=heapSize;heap[heapSize++]=i;up(heapSize-1);}
    private int pop(){
        int i=heap[0];pos[i]=-1;heapSize--;
        if(heapSize>0){
            heap[0]=heap[heapSize];pos[heap[0]]=0;
            int k=0;while(k*2+1<heapSize){
                int l=k*2+1,r=l+1,j=r<heapSize&&score[heap[r]]<score[heap[l]]?r:l;
                if(score[heap[k]]<=score[heap[j]])break;swap(k,j);k=j;
            }
        }
        return i;
    }
    private void relax(int from,int to,int link,float g,int goal){
        if(stamps[to]!=stamp){
            stamps[to]=stamp;cost[to]=g;score[to]=g+h(to,goal);parent[to]=from;via[to]=link;push(to);
        }else if(g+.0001f<cost[to]){
            cost[to]=g;score[to]=g+h(to,goal);parent[to]=from;via[to]=link;
            if(pos[to]<0)push(to);else up(pos[to]);
        }
    }
    private Point point(int i){return new Point(floor(i),x(i),z(i));}
    /** Exact continuous endpoint reached via grid and authored portal aprons.
     * Empty if no valid route; never snap a goal through a wall. */
    public List<Point> route(int fromFloor,float fromX,float fromZ,int toFloor,float toX,float toZ,boolean vertical){
        int start=nearest(fromFloor,fromX,fromZ,true),goal=nearest(toFloor,toX,toZ,true);
        if(start<0||goal<0||(!vertical&&fromFloor!=toFloor))return Collections.emptyList();
        if(++stamp==0){Arrays.fill(stamps,0);stamp=1;}
        heapSize=0;stamps[start]=stamp;parent[start]=-1;via[start]=-1;cost[start]=0;score[start]=h(start,goal);push(start);
        while(heapSize>0){
            int i=pop();
            if(i==goal){
                List<Integer> nodes=new ArrayList<>();
                for(int n=i;n!=-1;n=parent[n])nodes.add(n);
                Collections.reverse(nodes);
                List<Point> out=new ArrayList<>();
                out.add(point(start));
                for(int k=1;k<nodes.size();k++){
                    int n=nodes.get(k);
                    if(via[n]>=0){Link l=links.get(via[n]);out.add(l.entry);out.add(l.exit);}
                    out.add(point(n));
                }
                out.add(new Point(toFloor,toX,toZ));return out;
            }
            int m=mask(i),f=floor(i),x=x(i),z=z(i);
            for(int k=0;k<8;k++)if((m&(1<<k))!=0&&!blocked(f,x,z,x+DX[k],z+DZ[k]))
                relax(i,key(f,x+DX[k],z+DZ[k]),-1,cost[i]+(k<4?1f:1.41421356f),goal);
            if(vertical)for(int l=heads[i];l>=0;l=links.get(l).next){
                Link a=links.get(l);
                if(!blocked(f,x,z,a.entry.x,a.entry.z)&&!blocked(a.exit.floor,a.exit.x,a.exit.z,x(a.to),z(a.to)))
                    relax(i,a.to,l,cost[i]+a.cost,goal);
            }
        }
        return Collections.emptyList();
    }
}
