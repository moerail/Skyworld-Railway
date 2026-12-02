package net.skyworld.skyatolite;
import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService;

public final class RestartRecoveryTest {
    public static void main(String[] args){
        var j=new SkyATOLitePlugin.Job();j.phase="RETURN_REVERSING";assert RestartRecovery.wasRunning(j);
        for(var phase:List.of("FAULT","PAUSED","RECOVERY_REQUIRED","RECOVERY_SR")){j.phase=phase;assert !RestartRecovery.wasRunning(j);}
        j.phase="RUNNING";j.overrideAdmin=UUID.randomUUID();assert !RestartRecovery.wasRunning(j);j.overrideAdmin=null;j.phase="RESTART_CHECK";
        var view=DepotLayoutTest.train(30,20,1000);var candidate=new AutomaticTrainService.RestartView(view.train(),UUID.randomUUID(),false,null,"READY","",null,1000);
        assert RestartRecovery.eligibility(candidate,view,false,"D",j,1000).equals("ELIGIBLE");
        var tripView=new AutomaticTrainService.View(view.train(),view.name(),view.members(),view.world(),view.x(),view.y(),view.z(),view.dx(),view.dy(),view.dz(),view.speedBlocksPerTick(),view.lengthBlocks(),view.observedAt(),view.integrity(),view.integrityReason(),view.integrityHeld(),"TR",view.owner(),view.status(),view.travelledBlocks(),view.header(),view.body());
        assert RestartRecovery.eligibility(candidate,tripView,false,"D",j,1000).equals("ELIGIBLE"):"STF READY attests its owned transient Trip; commit rechecks";
        assert !RestartRecovery.eligibility(new AutomaticTrainService.RestartView(view.train(),candidate.ticket(),false,null,"BLOCKED","",null,1000),tripView,false,"D",j,1000).equals("ELIGIBLE");
        assert !RestartRecovery.eligibility(candidate,view,true,"D",j,1000).equals("ELIGIBLE");
        assert !RestartRecovery.eligibility(candidate,view,false,null,j,1000).equals("ELIGIBLE");
        assert !RestartRecovery.eligibility(candidate,view,false,"D",j,2001).equals("ELIGIBLE");
        assert RestartRecovery.owner(candidate).equals(RestartRecovery.owner(candidate));
        assert !RestartRecovery.owner(candidate).equals(RestartRecovery.owner(new AutomaticTrainService.RestartView(view.train(),UUID.randomUUID(),false,null,"READY","",null,1000)));
        assert !RestartRecovery.eligibility(new AutomaticTrainService.RestartView(view.train(),candidate.ticket(),true,null,"READY","",null,1000),view,false,"D",null,1000).equals("ELIGIBLE");
        assert j.phase.equals("RESTART_CHECK")&&j.plan==null:"Readiness alone does not resume a driving plan";
        var graph=DepotLayoutTest.graph("switch","end");var oldOwner=UUID.randomUUID();j.owner=oldOwner;
        j.plan=graph.shortest(graph.locate(DepotLayoutTest.p(10),1,0,0),Topology.Target.pos(DepotLayoutTest.p(20)));
        j.journey=ManeuverPlanner.Journey.direct(j.plan);j.operation=java.util.concurrent.CompletableFuture.completedFuture("RELEASED");j.berth="OLD/L";
        j.authoritySession.accepted(1,List.of("am"));
        RestartRecovery.returning(j,RestartRecovery.owner(candidate),null,2);
        assert j.phase.equals("RETURN")&&!j.owner.equals(oldOwner)&&j.plan==null&&j.journey==null&&j.berth==null&&j.operation==null;
        assert !j.authoritySession.active()&&j.authorityOperation==null&&j.revision==2:"New return must acquire a new route and MA";
        System.out.println("PASS normal-job-only restart, manual/home/body fences, fresh boot ownership and no old trajectory resumption");
    }
}
