package net.skyworld.skyatolite;
import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;
public final class RestartBerthPlanTest {
    public static void main(String[] args){
        var g=DepotLayoutTest.graph("switch","end");var base=new DepotLayout(g,2,2).build(List.of(new DepotLayout.Mark("maintown/L4-2",DepotLayoutTest.p(60)))).get("maintown/L4-2");
        var slot=new DepotLayout.Slot(base.id(),base.spans(),60,48,63,true,false,"",1);
        var v=DepotLayoutTest.train(62.741,56.991,1000);var middle=v.reference(1);
        var saved=new ParkingTarget(middle.world(),middle.x(),middle.y(),middle.z(),slot.id());
        var check=ReturnBerthGuard.check(slot,saved,.5,()->DepotLayout.extent(g,v).lengthBlocks());
        assert check.kind()==ReturnBerthGuard.Kind.NO_SPACE:check;
        var d=RestartBerthPlan.assess(g,slot,saved,v,.5);assert d.adjustment()&&d.fit()!=null;
        assert Math.abs(d.fit().D_Location()-59.125)<1e-5:d;
        assert saved.contains(v)&&v.reference(1).equals(middle):"Planning never teleports or edits the saved physical source";
        var narrow=new DepotLayout.Slot(base.id(),base.spans(),60,59,60,true,false,"",1);
        assert RestartBerthPlan.assess(g,narrow,saved,v,.5).fit()==null:"No fit must use normal alternate-berth return, not widen boundaries";
        try{RestartBerthPlan.assess(g,slot,saved,DepotLayoutTest.train(20,14.25,1000),.5);throw new AssertionError();}catch(IllegalArgumentException expected){}
        var corrected=DepotLayoutTest.train(62,56.25,1000);
        assert !RestartBerthPlan.assess(g,slot,saved,corrected,.5).adjustment();
        var job=RestartRecovery.adjustment(v.train(),"maintown",null,1);assert job.depotOnly&&job.routeSnapshot.points.isEmpty()&&job.routeSnapshot.depots.equals(Set.of("maintown"));
        var restart=new RestartView(v.train(),UUID.randomUUID(),true,saved,"READY","",null,1000);
        assert RestartRecovery.eligibility(restart,v,false,"maintown",job,1000).equals("ELIGIBLE");
        RestartRecovery.returning(job,RestartRecovery.owner(restart),null,1);
        assert job.phase.equals("RETURN")&&job.depotOnly&&job.plan==null&&!job.authoritySession.active();
        System.out.println("PASS production berth 48-63/6.75 centre clamp, alternate-slot requirement, unchanged source and persisted depot-only restart adjustment");
    }
}
