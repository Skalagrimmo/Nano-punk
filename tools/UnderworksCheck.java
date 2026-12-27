import com.example.engine.DistrictPlan;
import com.example.engine.DistrictNavigator;
import com.example.engine.GenesisCollision;

/** New deck topology: negative elevation, route redundancy and vertical isolation. */
public final class UnderworksCheck {
    static int passed;
    static void req(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static void pass(String label){passed++;System.out.println("PASS "+label);}
    static int[] route(int f,int x,int z,int xx,int zz){
        int[] a=new DistrictNavigator(f).route(x,z,xx,zz);
        req(a.length>2&&a[a.length-2]==xx&&a[a.length-1]==zz,"route "+DistrictPlan.label(f)+" "+x+","+z+" -> "+xx+","+zz);
        for(int i=2;i<a.length;i+=2)
            req(GenesisCollision.step(f,null,a[i-2],a[i-1],a[i],a[i+1])!=null,"movement rejected path edge");
        return a;
    }
    static void cross(int[] path,int x,int lo,int hi){
        boolean found=false;
        for(int i=0;i<path.length;i+=2)if(path[i]==x){
            req(path[i+1]>=lo&&path[i+1]<=hi,"route crossed an unintended corridor");found=true;
        }
        req(found,"route did not cross centreline");
    }
    public static void main(String[] args){
        int b=DistrictPlan.BASEMENT;
        req(DistrictPlan.FLOORS==4&&b==3&&DistrictPlan.height(b)==-6f&&DistrictPlan.floorAtHeight(-6f)==b,"basement identity");
        for(int f=0;f<3;f++)req(DistrictPlan.height(f)==f*6f&&DistrictPlan.floorAtHeight(f*6f)==f,"old identity changed");
        req(DistrictPlan.floorAtHeight(-3f)==-1&&DistrictPlan.floorAtHeight(18f)==-1,"phantom deck");
        int area=0;
        for(int x=DistrictPlan.MIN;x<DistrictPlan.MAX;x++)for(int z=DistrictPlan.MIN;z<DistrictPlan.MAX;z++)if(DistrictPlan.supported(x+.5f,z+.5f,b))area++;
        req(area==1284,"basement footprint "+area);
        req(!DistrictPlan.supported(63,0,b)&&!DistrictPlan.supported(75,0,b)&&!DistrictPlan.supported(70,0,2),"sealed cores / upper atrium");
        pass("four stable floor identities, B1 6m below F0; 1284 m² with genuine excluded cores");

        cross(route(b,55,14,85,14),69,8,15);
        cross(route(b,55,-20,85,-21),69,-22,-16);
        route(b,54,13,84,-21);route(b,54,13,69,-4);
        pass("B1 north/south return channels and central heat-exchanger corridor traversable");

        cross(route(2,54,14,87,14),69,10,17);
        cross(route(2,54,-15,86,-15),69,-15,-11);
        route(2,56,12,90,3);
        pass("F2 independently traversable north/south observation ring");

        req(!DistrictPlan.supported(54,0,0)&&DistrictPlan.supported(54,0,b),"west shaft not cut");
        req(!DistrictPlan.supported(84,-10,0)&&DistrictPlan.supported(84,-10,b),"east shaft not cut");
        req(DistrictPlan.supported(69,-4,0)&&DistrictPlan.supported(69,-4,b),"central ceiling missing");
        req(DistrictPlan.sweptWallBlocked(65,-3,67,-3,-6,-6,.25f,1.65f),"basement full-height wall not solid");
        req(!DistrictPlan.sweptWallBlocked(65,-3,67,-3,0,0,.25f,1.65f),"basement wall leaks into F0");
        pass("two real ground shafts, supported overhead ceiling and no phantom walls on F0");

        route(0,54,-3,84,-3);route(1,56,-6,90,-16);route(1,56,-6,85,13);
        req(GenesisCollision.step(1,null,85,13,85,13.5f)!=null,"gantry access to east stair");
        req(GenesisCollision.step(1,null,85,13.5f,87,13.5f)!=null,"east stair mouth");
        pass("old ground and gantry paths connect both ends of the new loops");
        System.out.println("Underworks checks: "+passed+"/5 PASS");
    }
}
