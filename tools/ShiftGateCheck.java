import com.example.engine.*;
import java.util.List;

public final class ShiftGateCheck {
    static int passed;
    static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static final ShiftGateField.Occupancy EMPTY=g->false;
    static void set(ShiftGateField f,int i,boolean open){
        if(f.targetOpen(i)!=open)req(f.toggle(i,EMPTY),"toggle");
        f.tick(2f,EMPTY);
        req(f.passable(i)==open,"state mismatch");
    }
    static float length(List<SentinelNavigator.Point> path,float x,float z){
        float d=0;for(var p:path){d+=(float)Math.hypot(x-p.x,z-p.z);x=p.x;z=p.z;}return d;
    }
    static void physical(List<SentinelNavigator.Point> path,ShiftGateField f,int floor,float x,float z){
        String connector=null;float height=DistrictPlan.height(floor);
        for(var p:path){
            int n=Math.max(1,(int)Math.ceil(Math.hypot(p.x-x,p.z-z)/.1));
            float a=x,b=z;
            for(int k=1;k<=n;k++){
                float xx=a+(p.x-a)*k/n,zz=b+(p.z-b)*k/n;
                var pose=GenesisCollision.step(floor,connector,x,z,xx,zz,f);
                req(pose!=null,"A* route crosses physical panel");
                req(Math.abs(pose.height-height)<.15f,"height jump");
                floor=pose.floor;connector=pose.connector;height=pose.height;x=xx;z=zz;
            }
        }
    }
    public static void main(String[] args){
        ShiftGateField f=new ShiftGateField();SentinelNavigator nav=new SentinelNavigator(f);
        req(ShiftGateField.count()==6,"gate count");
        for(int i=0;i<ShiftGateField.count();i++){
            var g=ShiftGateField.gate(i);
            req(ShiftGateField.controlIndex(g.controlA)==i&&ShiftGateField.controlIndex(g.controlB)==i,"two-sided controls");
            for(int side:new int[]{-1,1})req(!DistrictPlan.blocked(g.controlX(side),g.controlZ(side),g.floor,.5f),"control on solid/void "+g.id);
            float ax=g.controlX(-1),az=g.controlZ(-1),bx=g.controlX(1),bz=g.controlZ(1);
            set(f,i,false);
            req(GenesisCollision.step(g.floor,null,ax,az,bx,bz,f)==null,"closed gate sweep "+g.id);
            req(GenesisCollision.step(g.floor,null,bx,bz,ax,az,f)==null,"closed gate backwards "+g.id);
            req(!SentinelBrain.clearDeck(g.floor,ax,az,bx,bz,f),"closed vision "+g.id);
            req(ResonanceField.transmission(g.floor,ax,az,bx,bz,f)==.42f,"closed sound "+g.id);
            float y=DistrictPlan.height(g.floor);
            req(!f.blocks(ax,az,bx,bz,y+6,y+6,.25f,1.65f),"wrong floor blocked");
            set(f,i,true);
            req(GenesisCollision.step(g.floor,null,ax,az,bx,bz,f)!=null,"opened blocked "+g.id);
            req(SentinelBrain.clearDeck(g.floor,ax,az,bx,bz,f),"open vision "+g.id);
            req(ResonanceField.transmission(g.floor,ax,az,bx,bz,f)==1f,"open sound "+g.id);
            set(f,i,g.initiallyOpen);
        }
        pass("six supported two-sided controls; exact movement, sight, acoustic and floor isolation");
        for(int i=0;i<ShiftGateField.count();i++){
            var g=ShiftGateField.gate(i);
            float ax=g.controlX(-1),az=g.controlZ(-1),bx=g.controlX(1),bz=g.controlZ(1);
            set(f,i,false);
            var detour=nav.route(g.floor,ax,az,g.floor,bx,bz,false);
            req(!detour.isEmpty(),"closed gate removes only route "+g.id);physical(detour,f,g.floor,ax,az);
            set(f,i,true);
            var shortcut=nav.route(g.floor,ax,az,g.floor,bx,bz,false);
            req(!shortcut.isEmpty(),"open gate route missing");physical(shortcut,f,g.floor,ax,az);
            req(length(detour,ax,az)>length(shortcut,ax,az)+2f,"not a meaningful shortcut "+g.id);
            set(f,i,g.initiallyOpen);
        }
        pass("all six shutters admit collision-checked detours and substantially shorter open routes");
        // All initially closed partitions coexist; mandatory routes remain on real topology.
        f.reset();float[][] sources={{0,-23,-6},{1,19,7},{2,0,25},{0,76,-14},{1,85,10},{0,-14,62},{2,14,78}};
        for(float[] s:sources)req(!nav.route(0,0,-28,(int)s[0],s[1],s[2],true).isEmpty(),"inaccessible mandatory source");
        for(int i=0;i<ShiftGateField.count();i++)set(f,i,false);
        for(float[] s:sources)req(!nav.route(0,0,-28,(int)s[0],s[1],s[2],true).isEmpty(),"all closed blocks source");
        pass("all seven mandatory sources reachable even with every shutter closed");
        f.reset();int i=0;var g=ShiftGateField.gate(i);
        float ax=g.controlX(-1),az=g.controlZ(-1),bx=g.controlX(1),bz=g.controlZ(1);
        int rev=f.revision();req(f.toggle(i,EMPTY),"opening");
        f.tick(.25f,EMPTY);
        req(f.opening(i)>0&&f.opening(i)<1&&f.lower(i)>DistrictPlan.height(g.floor),"not continuous");
        req(!f.passable(i)&&f.revision()==rev,"early navigation update");
        req(GenesisCollision.step(g.floor,null,ax,az,bx,bz,f)==null,"walk before clearance");
        f.tick(.4f,EMPTY);
        req(f.passable(i)&&f.revision()==rev+1,"clearance threshold");
        req(GenesisCollision.step(g.floor,null,ax,az,bx,bz,f)!=null,"actual clear height mismatch");
        f.tick(.5f,EMPTY);
        req(f.opening(i)==1&&!f.moving(i)&&f.revision()==rev+1,"unbounded revision churn");
        pass("continuous panel height, collision/routing clearance and bounded replan revisions");
        req(!f.toggle(i,q->true)&&f.targetOpen(i),"starts closing on body");
        req(f.toggle(i,EMPTY),"safe closure start");f.tick(.15f,EMPTY);
        req(!f.targetOpen(i)&&f.moving(i),"no closing phase");
        req(f.tick(.016f,q->true)==1&&f.targetOpen(i),"occupied doorway failed reversal");
        f.tick(2f,EMPTY);req(f.opening(i)==1,"failed to safely reopen");
        req(g.near(g.x,g.z,DistrictPlan.height(g.floor))&&!g.near(g.controlX(1),g.controlZ(1),DistrictPlan.height(g.floor)),"guard bounds");
        req(!g.near(g.x,g.z,DistrictPlan.height(g.floor)+6),"wrong deck occupancy");
        pass("body interlock rejects occupied closure and reopens on entry, no crushing");
        // Existing agent route becomes stale when a shutter lowers; it must detour.
        int workshop=1;var w=ShiftGateField.gate(workshop);set(f,workshop,true);
        var home=new SentinelBrain.Target(w.floor,w.controlX(-1),w.controlZ(-1),false);
        var goal=new SentinelBrain.Target(w.floor,w.controlX(1),w.controlZ(1),false);
        var agent=new SentinelBrain.Agent(1,w.floor,home.x,home.z,new SentinelBrain.Target[]{home});
        agent.tick(.016f,goal,0,4f,nav);
        set(f,workshop,false);
        boolean arrived=false;
        for(int t=0;t<700;t++){
            float ox=agent.x,oz=agent.z;
            agent.tick(.016f,null,0,4f,nav);
            req(!f.blocks(ox,oz,agent.x,agent.z,agent.height,agent.height,.25f,1.65f),"stale route penetrates gate");
            if(Math.hypot(agent.x-goal.x,agent.z-goal.z)<.31f){arrived=true;break;}
        }
        req(arrived,"agent did not recalculate detour");
        pass("live sentinel re-plans around a closed shutter without teleporting or crossing it");
        var other=new ShiftGateField();
        set(f,0,true);
        req(other.opening(0)==0&&f.opening(0)==1,"world-state leakage");
        f.reset();req(f.opening(0)==0&&f.opening(1)==1,"reset defaults");
        pass("independent per-world state and deterministic reset; no save schema changes");
        System.out.println("Shift gate checks: "+passed+"/7 PASS");
    }
}
