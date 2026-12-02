package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v6.OperationalAuthorityService.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;

public final class SalDiagnosticsTest {
    static Grant grant(UUID train,UUID owner){return new Grant(UUID.randomUUID(),train,owner,UUID.randomUUID(),1,"FS",true,1,"e",10,10,30,List.of(new Segment("e",0,10)),1003,1015);}
    static Snapshot snapshot(long at,List<Grant> grants,List<PendingSr> sr){return new Snapshot(6,UUID.randomUUID(),1,at,1,"AVAILABLE",grants,sr);}
    public static void main(String[] args){
        var v=DepotHandoverTest.view(1000,0);var d=DepotHandoverTest.desk;var j=new SkyATOLitePlugin.Job();j.train=v.train();j.owner=UUID.randomUUID();j.phase="RECOVERY_REQUIRED";j.line="L";j.reason="旧控制权失效";
        assert ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(),List.of()),1000);
        assert ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(grant(UUID.randomUUID(),j.owner),grant(v.train(),d.lease())),List.of()),1000):"Other trains and the actual manual lease do not block retirement";
        assert !ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(grant(v.train(),j.owner)),List.of()),1000);
        assert !ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(),List.of(new PendingSr(v.train(),"T",j.owner,j.owner,1000))),1000);
        assert !ManualTaskRetirement.allowed(j,d,v,null,1000);
        assert !ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(),List.of()),2001);
        j.overrideAdmin=UUID.randomUUID();assert !ManualTaskRetirement.allowed(j,d,v,snapshot(1000,List.of(),List.of()),1000);j.overrideAdmin=null;
        var text=SalInfo.train(v,true,"旧任务许可尚未释放",j,1000);
        assert text.contains("RECOVERY_REQUIRED")&&text.contains("旧任务许可尚未释放")&&text.contains("覆盖牌位=true")&&text.contains("TIMS=COMPLETE");
        assert j.phase.equals("RECOVERY_REQUIRED")&&j.reason.equals("旧控制权失效"):"Diagnostics never mutate jobs";
        assert SalCommandUi.help(false).stream().anyMatch(s->s.contains("/sal info"));
        System.out.println("PASS per-train stale-task retirement, old grant/SR/freshness/override fences and read-only diagnostic explanations");
    }
}
