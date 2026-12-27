package com.example.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Authored vascular envelopes. The fixed, collision-backed decks and walls
 * remain the skeleton; living material grows on their margins and overhead.
 * Every edge has a causal birth interval and a deterministic endpoint. */
public final class NurseryGrowth {
    private NurseryGrowth(){}
    public static final int ROOT=0, VESSEL=1, CROWN=2;
    public static final class Node {
        public final float x,y,z,ready;
        Node(float x,float y,float z,float ready){this.x=x;this.y=y;this.z=z;this.ready=ready;}
    }
    public static final class Edge {
        public final Node from,to;
        public final float start,end;
        public final int tone;
        Edge(Node from,Node to,float end,int tone){
            this.from=from;this.to=to;start=from.ready;this.end=end;this.tone=tone;
        }
        /** Continuous extension from a previously formed attachment point. */
        public float fraction(float progress){
            float t=clamp((progress-start)/(end-start));
            return t*t*(3f-2f*t);
        }
    }
    public static final class Plant {
        public final int floor;
        public final float x,y,z,radius;
        public final List<Node> roots;
        public final List<Edge> edges;
        Plant(int floor,float x,float y,float z,float radius,List<Node> roots,List<Edge> edges){
            this.floor=floor;this.x=x;this.y=y;this.z=z;this.radius=radius;
            this.roots=Collections.unmodifiableList(roots);this.edges=Collections.unmodifiableList(edges);
        }
    }
    private static float clamp(float x){return Float.isFinite(x)?Math.max(0f,Math.min(1f,x)):0f;}
    /** Matrix -> carrier -> mature life. Uses derived network state only, not
     * another save flag or wall-clock animation. A local matrix can sprout
     * before the global life network is complete. */
    public static float progress(float structure,float power,float life){
        float s=clamp(structure),p=clamp(power),l=clamp(life);
        return clamp(.36f*s+.29f*s*p+.35f*l);
    }
    private static Node node(float x,float y,float z,float ready){return new Node(x,y,z,ready);}
    private static Node extend(List<Edge> e,Node a,float x,float y,float z,float ready,int tone){
        Node b=node(x,y,z,ready); e.add(new Edge(a,b,ready,tone));return b;
    }
    // A return vein can grow from one established node toward another. It is
    // added only after both endpoints exist; no floating leaves at any phase.
    private static void vein(List<Edge> e,Node a,Node b,float start,float end,int tone){
        Node origin=node(a.x,a.y,a.z,start);
        e.add(new Edge(origin,b,end,tone));
    }
    private static Plant wall(float side,float z,int idx){
        float x=side*23.94f, b=0f,shift=(idx%3)*.018f;
        List<Node> roots=new ArrayList<>();List<Edge> edges=new ArrayList<>();
        Node root=node(x,b+.025f,z,.025f+shift);roots.add(root);
        Node low=extend(edges,root,x,b+1.25f,z+.1f,.14f+shift,ROOT);
        Node trunk=extend(edges,low,x,b+2.45f,z,.26f+shift,ROOT);
        Node split=extend(edges,trunk,x-side*.65f,b+3.35f,z+.26f,.40f+shift,VESSEL);
        Node tip=extend(edges,split,x-side*1.20f,b+4.70f,z-.05f,.60f+shift,VESSEL);
        for(int sign:new int[]{-1,1}){
            Node fork=extend(edges,split,x-side*1.45f,b+3.85f,z+sign*1.12f,.56f+shift,VESSEL);
            Node outer=extend(edges,fork,x-side*2.40f,b+4.55f,z+sign*2.05f,.73f+shift,CROWN);
            Node inner=extend(edges,tip,x-side*2.05f,b+5.02f,z+sign*1.18f,.80f+shift,CROWN);
            Node leaf=extend(edges,outer,x-side*3.25f,b+4.82f,z+sign*2.46f,.89f+shift,CROWN);
            vein(edges,inner,leaf,.90f+shift,.995f,CROWN);
        }
        return new Plant(0,x-side*1.3f,2.6f,z,4.9f,roots,edges);
    }
    private static Plant arch(int floor,float x,float z,int idx){
        float b=DistrictPlan.height(floor),shift=(idx%3)*.014f;
        List<Node> roots=new ArrayList<>();List<Edge> edges=new ArrayList<>();
        Node[] apex=new Node[2];
        int i=0;
        for(int sign:new int[]{-1,1}){
            // Marginal stems are inside the physical deck skin but outside
            // the player's radius; overhead tissue begins above 2.4m.
            float rim=z+sign*1.94f;
            Node root=node(x,b+.025f,rim,.055f+shift);roots.add(root);
            Node low=extend(edges,root,x,b+1.22f,rim,.19f+shift,ROOT);
            Node tall=extend(edges,low,x,b+2.48f,rim,.33f+shift,ROOT);
            Node shoulder=extend(edges,tall,x,b+3.58f,z+sign*1.35f,.48f+shift,VESSEL);
            Node high=extend(edges,shoulder,x,b+4.25f,z+sign*.64f,.60f+shift,VESSEL);
            apex[i++]=extend(edges,high,x,b+4.50f,z,.71f+shift,VESSEL);
            for(int side:new int[]{-1,1}){
                Node wing=extend(edges,shoulder,x+side*.62f,b+3.94f,z+sign*1.60f,.66f+shift,VESSEL);
                Node petal=extend(edges,wing,x+side*1.17f,b+4.52f,z+sign*.87f,.85f+shift,CROWN);
                Node rib=extend(edges,high,x+side*.65f,b+4.85f,z+sign*.30f,.83f+shift,CROWN);
                vein(edges,rib,petal,.90f+shift,.99f,CROWN);
            }
        }
        // Two halves meet in the same point, then a restrained living crest.
        extend(edges,apex[0],x+.18f,b+5.14f,z,.95f+shift,CROWN);
        return new Plant(floor,x,b+2.6f,z,3.8f,roots,edges);
    }
    private static List<Plant> build(){
        List<Plant> a=new ArrayList<>();int i=0;
        for(float z:new float[]{56,68,82})for(float side:new float[]{-1,1})a.add(wall(side,z,i++));
        for(float x:new float[]{-4,0,4})a.add(arch(1,x,60,i++));
        for(float x:new float[]{-3.6f,0,3.6f})a.add(arch(2,x,70,i++));
        return Collections.unmodifiableList(a);
    }
    private static final List<Plant> PLANTS=build();
    public static List<Plant> plants(){return PLANTS;}
}
