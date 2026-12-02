package net.skyworld.skyatolite;
import java.util.*;
import com.google.gson.Gson;
import net.skyworld.sta.api.v8.AutomaticTrainService.ControlState;
public final class OrphanOverridePolicyTest {
    public static void main(String[] args){
        var v=DepotHandoverTest.view(1000,0);var state=new ControlState(v.train(),true,false,false,null,1000);
        assert OrphanOverridePolicy.eligibility(state,v,1000).equals("ELIGIBLE");
        assert !OrphanOverridePolicy.eligibility(null,v,1000).equals("ELIGIBLE");
        assert !OrphanOverridePolicy.eligibility(state,v,2001).equals("ELIGIBLE");
        assert !OrphanOverridePolicy.eligibility(new ControlState(UUID.randomUUID(),true,false,false,null,1000),v,1000).equals("ELIGIBLE");
        assert !OrphanOverridePolicy.eligibility(new ControlState(v.train(),false,false,false,null,1000),v,1000).equals("ELIGIBLE");
        assert OrphanOverridePolicy.eligibility(new ControlState(v.train(),false,false,true,null,1000),v,1000).equals("ELIGIBLE");
        assert !OrphanOverridePolicy.eligibility(new ControlState(v.train(),true,true,false,null,1000),v,1000).equals("ELIGIBLE");
        assert OrphanOverridePolicy.eligibility(new ControlState(v.train(),true,true,false,UUID.randomUUID(),1000),v,1000).equals("ELIGIBLE");
        var sal=new SkyATOLitePlugin.State();var j=new SkyATOLitePlugin.Job();j.train=v.train();j.owner=UUID.randomUUID();j.overrideAdmin=UUID.randomUUID();j.overrideAuthorityReleased=true;j.phase="OVERRIDE_CONFIRM";j.line="";
        sal.orphanOverrides.put(j.train,j);sal.manualStandby.add(j.train);
        var restored=new Gson().fromJson(new Gson().toJson(sal),SkyATOLitePlugin.State.class);assert restored.jobs.isEmpty()&&restored.orphanOverrides.size()==1;
        var recovery=restored.orphanOverrides.get(j.train);OrphanOverridePolicy.restart(recovery);
        assert !recovery.overrideAuthorityReleased&&recovery.phase.equals("OVERRIDE_STOP")&&recovery.overrideAdmin.equals(j.overrideAdmin):"Restart must re-prove old authority withdrawal";
        assert new Gson().fromJson("{}",SkyATOLitePlugin.State.class).orphanOverrides!=null;
        System.out.println("PASS orphan-only provenance, fresh identity, real-owner checks, separate persistent recovery queue and restart revalidation");
    }
}
