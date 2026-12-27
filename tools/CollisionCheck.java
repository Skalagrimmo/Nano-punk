import com.example.engine.DistrictPlan;
import com.example.engine.GenesisCollision;
import com.example.engine.SurfacePlan;
import com.example.engine.DistrictNavigator;

/** Reproduce player movement, not just static points: forward/reverse, back,
 * flank, fast crossing and wall contact along the actual authored paths. */
public final class CollisionCheck {
    static int passed;
    static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static float x(DistrictPlan.ConnectorSpec c,float d,float s){return c.x0+c.ux*d+c.uz*s;}
    static float z(DistrictPlan.ConnectorSpec c,float d,float s){return c.z0+c.uz*d-c.ux*s;}
    static GenesisCollision.Pose step(DistrictPlan.ConnectorSpec c,int f,String id,float a,float b,float sa,float sb){
        return GenesisCollision.step(f,id,x(c,a,sa),z(c,a,sa),x(c,b,sb),z(c,b,sb));
    }
    public static void main(String[] args){
        int count=0;
        for(var c:DistrictPlan.connectors()){
            // This is the same Java routine called by the Android player.
            float d=-.5f;
            int f=c.lower; String id=null; float y=DistrictPlan.height(f);
            int n=(int)Math.ceil((c.length+1f)/.15f);
            for(int i=1;i<=n;i++){
                float next=-.5f+(c.length+1f)*i/n;
                var p=step(c,f,id,d,next,0,0);
                req(p!=null,"climb blocked "+c.id+" d="+d+" to "+next);
                req(Math.abs(p.height-y)<.2f,"height discontinuity "+c.id);
                f=p.floor;id=p.connector;y=p.height;d=next;
            }
            req(f==c.upper&&id==null,"top deck not reached "+c.id);
            for(int i=n-1;i>=0;i--){
                float next=-.5f+(c.length+1f)*i/n;
                var p=step(c,f,id,d,next,0,0);
                req(p!=null,"descent blocked "+c.id+" d="+d+" to "+next);
                req(Math.abs(p.height-y)<.2f,"descend height discontinuity "+c.id);
                f=p.floor;id=p.connector;y=p.height;d=next;
            }
            req(f==c.lower&&id==null,"bottom deck not reached "+c.id);
            count++;
        }
        pass(count+" connectors climb and descend with continuous feet height and real wall sweeps");
        int attempts=0;
        for(var c:DistrictPlan.connectors()){
            for(float frac:new float[]{.05f,.25f,.5f,.75f,.95f}){
                float d=c.length*frac;
                for(float sign:new float[]{-1,1}){
                    float outside=sign*(c.halfWidth+.40f);
                    req(step(c,c.lower,null,d,d,outside,0)==null,"side base crossed "+c.id+" "+d);
                    req(step(c,c.lower,c.id,d,d,0,outside)==null,"rail crossed "+c.id+" "+d);
                    req(step(c,c.upper,null,d,d,outside,0)==null,"upper side shaft crossed "+c.id+" "+d);
                    attempts+=3;
                }
            }
            req(step(c,c.lower,null,c.length+.5f,c.length-.5f,0,0)==null,"rear base crossed "+c.id);
            req(step(c,c.lower,null,c.length+.5f,1f,0,0)==null,"rear dash through base "+c.id);
            req(step(c,c.lower,null,1f,1f,c.halfWidth+.4f,c.halfWidth-.2f)==null,"cylinder side overlap "+c.id);
            attempts+=3;
        }
        pass(attempts+" side, back, rail and shaft entry attempts rejected");
        int walls=0;
        for(int f=0;f<DistrictPlan.FLOORS;f++)for(float[] w:DistrictPlan.walls(f)){
            float mx=(w[0]+w[2])*.5f,mz=(w[1]+w[3])*.5f;
            float dx=w[0]==w[2]?1f:0f,dz=w[1]==w[3]?1f:0f;
            req(DistrictPlan.sweptWallBlocked(mx-dx,mz-dz,mx+dx,mz+dz,DistrictPlan.height(f),DistrictPlan.height(f),.25f,1.65f),"wall crossing missed");
            req(DistrictPlan.sweptWallBlocked(mx+dx,mz+dz,mx-dx,mz-dz,DistrictPlan.height(f),DistrictPlan.height(f),.25f,1.65f),"reverse wall crossing missed");
            walls++;
        }
        pass(walls+" authored wall segments swept in both directions");
        req(GenesisCollision.step(0,null,-25,-16,-25,-12)==null,"dash through archive wall");
        req(GenesisCollision.step(0,null,-20,-16,-20,-12)!=null,"authored doorway obstructed");
        req(GenesisCollision.step(0,null,-25,-14.30f,-23,-14.30f)!=null,"wall sliding obstructed");
        req(DistrictPlan.sweptWallBlocked(-25,-16,-25,-12,3.8f,4.2f,.25f,1.65f),"feet rising through wall");
        req(!DistrictPlan.sweptWallBlocked(-25,-16,-25,-12,4.1f,4.2f,.25f,1.65f),"wall projected above height");
        req(DistrictPlan.sweptWallBlocked(-25,-16,-25,-12,4.5f,3.5f,.25f,1.65f),"descending swept collision");
        req(GenesisCollision.step(0,null,0,-28,Float.NaN,-28)==null,"invalid coordinate");
        pass("dash, door gap, parallel wall slide, actual vertical wall extents and invalid input");

        int faces=0;
        var shell=SurfacePlan.connectorShell();
        for(var p:shell){
            req(p.kind==SurfacePlan.BASE,"base material");
            req(p.y>DistrictPlan.height(p.floor),"degenerate base");
            boolean found=false;
            for(var c:DistrictPlan.connectors())if(c.lower==p.floor){
                float d=c.along(p.x,p.z),s=Math.abs(c.lateral(p.x,p.z));
                if(d>0f&&d<=c.length+.001f&&s<=c.halfWidth+.001f){
                    req(DistrictPlan.connectorBaseBlocked(p.x,p.z,p.floor,.25f),"visible base not solid");
                    found=true;break;
                }
            }
            req(found,"unowned stair face");faces++;
        }
        for(var c:DistrictPlan.connectors()){
            req(!DistrictPlan.connectorBaseBlocked(x(c,-.5f,0),z(c,-.5f,0),c.lower,.25f),"invisible foot lip");
            for(float d=.25f;d<c.length;d+=.25f)
                req(DistrictPlan.connectorBaseBlocked(x(c,d,0),z(c,d,0),c.lower,.25f),"base interior passable");
        }
        pass(faces+" real side/rear material panels share solid bases; all thirteen mouths open");
        System.out.println("Collision checks: "+passed+"/5 PASS");
    }
}
