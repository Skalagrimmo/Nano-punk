import com.example.engine.*;
public final class ResonanceCheck {
    static int passed;
    static void req(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static void pass(String m){passed++;System.out.println("PASS "+m);}
    static SentinelBrain.Target target(int f,float x,float z){return new SentinelBrain.Target(f,x,z,false);}
    public static void main(String[] args){
        ResonanceField field=new ResonanceField();
        req(ResonanceField.stepRadius(.2f,0)<ResonanceField.stepRadius(1,0),"analog noise");
        req(ResonanceField.stepRadius(1,1)==0,"stable silence");
        req(ResonanceField.stepRadius(1,0)<ResonanceField.damp(16,0),"dash carries farther");
        req(ResonanceField.sensitivity(1)>ResonanceField.sensitivity(0)&&ResonanceField.sensitivity(0)>ResonanceField.sensitivity(2),"species hearing");
        field.emit(0,0,-28,7,.65f);
        req(field.listen(0,0,-20,0,0)==null,"Fold hears beyond radius");
        req(field.listen(0,0,-20,1,0)!=null,"Arc long range");
        req(field.listen(0,0,-22,2,0)==null,"Coil hears beyond radius");
        pass("analog walking, dash, coherence and variant hearing range");
        req(ResonanceField.transmission(0,-25,-16,-25,-12)==.42f,"wall attenuation");
        req(ResonanceField.transmission(2,0,29,-14,60)==0,"unsupported gap");
        req(ResonanceField.transmission(0,0,-28,0,-20)==1,"clear vibration");
        req(field.listen(1,0,-28,1,0)==null,"different floor");
        field.reset();field.emit(0,-25,-16,7,1);
        req(field.listen(0,-25,-12,0,0)==null,"partition muffles footstep");
        field.emit(0,-25,-16,16,1);
        req(field.listen(0,-25,-12,0,0)!=null,"dash vibrates through wall");
        pass("decks and voids isolate vibration; partitions attenuate, not teleport");
        field.reset();long id=field.emit(0,0,-28,7,.65f);
        req(field.listen(0,0,-27,0,id)==null,"duplicate event");
        req(field.listen(0,0,-27,0,0)!=null,"missing live sound");
        field.tick(.66f);req(field.listen(0,0,-27,0,0)==null,"expired sound");
        for(int i=0;i<30;i++)field.emit(0,0,-28,7,1);
        req(field.listen(0,0,-27,0,0).serial==id+30,"bounded queue newest event");
        field.reset();
        req(field.listen(0,0,-27,0,0)==null,"reset sound");
        pass("serial consumption, bounded queue, expiry and reset");
        SentinelNavigator nav=new SentinelNavigator();
        int[] floors={0,1,0,1,0,2};
        float[][] watchers={{24,24},{16,2},{66,-18},{78,8},{16,58},{-14,60}};
        var devices=ResonanceField.devices();
        for(int i=0;i<devices.length;i++){
            var d=devices[i];float[] p=watchers[i];
            req(d.floor==floors[i]&&!DistrictPlan.blocked(d.x,d.z,d.floor,.65f),"invalid device "+d.id);
            req(!nav.route(d.floor,p[0],p[1],d.floor,d.x,d.z,false).isEmpty(),"no sentinel route "+d.id);
            req(field.arm(d.id,0),"arming "+d.id);
            req(!field.arm(d.id,0)&&field.armed(d.id),"cooldown/pending "+d.id);
            req(field.listen(d.floor,d.x,d.z,1,0)==null,"premature vibration");
            field.tick(1.19f);req(field.listen(d.floor,d.x,d.z,1,0)==null,"premature vibration");
            field.tick(.02f);req(!field.armed(d.id)&&field.listen(d.floor,d.x,d.z,1,0)!=null,"no delayed vibration");
            req(field.listen(d.floor,p[0],p[1],i==1||i==3?1:i==4?2:0,0)!=null,"patrol cannot hear "+d.id);
            field.tick(11f);req(field.remaining(d.id)==0&&field.arm(d.id,1),"device not reusable");
            field.tick(1.3f);req(field.listen(d.floor,d.x,d.z,1,0)==null,"stable device makes hostile stimulus");
            field.reset();
        }
        pass("six navigable devices near existing patrols; delayed lure, cooldown, stable silence");
        var home=target(0,0,-28);var sound=target(0,0,-23);
        var a=new SentinelBrain.Agent(0,0,0,-28,new SentinelBrain.Target[]{home});
        a.tick(.016f,null,sound,0,2.5f,nav);
        req(a.investigating()&&!a.alerted()&&a.lastKnown()==null,"sound grants visual alert");
        boolean reached=false;
        for(int i=0;i<650;i++){
            a.tick(.016f,null,0,2.5f,nav);
            if(Math.hypot(a.x-sound.x,a.z-sound.z)<.31f)reached=true;
        }
        req(reached&&a.mode==SentinelBrain.Mode.PATROL,"no search/return to patrol");
        req(Math.hypot(a.x-home.x,a.z-home.z)<.35f,"did not return to patrol route");
        pass("sound-only investigation travels to stimulus, sweeps, returns to patrol");
        a.tick(.016f,null,sound,0,2.5f,nav);
        var visible=target(0,1,-25);
        a.tick(.016f,visible,sound,0,2.5f,nav);
        req(a.alerted()&&!a.investigating()&&a.lastKnown()==visible,"sight priority");
        a.tick(.016f,null,sound,0,2.5f,nav);
        req(a.mode==SentinelBrain.Mode.SEARCH&&a.lastKnown()==visible,"sound overrides visual memory");
        a.interrupt();
        a.tick(.016f,null,sound,0,2.5f,nav);req(a.investigating(),"no investigation");
        a.interrupt();req(!a.investigating()&&!a.alerted(),"pulse does not clear search");
        a.tick(.016f,null,sound,.9f,2.5f,nav);req(!a.investigating(),"coherence did not suppress");
        pass("visual priority, pulse interruption and restored coherence");
        System.out.println("Resonance checks: "+passed+"/6 PASS");
    }
}
