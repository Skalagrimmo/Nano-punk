import com.example.engine.DistrictPlan;
import com.example.engine.DistrictNavigator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs on plain JDK, including actual authored interactable coordinates from Kotlin. */
public final class DistrictsCheck {
    private static int passed;
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);}
    private static void pass(String label){passed++;System.out.println("PASS "+label);}
    private static final DistrictNavigator[] NAV=new DistrictNavigator[DistrictPlan.FLOORS];
    private static final int[][] START={{0,-28},{0,6},{0,22},{54,13}};
    private static int path(int f,int x,int z,String label){
        require(!DistrictPlan.blocked(x,z,f,0.25f),"blocked authored point "+label+" "+f+" "+x+","+z);
        int[] start=f==2&&x>=40?new int[]{56,12}:START[f];
        int[] route=NAV[f].route(start[0],start[1],x,z);
        require(route.length>=2,"unreachable "+label+" "+f+" "+x+","+z);
        require(route[route.length-2]==x && route[route.length-1]==z,"route ends at wrong coordinate "+label);
        for(int i=0;i<route.length;i+=2) {
            require(!DistrictPlan.blocked(route[i],route[i+1],f,0.25f),"blocked path node "+label);
            if(i>0) {
                int dx=route[i]-route[i-2],dz=route[i+1]-route[i-1];
                require(Math.abs(dx)<=1&&Math.abs(dz)<=1,"nonadjacent route");
                if(dx!=0&&dz!=0) {
                    require(!DistrictPlan.blocked(route[i],route[i-1],f,0.25f)&&
                            !DistrictPlan.blocked(route[i-2],route[i+1],f,0.25f),"diagonal corner");
                }
                require(!DistrictPlan.blocked((route[i]+route[i-2])*0.5f,(route[i+1]+route[i-1])*0.5f,f,0.25f),"wall on path edge");
            }
        }
        return route.length/2;
    }

    public static void main(String[] args)throws Exception {
        for(int f=0;f<DistrictPlan.FLOORS;f++)NAV[f]=new DistrictNavigator(f);
        require(DistrictPlan.district(0,0)==0&&DistrictPlan.district(50,0)==1&&DistrictPlan.district(0,50)==2,"district classification");
        long area=0;
        for(int x=DistrictPlan.MIN;x<DistrictPlan.MAX;x++)for(int z=DistrictPlan.MIN;z<DistrictPlan.MAX;z++)
            if(DistrictPlan.supported(x+0.5f,z+0.5f,0))area++;
        require(area==10464,"ground footprint " + area);
        pass("three physical districts, "+area+" m² connected ground footprint after cutting the new shafts");

        for(int x=28;x<=44;x++)require(!DistrictPlan.blocked(x,0,0,0.25f),"east ground causeway "+x);
        for(int z=28;z<=44;z++)require(!DistrictPlan.blocked(0,z,0,0.25f),"north ground causeway "+z);
        require(DistrictPlan.blocked(36,8,0,0.25f)&&DistrictPlan.blocked(8,36,0,0.25f),"unsupported edges stop walking");
        for(int x=25;x<=48;x++)require(!DistrictPlan.blocked(x,8,1,0.25f),"east elevated connection "+x);
        for(int z=25;z<=50;z++)require(!DistrictPlan.blocked(0,z,1,0.25f),"north maintenance bridge "+z);
        for(int z=28;z<=48;z++)require(!DistrictPlan.blocked(0,z,2,0.25f),"north canopy bridge "+z);
        require(DistrictPlan.blocked(0,65,1,0.25f)&&DistrictPlan.blocked(0,65,2,0.25f),"atrium gaps not invisible floors");
        pass("five seamless ground and upper links, unsupported chasm edges blocked");

        String layout=Files.readString(Path.of("app/src/main/java/com/example/engine/GenesisWorld.kt"));
        Pattern src=Pattern.compile("Genesis(?:Source|Record)\\(\"([^\"]+)\",\"[^\"]+\",(\\d+|DistrictPlan\\.BASEMENT),(-?[0-9.]+)f,(-?[0-9.]+)f,");
        Matcher m=src.matcher(layout);
        int sources=0,logs=0,steps=0;
        while(m.find()){
            String id=m.group(1);int f=m.group(2).equals("DistrictPlan.BASEMENT")?DistrictPlan.BASEMENT:Integer.parseInt(m.group(2)),x=Math.round(Float.parseFloat(m.group(3))),z=Math.round(Float.parseFloat(m.group(4)));
            steps+=path(f,x,z,id);
            if(id.startsWith("source_"))sources++;else logs++;
        }
        require(sources==7&&logs==28,"expected seven source identities and twenty-eight authored logs, actual "+sources+"/"+logs);
        pass("all "+sources+" sources and "+logs+" logs reachable on actual A* topology");

        Pattern lift=Pattern.compile("GenesisLift\\(\"([^\"]+)\",(\\d+),(\\d+),(-?[0-9.]+)f,(-?[0-9.]+)f\\)");
        m=lift.matcher(layout);int lifts=0;
        while(m.find()){
            int f=Integer.parseInt(m.group(2)),dest=Integer.parseInt(m.group(3)),x=Math.round(Float.parseFloat(m.group(4))),z=Math.round(Float.parseFloat(m.group(5)));
            steps+=path(f,x,z,m.group(1));path(dest,x,z,m.group(1)+" destination");lifts++;
        }
        require(lifts==18,"nine two-way lifts");
        pass("nine lift pairs have real supported landings");

        int connectors=0;
        for(DistrictPlan.ConnectorSpec c:DistrictPlan.connectors()){
            require(!DistrictPlan.blocked(c.x0-0.5f*c.ux,c.z0-0.5f*c.uz,c.lower,0.25f),"lower landing "+c.id);
            require(!DistrictPlan.blocked(c.x1+0.5f*c.ux,c.z1+0.5f*c.uz,c.upper,0.25f),"upper landing "+c.id);
            require(!DistrictPlan.blocked(c.x0,c.z0,c.lower,0.25f)&&DistrictPlan.supported(c.x1,c.z1,c.upper),"connector endpoints "+c.id);
            for(float d=0.3f;d<c.length-0.1f;d+=0.2f) {
                require(!DistrictPlan.supported(c.x0+c.ux*d,c.z0+c.uz*d,c.upper),"deck crosses shaft "+c.id);
            }
            connectors++;
        }
        require(connectors==13,"thirteen physical ramps/stairs");
        pass("thirteen continuous ramp/stair connectors have unobstructed shafts and valid deck landings");

        path(0,76,-14,"foundry kiln");path(2,14,78,"nursery canopy");
        int[] repeated=NAV[0].route(76,-14,-14,62);
        require(repeated.length>100,"cross-world navigation"); 
        require(NAV[0].route(0,0,200,0).length==0,"out-of-world goal rejected");
        require(NAV[0].route(Float.NaN,0,0,0).length==0,"nonfinite rejected");
        pass("cross-world A*, reusable search state and invalid-goal guard");
        System.out.println("Districts checks: "+passed+"/6 PASS");
    }
}
