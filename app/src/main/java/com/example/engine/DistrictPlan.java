package com.example.engine;

/**
 * Authored, continuous world footprint. Absolute X/Z in metres; three decks
 * separated by six metres. Collision, rendering and maps consume this plan.
 */
public final class DistrictPlan {
    private DistrictPlan() {}
    public static final int MIN=-32, MAX=96;
    public static final int FLOORS=3;
    public static final int SPAN=MAX-MIN+1;

    // x1,z1,x2,z2. Shared boundaries are traversable, unsupported gaps are not.
    private static final float[][][] DECKS={
        {
            {-32,-32,32,32}, {32,-5,40,5}, {40,-28,96,28},
            {-5,32,5,40}, {-28,40,28,96}
        },
        {
            {-26,-8,-8,15},{-10,2,10,10},{8,-8,26,16},{-4,8,4,24},{-8,20,8,28},
            // East mezzanine skybridge/Foundry gantries.
            {26,5,46,11},{46,-16,58,18},{58,4,88,12},{80,-18,92,20},
            // North service causeway and the two sides of a nursery atrium.
            {-3,28,3,48},{-21,48,-7,82},{7,48,21,82},{-7,48,7,54},{-7,76,7,82}
        },
        {
            {-10,15,10,30},{-18,20,-8,26},{8,20,18,26},
            // Crown-to-Nursery canopy aqueduct, elevated greenhouses.
            {-4,30,4,46},{-12,46,12,54},{-20,52,-6,84},{6,52,20,84},{-6,74,6,82}
        }
    };
    // Walls per floor, same absolute ordered endpoints as the original district.
    private static final float[][][] WALLS={
        {
            {-28,-14,-28,4},{-28,4,-12,4},{-28,-14,-22,-14},{-18,-14,-12,-14},
            {-12,-14,-12,-7},{-12,-3,-12,4},
            {8,-20,23,-20},{26,-20,26,-6},{8,-20,8,-13},{8,-9,8,-6},
            {8,-6,14,-6},{18,-6,26,-6},{-7,13,-7,22},{7,13,7,22},
            {-26,-2,-23,-2},{-19,-2,-14,-2},{9,-13,14,-13},{17,-13,21,-13},{15,-19,15,-16},
            // Foundry. Broken industrial bays: generous gates and interior turns.
            {48,-24,90,-24},{90,-24,90,-18},{90,-10,90,0},{90,6,90,22},
            {48,-24,48,-16},{48,-8,48,-3},{48,3,48,22},{48,22,64,22},{72,22,90,22},
            {62,-20,62,-13},{62,-6,62,16},{62,-6,71,-6},{79,-6,86,-6},
            {70,2,84,2},{70,2,70,14},{76,14,88,14},
            // Nursery. Broken chambers surround an open central atrium.
            {-24,48,-24,88},{24,48,24,88},{-24,48,-8,48},{8,48,24,48},
            {-24,88,-8,88},{8,88,24,88},
            {-8,52,-8,64},{-8,70,-8,82},{8,52,8,64},{8,70,8,82},
            {-20,72,-15,72},{-11,72,-8,72},{8,72,12,72},{18,72,20,72}
        },
        {
            {-24,-5,-12,-5},{-24,-5,-24,2},{12,11,24,11},{24,1,24,11},
            {48,-15,48,-5},{48,0,48,3},{82,-16,82,-8},{82,-2,82,2},
            {86,14,90,14},
            {-19,55,-12,55},{-19,67,-19,74},{12,57,19,57},{19,67,19,74}
        },
        {
            {-7,19,-7,27},{7,19,7,27},{-7,27,-2,27},{2,27,7,27},
            {-19,59,-12,59},{-19,72,-19,80},{12,59,19,59},{19,72,19,80}
        }
    };
    // Snapshot copies are only needed once when authoring renderer geometry.
    private static float[][] copy(float[][] data) {
        float[][] out=new float[data.length][];
        for(int i=0;i<data.length;i++)out[i]=data[i].clone();
        return out;
    }
    public static float[][] decks(int floor) { return copy(DECKS[floor]); }
    public static float[][] walls(int floor) { return copy(WALLS[floor]); }
    public static boolean supported(float x,float z,int floor) {
        if(floor<0 || floor>=FLOORS || !Float.isFinite(x)||!Float.isFinite(z))return false;
        for(float[] p:DECKS[floor]) if(x>=p[0]&&x<=p[2]&&z>=p[1]&&z<=p[3])return true;
        return false;
    }
    public static boolean blocked(float x,float z,int floor,float radius) {
        if(!supported(x,z,floor)||!supported(x-radius,z,floor)||!supported(x+radius,z,floor)||
           !supported(x,z-radius,floor)||!supported(x,z+radius,floor))return true;
        final float rr=radius*radius;
        for(float[] w:WALLS[floor]) {
            float dx=x-Math.max(w[0],Math.min(w[2],x));
            float dz=z-Math.max(w[1],Math.min(w[3],z));
            if(dx*dx+dz*dz<rr)return true;
        }
        return false;
    }
    // Assign the midpoint of a causeway to its destination; no teleport or map load.
    public static int district(float x,float z) { return x>=36f?1:z>=36f?2:0; }
}
