package net.skyworld.skyatolite;
import com.google.gson.Gson;
import net.skyworld.sta.api.v8.OperatingNetworkService.*;
public final class ManeuverProjectionTest {
    public static void main(String[] args){
        var g=ManeuverPlannerTest.graph(100,1);var v=ManeuverPlannerTest.train(false);var j=new SkyATOLitePlugin.Job();j.revision=g.revision;j.train=v.train();j.phase="PICKUP";j.reason="waiting";
        j.journey=ManeuverPlanner.pickup(g,v,Topology.Target.pos(new Topology.Pos("world",30.5,64.0625,.5)),p->true,.4,ManeuverPlannerTest.deadline());j.plan=j.journey.first();
        var intent=ManeuverProjection.project(j,g,v,7.5,1000);
        assert intent.planningOnly()&&intent.totalLegs()==2&&intent.currentLeg()==1&&intent.remainingReversals()==1;
        assert intent.legs().get(1).reverseBefore()&&intent.legs().get(1).reversalAt().equals(intent.legs().getFirst().stop());
        assert intent.legs().getFirst().segments().getFirst().points().size()>1;
        var copy=new Gson().fromJson(new Gson().toJson(intent),ManeuverIntent.class);assert copy.equals(intent);
        j.maneuverLeg=1;j.phase="PICKUP_RELEASE";assert ManeuverProjection.project(j,g,v,7.5,1000).remainingReversals()==1;
        j.phase="PICKUP";var completed=ManeuverProjection.project(j,g,v,7.5,1000);assert completed.remainingReversals()==0&&completed.currentLeg()==2&&completed.legs().size()==1;
        assert ManeuverProjection.project(j,g,v,7.5,2001)==null;assert ManeuverProjection.project(j,g,v,7.5,999)==null;
        j.revision++;assert ManeuverProjection.project(j,g,v,7.5,1000)==null;
        var oldTrain=new Train(v.train(),v.name(),"D","L","RUNNING","PICKUP","",null,null,1000,true);
        assert oldTrain.intention()==null:"Old provider train constructors remain compatible";
        try{new ManeuverIntent(1,1000,"","",1,1,0,7.5,false,java.util.List.of());throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS immutable advisory intent, route-following segments, explicit turnback points, remaining-leg progress, freshness/revision fences and legacy constructors");
    }
}
