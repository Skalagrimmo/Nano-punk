import com.example.engine.DistrictPlan;
import com.example.engine.SurfacePlan;
import com.example.ui.render.SurfaceRaster;
import java.util.List;
import java.util.Arrays;

public final class MaterializationCheck {
    static int count;
    static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void pass(String m){count++;System.out.println("PASS "+m);}
    static float[] plate(float z){return new float[]{-1,-1,z,1,-1,z,1,1,z,-1,1,z};}
    static void scene(SurfaceRaster raster,List<SurfacePlan.Panel> panels,float x,float y,float z){
        raster.begin(1280,720);
        float[] view=new float[12];
        for(var p:panels){
            for(int i=0;i<12;i+=3){view[i]=p.xyz[i]-x;view[i+1]=p.xyz[i+1]-y;view[i+2]=p.xyz[i+2]-z;}
            raster.quad(view,SurfaceRaster.material(p.district,p.kind,.4f,.1f,.2f,p.z-z));
        }
    }
    public static void main(String[] args){
        List<SurfacePlan.Panel> panels=SurfacePlan.architecture();
        int floors=0,walls=0;
        for(var p:panels){
            if(p.kind==SurfacePlan.DECK)floors++;
            else walls++;
            for(int i=0;i<12;i+=3)req(DistrictPlan.supported(p.xyz[i],p.xyz[i+2],p.floor)||
                p.kind!=SurfacePlan.DECK,"floating deck vertex");
        }
        // Every integer cell centre, including genuine unsupported atria, exactly
        // matches canonical walkable deck coverage.
        for(int f=0;f<DistrictPlan.FLOORS;f++)for(int x=DistrictPlan.MIN;x<DistrictPlan.MAX;x++)for(int z=DistrictPlan.MIN;z<DistrictPlan.MAX;z++){
            boolean visible=false;
            for(var p:panels)if(p.floor==f&&p.kind==SurfacePlan.DECK&&x+.5f>=p.xyz[0]&&x+.5f<=p.xyz[6]&&
                     z+.5f>=p.xyz[2]&&z+.5f<=p.xyz[8]){visible=true;break;}
            req(visible==DistrictPlan.supported(x+.5f,z+.5f,f),"lost or invented floor "+f+" "+x+","+z);
        }
        pass(floors+" deck panels exactly cover the four-floor footprint; no fake floors in gaps");

        for(var p:panels)if(p.kind!=SurfacePlan.DECK){
            req(p.xyz[1]==DistrictPlan.height(p.floor)&&p.xyz[7]==DistrictPlan.height(p.floor)+DistrictPlan.wallHeight(p.floor),"wall height");
            req(DistrictPlan.blocked(p.x,p.z,p.floor,.25f),"phantom wall");
        }
        // At actual west archive entry, a target 5m forward is visible through
        // the authored opening, while the adjacent wall occludes it at 4m.
        SurfaceRaster r=new SurfaceRaster();
        scene(r,panels,-20,1.2f,-18);
        req(r.visible(640,360,5),"archive door was visually filled");
        scene(r,panels,-25,1.2f,-18);
        req(!r.visible(640,360,5),"archive wall fails to occlude");
        pass(walls+" collision-derived wall panels retain the authored doorway");

        r.begin(1280,720);r.quad(plate(6),0x336633);r.quad(plate(3),0x993333);
        int center=(r.height()/2)*r.width()+r.width()/2;
        req(r.pixels()[center]==0xff993333&&Math.abs(r.depthAt(640,360)-1f/3)<.001,"near face wins");
        int[] snapshot=r.pixels().clone();
        r.begin(1280,720);r.quad(plate(3),0x993333);r.quad(plate(6),0x336633);
        req(Arrays.equals(snapshot,r.pixels()),"draw order dependence");
        pass("nearest opaque surface wins independently of submission order");

        r.begin(1280,720);
        // Near-plane crossing, with two vertices behind the camera.
        r.quad(new float[]{-.5f,-.5f,-1, .5f,-.5f,2, .5f,.5f,2, -.5f,.5f,-1},0x556677);
        int filled=0;
        for(int c:r.pixels())if(c!=SurfaceRaster.VOID)filled++;
        req(filled>50&&filled<r.pixels().length,"near-plane clipped visible area "+filled);
        pass("near-plane clipping retains visible portions without full-screen blowup");

        r.begin(1280,720);r.quad(plate(3),0x443366);
        float[] lines=new float[SurfaceRaster.MAX_LINE_FLOATS];
        req(r.line(600,360,8,680,360,8,lines,0)==0,"rear wire leaks through plate");
        req(r.line(600,360,2,680,360,2,lines,0)==4,"front wire lost");
        req(r.line(600,360,3,680,360,3,lines,0)==4,"coplanar lattice lost");
        int n=r.line(300,360,8,980,360,8,lines,0);
        req(n==8&&lines[2]<600&&lines[4]>680,"visible wire portions not separated");
        req(r.line(-100000,360,8,100000,360,8,lines,0)==8,"huge screen segment unbounded");
        pass("behind-wall strokes clipped, front/coplanar lattice and two visible fragments retained");

        r.begin(1280,720);
        // Intersecting depth gradients: red is closer on left, green on right.
        float[] a={-2,-1,2, 6,-3,6, 6,3,6, -2,1,2};
        float[] b={-6,-3,6, 2,-1,2, 2,1,2, -6,3,6,};
        r.quad(a,0x992222);r.quad(b,0x229922);
        int left=(r.height()/2)*r.width()+(int)(r.width()*.35),right=(r.height()/2)*r.width()+(int)(r.width()*.65);
        req(r.pixels()[left]==0xff992222&&r.pixels()[right]==0xff229922,"crossing planes incorrect");
        pass("perspective reciprocal-depth interpolation handles crossing surfaces");

        r.begin(720,1280);
        req(r.width()==144&&r.height()==256&&r.pixels().length<=65536,"portrait budget");
        int dark=SurfaceRaster.material(0,0,0,0,0,5),stable=SurfaceRaster.material(0,0,1,0,0,5);
        req(dark!=stable&&(dark>>>24)==255&&(stable>>>24)==255,"opaque palette");
        req(SurfaceRaster.material(1,1,1,0,0,5)!=SurfaceRaster.material(2,1,1,0,0,5),"district spectra");
        pass("bounded landscape/portrait buffers and opaque distinct restoration palette");
        System.out.println("Materialization checks: "+count+"/7 PASS");
    }
}
