import com.example.engine.DistrictPlan;
import com.example.engine.DistrictNavigator;
import com.example.engine.GenesisCollision;
import com.example.engine.NurseryGrowth;
import com.example.engine.Reconstitution;
import java.util.ArrayList;
import java.util.List;

public final class NurseryCheck {
    static int passed;
    static void req(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void pass(String label){passed++;System.out.println("PASS "+label);}
    static int[] route(int f,int x,int z,int xx,int zz){
        int[] steps=new DistrictNavigator(f).route(x,z,xx,zz);
        req(steps.length>2&&steps[steps.length-2]==xx&&steps[steps.length-1]==zz,"unreachable "+f+" "+x+","+z+" -> "+xx+","+zz);
        for(int i=2;i<steps.length;i+=2)
            req(GenesisCollision.step(f,null,steps[i-2],steps[i-1],steps[i],steps[i+1])!=null,"path edge movement");
        return steps;
    }
    static void crossing(int[] steps,int lo,int hi){
        boolean found=false;
        for(int i=0;i<steps.length;i+=2)if(steps[i]==0){
            req(steps[i+1]>=lo&&steps[i+1]<=hi,"wrong bridge");found=true;
        }
        req(found,"no central crossing");
    }
    static boolean same(NurseryGrowth.Node a,NurseryGrowth.Node b){
        return Math.abs(a.x-b.x)+Math.abs(a.y-b.y)+Math.abs(a.z-b.z)<.0001f;
    }
    public static void main(String[] args){
        crossing(route(1,-8,60,8,60),58,62);
        crossing(route(2,-8,70,8,70),68,72);
        crossing(route(1,-8,78,8,78),76,82);
        crossing(route(2,-7,78,7,78),74,82);
        req(!DistrictPlan.supported(0,65,1)&&!DistrictPlan.supported(0,65,2),"fake atrium infill");
        req(!DistrictPlan.supported(0,70,1)&&!DistrictPlan.supported(0,60,2),"phantom overlapping bridges");
        pass("two new supported shortcuts and both old northern loops; atrium remains open");

        route(0,0,46,10,54);
        route(1,10,72,14,78);
        route(1,-12,58,-11,58); // actual lower incline apron
        route(2,-11,77,0,70);
        pass("incubation stair and canopy incline connect to old route network");

        int count=0;
        for(var p:NurseryGrowth.plants()){
            List<NurseryGrowth.Node> formed=new ArrayList<>(p.roots);
            float base=DistrictPlan.height(p.floor);
            for(var root:p.roots){
                req(DistrictPlan.supported(root.x,root.z,p.floor),"floating root");
                req(root.y-base<.04f,"root above deck");
                req(DistrictPlan.blocked(root.x,root.z,p.floor,.25f),"root in walking centre");
            }
            for(var e:p.edges){
                boolean attached=false;
                for(var a:formed)if(same(a,e.from)&&a.ready<=e.start+.00001f)attached=true;
                req(attached,"unrooted branch");
                formed.add(e.to);
                req(e.start>=0f&&e.end<=1f&&e.end>e.start,"invalid birth window");
                for(var n:new NurseryGrowth.Node[]{e.from,e.to}){
                    req(n.y>=base&&n.y<base+6f,"tissue crosses next deck");
                    float dx=n.x-p.x,dy=n.y-p.y,dz=n.z-p.z;
                    req(dx*dx+dy*dy+dz*dz<=p.radius*p.radius,"bad cull bounds");
                }
                // At player height keep all tissue along a wall/rim, never in
                // the interior walking corridor. Above it, growth can spread.
                for(int i=0;i<=20;i++){
                    float t=i/20f,y=e.from.y+(e.to.y-e.from.y)*t;
                    if(y-base<=1.8f){
                        float x=e.from.x+(e.to.x-e.from.x)*t,z=e.from.z+(e.to.z-e.from.z)*t;
                        req(DistrictPlan.blocked(x,z,p.floor,.25f),"low protrusion into body clearance");
                    }
                }
                req(e.fraction(0)==0&&e.fraction(1)==1,"dormant / mature endpoint");
                float last=0;
                for(int i=0;i<=1000;i++){
                    float cur=e.fraction(i*.001f);
                    req(cur>=last&&cur-last<=.06f,"discontinuous or reversing extension");last=cur;
                }
                count++;
            }
        }
        req(NurseryGrowth.plants().size()==12&&count==246,"geometry budget");
        pass("12 attached forms, 246 causal edges; body clearance, floor separation, bounded cull and continuous extension");

        Reconstitution n=new Reconstitution();
        req(NurseryGrowth.progress(0,0,0)==0,"dormant growth");
        n.snap(96);float local=NurseryGrowth.progress(n.structure(2),n.power(2),n.life(2));
        req(Math.abs(local-.36f)<.00001f,"local matrix stage");
        n.snap(96|4);float linked=NurseryGrowth.progress(n.structure(2),n.power(2),n.life(2));
        req(linked>local&&linked<.66f,"carrier stage");
        n.snap(127);req(NurseryGrowth.progress(n.structure(2),n.power(2),n.life(2))>.99999f,"mature stage");
        n.snap(0);float last=0;
        for(int i=0;i<1000;i++){
            n.tick(127,.016f);float current=NurseryGrowth.progress(n.structure(2),n.power(2),n.life(2));
            req(current>=last&&current-last<.02f,"network growth discontinuity");last=current;
        }
        req(last>.99999f,"network did not mature");
        pass("matrix, linked carrier and global living stages, smooth simulation-time progression");

        for(int mask=0;mask<=127;mask++){
            n.snap(mask);float saved=NurseryGrowth.progress(n.structure(2),n.power(2),n.life(2));
            Reconstitution live=new Reconstitution();
            for(int i=0;i<1000;i++)live.tick(mask,.016f);
            req(Math.abs(saved-NurseryGrowth.progress(live.structure(2),live.power(2),live.life(2)))<.00001f,"save convergence "+mask);
        }
        pass("all 128 settled-source subsets reconstruct exact growth on reopening");
        System.out.println("Nursery checks: "+passed+"/5 PASS");
    }
}
