import com.example.engine.Morphogenesis;
import java.util.Arrays;

/** Standalone geometry and simulation tests; no Android/Gradle dependencies. */
public final class MorphogenesisCheck {
    private static int passed;
    private static void require(boolean b,String label) { if(!b) throw new AssertionError(label); }
    private static void near(float a,float b,float epsilon,String label) {
        require(Math.abs(a-b)<=epsilon,label+" actual="+a+" expected="+b);
    }
    private static void pass(String text) { passed++;System.out.println("PASS "+text); }
    private static float maxDelta(float[] a,float[] b) {
        float d=0;
        for(int i=0;i<a.length;i+=3) {
            float x=a[i]-b[i],y=a[i+1]-b[i+1],z=a[i+2]-b[i+2];
            d=Math.max(d,(float)Math.sqrt(x*x+y*y+z*z));
        }
        return d;
    }
    private static int find(int[] p,int i) { while(p[i]!=i) i=p[i];return i; }

    public static void main(String[] args) {
        for(int form=0;form<Morphogenesis.FORMS;form++)for(boolean fine:new boolean[]{true,false}) {
            int[] parent=new int[Morphogenesis.VERTICES];
            boolean[] used=new boolean[parent.length];
            for(int i=0;i<parent.length;i++)parent[i]=i;
            int count=0;
            for(boolean web:new boolean[]{false,true}){
                for(int i=0;i<Morphogenesis.edgeCount(form,fine,web);i++){
                    int a=Morphogenesis.edgeVertex(form,fine,web,i,0),b=Morphogenesis.edgeVertex(form,fine,web,i,1);
                    require(a>=0&&a<Morphogenesis.vertexCount(form)&&b>=0&&b<Morphogenesis.vertexCount(form)&&a!=b,"valid indices");
                    parent[find(parent,a)]=find(parent,b);used[a]=used[b]=true;count++;
                }
            }
            int root=find(parent,0),n=0;
            for(int i=0;i<parent.length;i++){
                require(used[i]==Morphogenesis.used(form,fine,i),"projection mask");
                if(used[i]){require(find(parent,i)==root,"single connected lattice");n++;}
            }
            require(fine?n==Morphogenesis.vertexCount(form):n<Morphogenesis.vertexCount(form),"LOD vertex budget");
            require(count<=(fine?96:68),"bounded wire cost");
        }
        pass("three independent connected topologies in both LODs");
        Morphogenesis.Mesh mesh=new Morphogenesis.Mesh();
        float[][] forms=new float[3][];
        for(int i=0;i<3;i++) {
            mesh.build(new Morphogenesis.State(i,23));
            forms[i]=mesh.xyz.clone();
        }
        for(int i=0;i<3;i++) require(maxDelta(forms[i],forms[(i+1)%3])>0.65f,"recognizable starting silhouettes");
        // Crawler reaches the deck; crown floats and spreads radially; ring stays compact.
        float crawlerMin=0,arcMin=0;for(int i=1;i<forms[0].length;i+=3)crawlerMin=Math.min(crawlerMin,forms[0][i]);for(int i=1;i<forms[1].length;i+=3)arcMin=Math.min(arcMin,forms[1][i]);
        require(crawlerMin<-1.35f&&arcMin>-.85f,"crawler feet and suspended radial crown distinct");
        pass("three distinct starting forms");

        float worstBound=0,worstStep=0,minY=0;
        for(int variant=0;variant<3;variant++) {
            for(int seed:new int[]{0,23,1000,-8463}) {
                Morphogenesis.State state=new Morphogenesis.State(variant,seed);
                mesh.build(state);
                float[] previous=mesh.xyz.clone();
                for(int tick=0;tick<4000;tick++) {
                    state.advance(0.016f,1f,tick%500>200,(float)Math.sin(tick*0.016), (float)Math.cos(tick*0.016));
                    mesh.build(state);
                    worstStep=Math.max(worstStep,maxDelta(mesh.xyz,previous));
                    for(int i=0;i<mesh.xyz.length;i+=3) {
                        float x=mesh.xyz[i],y=mesh.xyz[i+1],z=mesh.xyz[i+2];
                        require(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z),"finite vertex");
                        worstBound=Math.max(worstBound,(float)Math.sqrt(x*x+y*y+z*z));
                        minY=Math.min(minY,y);
                    }
                    System.arraycopy(mesh.xyz,0,previous,0,previous.length);
                }
            }
        }
        require(worstBound<Morphogenesis.BOUND,"frustum bounding sphere");
        require(minY>-1.5f,"lattice above existing deck");
        require(worstStep<0.22f,"no popping at wrap or shape transition: "+worstStep);
        pass("48,000 ticks across all forms, finite vertices, envelope and continuous transitions (max vertex step "+worstStep+" m)");

        Morphogenesis.State frozen=new Morphogenesis.State(2,514);
        for(int i=0;i<100;i++) frozen.advance(0.016f,1f,true,1f,0f);
        mesh.build(frozen);
        float[] still=mesh.xyz.clone();
        float phase=frozen.phase(),cycle=frozen.cycle(),heading=frozen.heading(),alert=frozen.alert(),motion=frozen.motion();
        for(int i=0;i<157;i++)frozen.advance(0.016f,0f,false,-1f,0f);
        mesh.build(frozen);
        require(Arrays.equals(still,mesh.xyz),"identical mesh while frozen");
        require(phase==frozen.phase()&&cycle==frozen.cycle()&&heading==frozen.heading()&&alert==frozen.alert()&&motion==frozen.motion(),"all pose channels frozen");
        pass("pulse freezes full pose, not merely translation");

        Morphogenesis.State regular=new Morphogenesis.State(0,0),slow=new Morphogenesis.State(0,0);
        for(int i=0;i<100;i++) {
            regular.advance(0.016f,1f,false,0f,0f);
            slow.advance(0.016f,0.35f,false,0f,0f);
        }
        near(slow.phase()/regular.phase(),0.35f,0.0001f,"phase rate");
        near(slow.cycle()/regular.cycle(),0.35f,0.0001f,"form rate");
        pass("35 percent slow recovery drives both phase and morph cycle");

        mesh.build(frozen);float[] before=mesh.xyz.clone();
        frozen.advance(0.016f,0.35f,false,-1f,0f);mesh.build(frozen);
        float delta=maxDelta(before,mesh.xyz);
        require(delta>0f&&delta<0.10f,"slow, continuous thaw");
        pass("thaw resumes from the frozen pose without a reset");

        Morphogenesis.State tension=new Morphogenesis.State(1,0);
        for(int i=0;i<100;i++)tension.advance(0.016f,1f,true,1f,0f);
        near(tension.alert(),1f,0.001f,"alert extension");
        for(int i=0;i<100;i++)tension.advance(0.016f,1f,false,1f,0f);
        near(tension.alert(),0f,0.001f,"relaxed shape");
        pass("alert and relaxation are gradual, reversible channels");
        System.out.println("Morphogenesis checks: "+passed+"/7 PASS");
    }
}
