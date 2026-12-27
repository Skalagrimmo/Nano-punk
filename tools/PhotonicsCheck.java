import com.example.ui.render.PhotonField;

/** Run without Android SDK, Gradle, Robolectric, or network access. */
public final class PhotonicsCheck {
    private static int passed;
    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
    private static void near(float actual, float expected, String label) {
        require(Math.abs(actual - expected) < 0.0001f, label + ": " + actual);
    }
    private static void pass(String label) {
        passed++;
        System.out.println("PASS " + label);
    }
    private static int alpha(int c) { return (c >>> 24) & 255; }
    private static int red(int c) { return (c >>> 16) & 255; }
    private static int green(int c) { return (c >>> 8) & 255; }

    public static void main(String[] args) {
        PhotonField.Sample s = new PhotonField.Sample();
        float[] limits = {25f,25f,25f};
        PhotonField.sample(new float[]{0,20,60}, new float[]{0,400,3600},
            new float[]{0,0,0}, limits, s);
        near(s.coherence,0f,"dormant coherence");
        near(s.front,0f,"dormant front");
        near(s.emission,0.12f,"dormant emission");
        pass("dormant sources never stabilize");

        for (float radius : new float[]{0,0.6f,8,25}) {
            for (float d = 0; d < 40; d += 0.125f) {
                float expected = radius <= 0 ? 0 : Math.max(0,Math.min(1,(radius-d)/2));
                near(PhotonField.coherence(d,radius),expected,"world coherence agreement");
            }
        }
        near(PhotonField.warpAmplitude(0),1,"unstable displacement");
        near(PhotonField.warpAmplitude(1),0,"stable displacement");
        pass("coherence matches world rule and extinguishes warp");

        require(PhotonField.front(9.3f,10,25)>0.99f,"front center");
        near(PhotonField.front(5,10,25),0,"behind wave");
        near(PhotonField.front(20,10,25),0,"ahead of wave");
        near(PhotonField.front(24.3f,25,25),0,"completed wave");
        PhotonField.sample(new float[]{9.3f,3,60},new float[]{86,9,3600},
            new float[]{10,25,0},limits,s);
        near(s.coherence,1,"overlapping stable region");
        near(s.front,0,"overlap suppresses false front");
        pass("finite moving front, settles and respects overlap");

        PhotonField.sample(new float[]{2,20,60},new float[]{4,400,3600},
            new float[]{25,0,0},limits,s);
        float closeEmission=s.emission;
        PhotonField.sample(new float[]{2,20,60},new float[]{104,400,3600},
            new float[]{25,0,0},limits,s);
        require(s.emission<closeEmission,"emission decays vertically");
        near(s.coherence,1,"coherence still horizontal");
        pass("local light is 3D but world stability unchanged");

        int base=PhotonField.color(0,0,0,0,3,0);
        int stable=PhotonField.color(0,1,0,0,3,0);
        int front=PhotonField.color(0,0.5f,1,0.1f,3,0);
        require(base!=stable&&stable!=front,"distinct material states");
        require(red(front)>green(front),"amber shift at front");
        require(green(stable)>red(stable),"teal order");
        require(alpha(stable)>alpha(base),"stable light brighter");
        require(alpha(PhotonField.color(0,1,0,0,35,0))<alpha(stable),"depth decay");
        pass("state palette, amber front and distance exposure");

        near(PhotonField.lifeVisibility(0.9f),0,"dormant life");
        near(PhotonField.lifeVisibility(1),1,"restored life");
        require(alpha(PhotonField.color(4,0,0,1,2,1))==0,"hidden life");
        require(alpha(PhotonField.color(4,1,0,1,2,1))>0,"visible life");
        require(PhotonField.color(4,1,0,1,2,1)!=PhotonField.color(0,1,0,1,2,1),"life spectral distinction");
        pass("life emerges only as coherence approaches completion");

        for (int m : new int[]{0,1,3,4}) {
            for (int st=0;st<=10;st++) for (int fi=0;fi<=10;fi++) {
                int c=PhotonField.color(m,st/10f,fi/10f,1,0,1);
                require(alpha(c)>=0&&alpha(c)<=255,"valid packed alpha");
            }
        }
        near(PhotonField.depthFactor(0),1f,"near depth");
        near(PhotonField.depthFactor(100),0.1f,"far depth floor");
        require(PhotonField.GLOW_BUDGET==48,"bounded halo cost");
        pass("bounded exposure and halo budget");
        System.out.println("Photonics checks: "+passed+"/7 PASS");
    }
}
