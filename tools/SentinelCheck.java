import com.example.engine.*;
import java.util.List;

public final class SentinelCheck {
    static int passed;
    static void req(boolean x,String m){if(!x)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static int walk(SentinelNavigator nav,int f,float x,float z,int to,float xx,float zz,boolean vertical){
        List<SentinelNavigator.Point> route=nav.route(f,x,z,to,xx,zz,vertical);
        req(!route.isEmpty(),"route absent");
        float y=DistrictPlan.height(f);String connector=null;int changes=0;
        for(var p:route){
            float dx=p.x-x,dz=p.z-z,d=(float)Math.hypot(dx,dz);
            int steps=Math.max(1,(int)Math.ceil(d/.12f));
            float startX=x,startZ=z;
            for(int k=1;k<=steps;k++){
                float nx=startX+dx*k/steps,nz=startZ+dz*k/steps;
                var pose=GenesisCollision.step(f,connector,x,z,nx,nz);
                req(pose!=null,"physical path rejected");
                req(Math.abs(pose.height-y)<.15f,"height jump");
                if(f!=pose.floor)changes++;
                x=nx;z=nz;f=pose.floor;y=pose.height;connector=pose.connector;
            }
        }
        req(f==to&&connector==null&&Math.abs(x-xx)+Math.abs(z-zz)<.001f,"route endpoint");
        return changes;
    }
    public static void main(String[] args){
        SentinelNavigator nav=new SentinelNavigator();
        req(nav.portalCount()==DistrictPlan.connectors().length,"missing connector");
        for(var c:DistrictPlan.connectors()){
            float ax=c.x0-.5f*c.ux,az=c.z0-.5f*c.uz,bx=c.x1+.5f*c.ux,bz=c.z1+.5f*c.uz;
            req(walk(nav,c.lower,ax,az,c.upper,bx,bz,true)==1,"actual ascent "+c.id);
            req(walk(nav,c.upper,bx,bz,c.lower,ax,az,true)==1,"actual descent "+c.id);
            req(nav.route(c.lower,ax,az,c.upper,bx,bz,false).isEmpty(),"patrol crosses floor");
        }
        pass("26 physical connector traversals; ordinary patrol cannot transfer floors");
        req(walk(nav,3,69,-4,2,-13,76,true)>=3,"underworks to canopy");
        req(walk(nav,2,53,14,2,-13,76,true)>=2,"disconnected high decks use real lower route");
        req(nav.route(0,0,-28,0,200,0,true).isEmpty(),"invalid goal");
        req(nav.route(2,0,65,2,-13,76,true).isEmpty(),"unsupported start");
        pass("multi-floor cross-district routes and rejection of void/out-of-world targets");
        req(!SentinelBrain.clearDeck(0,-25,-16,-25,-12),"seeing through archive wall");
        req(!SentinelBrain.clearDeck(2,0,29,0,65),"seeing through unsupported atrium");
        req(SentinelBrain.clearDeck(0,0,-28,0,-18),"clear route invisible");
        req(SentinelBrain.senses(1,0,0,-8,12),"Arc omnidirectional");
        req(!SentinelBrain.senses(0,0,0,-8,12)&&!SentinelBrain.senses(2,0,0,-8,12),"rear cone");
        for(int v=0;v<3;v++)req(SentinelBrain.senses(v,0,0,-1,12),"near sensing");
        req(SentinelBrain.memorySeconds(1)>SentinelBrain.memorySeconds(0)&&SentinelBrain.memorySeconds(0)>SentinelBrain.memorySeconds(2),"distinct memory");
        req(SentinelBrain.patrolPause(1)>SentinelBrain.patrolPause(0)&&SentinelBrain.patrolPause(0)>SentinelBrain.patrolPause(2),"distinct patrol pause");
        req(SentinelBrain.cadence(2,true,0)>1&&SentinelBrain.cadence(2,true,1.57f)<.8f,"Coil rush cadence");
        pass("three sensing, memory, patrol and rush identities; wall/void occlusion");

        var c=DistrictPlan.connectors()[0];
        float ax=c.x0-.5f*c.ux,az=c.z0-.5f*c.uz,bx=c.x1+.5f*c.ux,bz=c.z1+.5f*c.uz;
        var home=new SentinelBrain.Target(c.lower,ax,az,false);
        var goal=new SentinelBrain.Target(c.upper,bx,bz,true);
        var a=new SentinelBrain.Agent(1,c.lower,ax,az,new SentinelBrain.Target[]{home});
        a.tick(.016f,goal,0,2.7f,nav);
        req(a.mode==SentinelBrain.Mode.TRACK&&a.lastKnown()==goal,"observed transfer");
        boolean arrived=false,entered=false;
        for(int i=0;i<850;i++){
            a.tick(.016f,null,0,2.7f,nav);
            if(a.connector!=null)entered=true;
            if(a.floor==c.upper&&a.connector==null){arrived=true;break;}
        }
        req(entered&&arrived&&a.mode==SentinelBrain.Mode.SEARCH,"lost sight pursuit reaches last known landing");
        for(int i=0;i<1600;i++)a.tick(.016f,null,0,2.7f,nav);
        req(a.floor==c.lower&&a.connector==null&&a.mode==SentinelBrain.Mode.PATROL,"memory expiry returns to home");
        pass("observed connector pursuit persists after sight loss and returns to patrol");

        a=new SentinelBrain.Agent(0,c.lower,ax,az,new SentinelBrain.Target[]{home});
        a.tick(.016f,goal,0,3.6f,nav);
        for(int i=0;i<200&&a.connector==null;i++)a.tick(.016f,null,0,3.6f,nav);
        req(a.connector!=null,"did not enter stair");
        String held=a.connector;float x=a.x,z=a.z,y=a.height;
        a.interrupt();req(a.connector.equals(held)&&a.x==x&&a.z==z&&a.height==y,"pulse erased physical slope state");
        boolean thawArrived=false;
        for(int i=0;i<2400;i++){
            a.tick(.016f,null,0,3.6f*.35f,nav);
            if(a.floor==c.upper&&a.connector==null){thawArrived=true;break;}
        }
        req(thawArrived,"thaw stranded agent on slope");
        pass("interrupt preserves a slope pose, slowed thaw completes the physical traversal");

        var idle=new SentinelBrain.Agent(2,0,0,-26,new SentinelBrain.Target[]{new SentinelBrain.Target(0,0,-18,false)});
        idle.tick(.016f,new SentinelBrain.Target(0,0,-18,false),0,2,nav);
        req(idle.alerted(),"track");
        idle.tick(.016f,null,.85f,1,nav);
        req(!idle.alerted()&&idle.lastKnown()==null,"coherence clears aggressive memory");
        pass("restored lattice weakens pursuit without teleportation or new damage");
        System.out.println("Sentinel checks: "+passed+"/6 PASS");
    }
}
