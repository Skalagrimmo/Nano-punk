import com.example.engine.DistrictPlan;
import com.example.engine.SurfacePlan;
import com.example.engine.ViewFrustum;
import com.example.ui.render.SurfaceRaster;
import java.util.List;

public final class ShaftsCheck {
    static int passed;
    static void req(boolean v,String m){if(!v)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static boolean overlap(float[] a,float[] b){
        return Math.min(a[2],b[2])-Math.max(a[0],b[0])>0.00001f &&
            Math.min(a[3],b[3])-Math.max(a[1],b[1])>0.00001f;
    }
    public static void main(String[] args){
        int shafts=0;
        for(var c:DistrictPlan.connectors()){
            // All of the stair's actual width, not only centreline, is clear.
            for(float d=0.08f;d<c.length-0.07f;d+=0.16f)
                for(float lateral=-c.halfWidth;lateral<=c.halfWidth;lateral+=0.14f){
                    float x=c.x0+c.ux*d+c.uz*lateral,z=c.z0+c.uz*d-c.ux*lateral;
                    req(!DistrictPlan.supported(x,z,c.upper),"ceiling over "+c.id+" at "+d+"/"+lateral);
                }
            req(DistrictPlan.supported(c.x1,c.z1,c.upper),"top seam unsupported "+c.id);
            req(!DistrictPlan.blocked(c.x1+c.ux*.5f,c.z1+c.uz*.5f,c.upper,.25f),"top landing obstructed");
            req(!DistrictPlan.blocked(c.x0-c.ux*.5f,c.z0-c.uz*.5f,c.lower,.25f),"foot obstructed");
            shafts++;
        }
        req(shafts==13,"connector count");
        pass("all thirteen full-width shafts clear the entire upper floor; real supported landing seams");

        int total=0;
        for(int f=0;f<DistrictPlan.FLOORS;f++){
            float[][] decks=DistrictPlan.decks(f),raw=DistrictPlan.originalDecks(f);
            for(int i=0;i<decks.length;i++)for(int j=i+1;j<decks.length;j++)
                req(!overlap(decks[i],decks[j]),"coplanar overlapping deck rectangles");
            for(float[] w:DistrictPlan.walls(f))
                req(!DistrictPlan.shaftInterior((w[0]+w[2])*.5f,(w[1]+w[3])*.5f,f),"unsupported wall spans shaft");
            // Independently compare the resulting topology against the original
            // union minus exact connector shafts at quarter-metre sample centres.
            for(float x=DistrictPlan.MIN+.125f;x<DistrictPlan.MAX;x+=.5f)
                for(float z=DistrictPlan.MIN+.125f;z<DistrictPlan.MAX;z+=.5f){
                    boolean expected=false;
                    for(float[] p:raw)if(x>=p[0]&&x<=p[2]&&z>=p[1]&&z<=p[3]){expected=true;break;}
                    expected=expected&&!DistrictPlan.shaftInterior(x,z,f);
                    req(DistrictPlan.supported(x,z,f)==expected,"changed unrelated deck topology "+f+" "+x+","+z);
                }
            total+=decks.length;
        }
        pass(total+" non-overlapping deck sections preserve the original union minus shafts");

        List<SurfacePlan.Panel> panels=SurfacePlan.architecture();
        for(var p:panels)if(p.kind==SurfacePlan.DECK){
            float[] r={p.xyz[0],p.xyz[2],p.xyz[6],p.xyz[8]};
            for(var c:DistrictPlan.connectors())if(p.floor==c.upper)
                req(!overlap(r,c.shaft()),"solid plate spans shaft "+c.id);
        }
        pass("no solid surface panel crosses a shaft");

        ViewFrustum frustum=new ViewFrustum();
        frustum.configure(1280,720,400);
        req(frustum.intersects(19,0,10,2),"wide side plane false negative");
        req(frustum.intersects(0,11.5f,10,2),"top plane false negative");
        req(!frustum.intersects(22,0,10,2),"unseen sphere accepted");
        frustum.configure(720,1280,400);
        req(frustum.intersects(0,19,10,2),"portrait side plane false negative");
        pass("conservative normalised side-plane culling in both orientations");

        SurfaceRaster raster=new SurfaceRaster();
        final int color=0xff58687a;
        float[] v=new float[12];
        // Four coplanar tiles fill the camera view. They cross the near
        // plane as it turns; no square can disappear on either screen side.
        for(int i=0;i<180;i++){
            float yaw=(float)Math.sin(i*.09)*.35f,pitch=(float)Math.cos(i*.072)*.18f;
            float cy=(float)Math.cos(yaw),sy=(float)Math.sin(yaw),cp=(float)Math.cos(pitch),sp=(float)Math.sin(pitch);
            raster.begin(i%2==0?1280:720,i%2==0?720:1280);
            for(int a=-1;a<1;a++)for(int b=-1;b<1;b++){
                float x0=a*200f,x1=(a+1)*200f,y0=b*200f,y1=(b+1)*200f;
                float[] q={x0,y0,5,x1,y0,5,x1,y1,5,x0,y1,5};
                for(int k=0;k<12;k+=3){
                    float tx=q[k]-.15f,ty=q[k+1]-.1f,tz=q[k+2];
                    float x=tx*cy-tz*sy,z=tx*sy+tz*cy;
                    v[k]=x;v[k+1]=ty*cp-z*sp;v[k+2]=ty*sp+z*cp;
                }
                raster.quad(v,color);
            }
            int gaps=0;
            for(int p:raster.pixels())if(p!=color)gaps++;
            req(gaps==0,"crack or uncovered side pixel at frame "+i+" ("+gaps+")");
        }
        pass("180 rotating portrait/landscape frames, zero cracks across clipping-plane tile seams");

        raster.begin(1280,720);
        raster.quad(new float[]{-2,-2,5,2,-2,5,2,2,5,-2,2,5},color);
        raster.quad(new float[]{-2,-2,4.99999f,2,-2,4.99999f,2,2,4.99999f,-2,2,4.99999f},0xff000000);
        req(raster.pixels()[raster.height()/2*raster.width()+raster.width()/2]==color,"coplanar near-equal tie");
        for(int d=0;d<3;d++)for(int kind=0;kind<4;kind++){
            req(SurfaceRaster.material(d,kind,1,.9f,1,54)==SurfaceRaster.VOID,"far cull visible jump");
            req(SurfaceRaster.material(d,kind,0,0,0,80)==SurfaceRaster.VOID,"fog not opaque");
        }
        pass("near-equal depth ties stable and material fades fully before far culling");
        System.out.println("Shafts checks: "+passed+"/6 PASS");
    }
}
