import com.example.engine.Reconstitution;

/** Standalone, deterministic validation of network, save reconstruction and AI profiles. */
public final class ReconstitutionCheck {
    static int count;
    static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void check(String title){count++;System.out.println("PASS "+title);}
    static final String[] IDS={"source_archive","source_conduit","source_crown","source_kiln",
        "source_relay","source_root","source_canopy"};
    static final int[] LOCAL={7,24,96};
    static final float[] X={0,60,0}, Z={0,0,60};
    static void run(Reconstitution w,int mask){
        for(int i=0;i<700;i++)w.tick(mask,0.016f);
    }
    public static void main(String[] args){
        int seen=0;
        for(String id:IDS){int b=Reconstitution.bit(id);require(Integer.bitCount(b)==1&&(seen&b)==0,"source ID");seen|=b;}
        require(seen==Reconstitution.ALL&&Reconstitution.bit("unknown")==0,"mask identity");
        check("seven durable source identities, unknown records cannot energize a district");

        Reconstitution world=new Reconstitution();
        int east=Reconstitution.bit("source_conduit")|Reconstitution.bit("source_relay");
        int north=Reconstitution.bit("source_crown")|Reconstitution.bit("source_root");
        world.snap(Reconstitution.bit("source_relay"));
        require(world.power(1)==0&&world.life(1)==0,"one endpoint should not create carrier");
        world.snap(east);
        require(world.power(1)==1&&world.power(0)==0.5f&&world.power(2)==0,"east bridge");
        world.snap(north);
        require(world.power(2)==1&&world.power(0)==0.5f&&world.power(1)==0,"north bridge");
        check("both carrier links require their two distinct endpoints");

        for(int m=0;m<=Reconstitution.ALL;m++){
            world.snap(m);
            for(int d=0;d<3;d++){
                boolean full=(m&LOCAL[d])==LOCAL[d];
                boolean link=d==0?(Reconstitution.east(m)||Reconstitution.north(m)):
                    d==1?Reconstitution.east(m):Reconstitution.north(m);
                require(world.memoryReady(d)==(full&&link),"memory gate "+m+"/"+d);
                require((world.life(d)==1)==(full&&Reconstitution.east(m)&&Reconstitution.north(m)),"life gate "+m+"/"+d);
                require(world.baselineAt(X[d],Z[d])>=0&&world.baselineAt(X[d],Z[d])<=1.000001f,"bounded baseline");
            }
            require(world.allLiving()==(m==127),"no premature ending");
        }
        check("all 128 source subsets: correct local memory gates, life prerequisites and no early completion");

        world.snap(0);
        world.tick(127,0.016f);
        require(!world.allLiving()&&!world.memoryReady(0)&&world.life(0)==0,"no instant full state");
        run(world,127);
        require(world.allLiving()&&world.memoryReady(0)&&world.memoryReady(1)&&world.memoryReady(2),"eventual completion");
        for(int d=0;d<3;d++)require(Math.abs(world.baselineAt(X[d],Z[d])-1f)<0.00001f,"full baseline");
        check("time-based structure -> carrier -> memories and life; all regions become stable");

        for(int m=0;m<=127;m++){
            Reconstitution live=new Reconstitution(),restored=new Reconstitution();
            run(live,m);restored.snap(m);
            for(int d=0;d<3;d++)require(live.baseline(d)==restored.baseline(d)&&live.memory(d)==restored.memory(d)
                &&live.life(d)==restored.life(d),"migration "+m+"/"+d);
        }
        check("all 128 partial saves converge to the same derived state after reopening");

        world.snap(east|24);
        for(float x=31.99f;x<40;x+=0.01f){
            require(Math.abs(world.baselineAt(x,0)-world.baselineAt(x+.01f,0))<.005f,"east step");
            require(Math.abs(world.baselineAt(0,x)-world.baselineAt(0,x+.01f))<.005f,"north step");
        }
        require(world.baselineAt(60,0)>world.baselineAt(0,60),"different district state");
        check("regional coherence interpolates continuously across both boundaries");

        Reconstitution.Sentinel fold=Reconstitution.sentinel(0),arc=Reconstitution.sentinel(1),coil=Reconstitution.sentinel(2);
        require(fold.pursuit>arc.pursuit&&fold.pursuit>coil.pursuit,"fold pursuer");
        require(arc.detection>fold.detection&&arc.detection>coil.detection,"arc watcher");
        require(coil.patrol>fold.patrol&&coil.patrol>arc.patrol,"coil patrol");
        for(int i=0;i<3;i++){
            var p=Reconstitution.sentinel(i);
            require(p.speed(false,.7f)<p.speed(false,0)&&p.speed(true,1)>0,"gradual stabilization");
        }
        require(coil.speed(false,.7f)/coil.patrol<arc.speed(false,.7f)/arc.patrol,"distinct response");
        check("three AI profiles differ in detection, travel and response to coherence");
        System.out.println("Reconstitution checks: "+count+"/7 PASS");
    }
}
