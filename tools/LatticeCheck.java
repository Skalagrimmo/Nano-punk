import com.example.engine.DistrictPlan;
import com.example.engine.LatticeGuide;
import com.example.engine.Reconstitution;
import com.example.engine.SurfacePlan;
import com.example.ui.render.LatticeLighting;
import com.example.ui.render.PhotonField;
import com.example.ui.render.SurfaceRaster;

public final class LatticeCheck {
    static int passed;
    static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static float lum(int c){return .2126f*((c>>16)&255)+.7152f*((c>>8)&255)+.0722f*(c&255);}
    static float brightness(int c){return lum(c)*(c>>>24)/255f;}
    static int diff(int a,int b){return Math.max(Math.abs(((a>>16)&255)-((b>>16)&255)),Math.max(Math.abs(((a>>8)&255)-((b>>8)&255)),Math.abs((a&255)-(b&255))));}
    public static void main(String[] args){
        int[] groups=new int[11+DistrictPlan.connectors().length*2];
        for(var s:LatticeGuide.strips()){
            groups[s.group]++;
            req(s.role==(s.group<11?LatticeGuide.TRACK:LatticeGuide.THRESHOLD),"wrong lane role");
            req(Math.abs(s.y-DistrictPlan.height(s.floor)-LatticeGuide.LIFT)<.00001f,"floating marking");
            for(int i=0;i<=20;i++){
                float t=i/20f;
                req(!DistrictPlan.blocked(s.x+(s.xx-s.x)*t,s.z+(s.zz-s.z)*t,s.floor,.10f),"guide crosses unsupported/solid area");
            }
            req(!DistrictPlan.sweptWallBlocked(s.x,s.z,s.xx,s.zz,DistrictPlan.height(s.floor),DistrictPlan.height(s.floor),.10f,.05f),"marking crosses wall");
        }
        for(int i=0;i<11;i++)req(groups[i]>=4,"unmarked physical bridge "+i);
        for(int i=11;i<groups.length;i++)req(groups[i]==1,"landing unmarked "+i);
        req(LatticeGuide.strips().size()==166,"guide geometry budget");
        pass(LatticeGuide.strips().size()+" inlaid marks on eleven actual routes and twenty-six connector mouths");

        float on=LatticeGuide.influence(33f,1.05f,0);
        req(on>.9f,"weak local response");
        req(LatticeGuide.influence(33f,1.05f,1)==0f,"leak to other elevation");
        req(LatticeGuide.influence(36f,20f,0)==0f,"unbounded local response");
        pass("baked guide response is local and deck-specific");

        int treads=0,risers=0,bases=0;
        for(var p:SurfacePlan.connectorTops()){
            if(p.kind==SurfacePlan.RAMP)treads++;
            else if(p.kind==SurfacePlan.RISER){risers++;req(Math.abs(p.xyz[7]-p.xyz[1]-.25f)<.0001f,"not canonical stair riser");}
            else throw new AssertionError("wrong top class");
        }
        for(var p:SurfacePlan.connectorShell()){
            req(p.kind==SurfacePlan.BASE,"walkable-looking stair shell");
            bases++;
        }
        req(treads==214&&risers==192&&bases==425,"connector surface topology changed "+treads+"/"+risers+"/"+bases);
        for(int state=0;state<2;state++)for(int d=0;d<3;d++){
            float e=d==1?1:0,n=d==2?1:0;
            int top=LatticeLighting.face(SurfacePlan.RAMP,LatticeLighting.orderedFace(SurfacePlan.RAMP,e,n),state,0,.1f,0,3);
            int riser=LatticeLighting.face(SurfacePlan.RISER,LatticeLighting.orderedFace(SurfacePlan.RISER,e,n),state,0,.1f,0,3);
            int base=LatticeLighting.face(SurfacePlan.BASE,LatticeLighting.orderedFace(SurfacePlan.BASE,e,n),state,0,.1f,0,3);
            req(lum(top)>lum(riser)+8&&lum(riser)>lum(base)+4,"walkable top lost contrast");
        }
        pass("extended connector geometry; brighter walking skin, separate riser and dark closed base");

        for(int d=0;d<3;d++)for(int s=0;s<=10;s++){
            float e=d==1?1:0,n=d==2?1:0,stable=s*.1f;
            int track=LatticeLighting.wire(LatticeGuide.TRACK,LatticeLighting.orderedWire(LatticeGuide.TRACK,e,n),stable,0,.1f,8,.5f);
            int guard=LatticeLighting.wire(LatticeGuide.GUARD,LatticeLighting.orderedWire(LatticeGuide.GUARD,e,n),stable,0,.1f,8,.5f);
            int grid=LatticeLighting.wire(0,LatticeLighting.orderedWire(0,e,n),stable,0,.1f,8,.5f);
            req(brightness(track)>brightness(grid)*1.7f,"guide obscured in noise");
            req(brightness(guard)>brightness(grid)*1.05f,"unsafe rim too dim");
            req(((guard>>16)&255)>(guard&255),"guard loses warm hazard identity");
        }
        req(LatticeLighting.width(LatticeGuide.THRESHOLD)>LatticeLighting.width(0)*2,"threshold hierarchy");
        req(LatticeLighting.width(LatticeGuide.GUARD)>LatticeLighting.width(0),"guard hierarchy");
        pass("route, guard and outline readable before and after restoration across all districts");

        int last=-1;
        for(float x=31;x<41;x+=.025f){
            float e=Reconstitution.eastWeight(x);
            int color=LatticeLighting.orderedFace(SurfacePlan.DECK,e,0);
            if(last!=-1)req(diff(last,color)<=2,"hard regional color seam");
            last=color;
        }
        req(LatticeLighting.orderedFace(0,0,0)!=LatticeLighting.orderedFace(0,1,0),"foundry indistinct");
        req(LatticeLighting.orderedFace(0,0,0)!=LatticeLighting.orderedFace(0,0,1),"nursery indistinct");
        for(int role=0;role<=5;role++){
            int ordered=LatticeLighting.orderedFace(role,.4f,.3f);
            req(LatticeLighting.face(role,ordered,1,.5f,.9f,.5f,54)==SurfaceRaster.VOID,"far face jumps");
            for(int s=0;s<=10;s++){
                int c=LatticeLighting.face(role,ordered,s*.1f,.9f,.4f,.8f,12f);
                req((c>>>24)==255,"nonopaque physical plate");
            }
        }
        req(LatticeLighting.distanceFade(46)==0&&LatticeLighting.distanceFade(42)>0,"line cull jumps");
        req(PhotonField.GLOW_BUDGET==48&&SurfaceRaster.MAX_DIM==256,"raster/halo budget changed");
        pass("smooth regional spectra, opaque surfaces, radial extinction and unchanged raster/halo limits");

        SurfaceRaster r=new SurfaceRaster();
        r.begin(1280,720);
        r.quad(new float[]{-2,-2,3,2,-2,3,2,2,3,-2,2,3},
                LatticeLighting.face(SurfacePlan.WALL_X,LatticeLighting.orderedFace(SurfacePlan.WALL_X,0,0),0,0,0,0,3f));
        float[] runs=new float[SurfaceRaster.MAX_LINE_FLOATS];
        req(r.line(600,360,6,680,360,6,runs,0)==0,"hidden guide draws through wall");
        req(r.line(600,360,2,680,360,2,runs,0)==4,"visible guide rejected");
        req(!LatticeGuide.visibleFrom(LatticeGuide.TRACK,6f+LatticeGuide.LIFT,1.2f),"track visible on ceiling");
        req(!LatticeGuide.visibleFrom(LatticeGuide.THRESHOLD,12f+LatticeGuide.LIFT,7.2f),"threshold visible from below");
        req(LatticeGuide.visibleFrom(LatticeGuide.TRACK,6f+LatticeGuide.LIFT,7.2f),"track hidden on walkable face");
        req(LatticeGuide.visibleFrom(LatticeGuide.GUARD,7f,1.2f),"guard improperly one-sided");
        int floor=LatticeLighting.face(SurfacePlan.DECK,LatticeLighting.orderedFace(SurfacePlan.DECK,0,0),1,0,.2f,0,3);
        req(lum(LatticeLighting.underside(floor))<lum(floor)*.70f,"underside still resembles floor");
        req(LatticeLighting.underside(SurfaceRaster.VOID)==SurfaceRaster.VOID,"underside far fog");
        pass("reciprocal-depth guide occlusion and one-sided inlays, darker physical underside");
        System.out.println("Lattice checks: "+passed+"/6 PASS");
    }
}
