package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService;

/** A restart discards driving intent; only normal prior tasks may become new return jobs. */
final class RestartRecovery {
    static boolean wasRunning(SkyATOLitePlugin.Job j){
        return j.overrideAdmin==null&&Set.of("PICKUP","PICKUP_RELEASE","PICKUP_REVERSING","RUNNING","DWELL","DWELL_PICKUP",
                "REVERSING","RETURN","RETURN_RELEASE","RETURN_REVERSING","REUSE_RELEASE","REUSE_REVERSING","FINISHING","RESTART_CHECK").contains(j.phase);
    }
    static String eligibility(AutomaticTrainService.RestartView restart,AutomaticTrainService.View view,boolean manual,String home,SkyATOLitePlugin.Job job,long now){
        if(manual)return "MANUAL_RESERVED";
        if(home==null)return "NO_SAL_HOME";
        if(view==null||now<view.observedAt()||now-view.observedAt()>1000||!view.bodyKnown()||view.speedBlocksPerTick()>.001)return "WAITING_BODY";
        // READY is STF's fresh, fenced attestation that any TR is its own transient TIMS Trip.
        // STF repeats that check atomically when committing restoration.
        if(view.mode().equals("PT")||view.mode().equals("TR")&&!restart.status().equals("READY"))return "PROTECTION_HOLD";
        if(restart.parked())return (job==null||job.depotOnly&&job.phase.equals("RESTART_CHECK")&&job.overrideAdmin==null)&&restart.target()!=null?"ELIGIBLE":"PARKING_STATE_MISMATCH";
        return job!=null&&job.phase.equals("RESTART_CHECK")&&job.overrideAdmin==null?"ELIGIBLE":"NO_RESTARTABLE_TASK";
    }
    static UUID owner(AutomaticTrainService.RestartView restart){
        return UUID.nameUUIDFromBytes(("SAL-RESTART:"+restart.train()+":"+restart.ticket()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    static SkyATOLitePlugin.Job adjustment(UUID train,String depot,net.skyworld.sta.api.v9.TopologyDependency dependency,long revision){
        var j=new SkyATOLitePlugin.Job();j.train=train;j.depot=depot;j.depotOnly=true;j.line="";j.phase="RESTART_CHECK";
        // Private return policy, never registered/published as an operating line.
        j.routeSnapshot=new SkyATOLitePlugin.Route("",0,0);j.routeSnapshot.depots.add(depot);
        j.routeSnapshot.dependency=dependency;j.dependency=dependency;j.revision=revision;return j;
    }
    static void returning(SkyATOLitePlugin.Job j,UUID owner,net.skyworld.sta.api.v9.TopologyDependency dependency,long revision){
        j.owner=owner;j.phase="RETURN";j.plan=null;j.journey=null;j.berth=null;j.parkingTarget=null;j.operation=null;
        j.dependency=dependency;j.revision=revision;j.reason="重启自检通过，重新申请许可先回库";j.retries=0;j.releaseRetries=0;j.returnReversed=false;
        j.authoritySession=new AuthoritySession();j.authorityOperation=null;j.authorityPath=List.of();j.nextRequest=0;
        j.tracking=new RouteTracking.State();j.returnGuard=new ReturnBerthGuard.State();j.fired.clear();
    }
}
