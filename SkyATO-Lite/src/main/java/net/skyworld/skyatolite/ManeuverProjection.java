package net.skyworld.skyatolite;
import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService;
import net.skyworld.sta.api.v8.OperatingNetworkService.*;
final class ManeuverProjection {
    static Position pos(Topology.Pos p){return new Position(p.world(),p.x(),p.y(),p.z());}
    static Position endpoint(Topology.Plan plan){
        var end=plan.end();var path=end.edge().path();double at=end.offset();
        for(int i=1;i<path.size();i++){var a=path.get(i-1);var b=path.get(i);double span=b.distanceMeters()-a.distanceMeters();
            if(span>0&&at<=b.distanceMeters()+1e-8){double t=Math.max(0,Math.min(1,(at-a.distanceMeters())/span));return new Position(a.world(),a.x()+.5+(b.x()-a.x())*t,a.y()+.0625+(b.y()-a.y())*t,a.z()+.5+(b.z()-a.z())*t);}}
        return pos(path.getLast().pos());
    }
    static ManeuverIntent project(SkyATOLitePlugin.Job job,Topology graph,AutomaticTrainService.View view,double clearance,long now){
        if(job==null||view==null||now<view.observedAt()||now-view.observedAt()>1000||job.revision!=graph.revision)return null;
        var legs=new ArrayList<ManeuverLeg>();int remaining=0,total=0,current=0;
        if(job.journey!=null){total=job.journey.legs().size();current=job.maneuverLeg+1;
            for(int i=job.maneuverLeg;i<total;i++){var leg=job.journey.legs().get(i);
                boolean reversal=leg.reverseBefore()&&(i>job.maneuverLeg||job.phase.endsWith("RELEASE")||job.phase.endsWith("REVERSING"));
                Position turn=null;if(reversal){remaining++;turn=i==0?new Position(view.world(),view.x(),view.y(),view.z()):endpoint(job.journey.legs().get(i-1).plan());}
                legs.add(leg(i+1,leg.plan(),reversal,turn));
            }
        }else if(job.plan!=null){total=1;current=1;legs.add(leg(1,job.plan,false,null));}
        return new ManeuverIntent(graph.revision,view.observedAt(),job.phase,job.reason,current,total,remaining,clearance,true,legs);
    }
    private static ManeuverLeg leg(int index,Topology.Plan plan,boolean reverse,Position turn){
        return new ManeuverLeg(index,reverse,turn,endpoint(plan),List.of(new Segment(plan.samples(0,plan.length(),512).stream().map(ManeuverProjection::pos).toList(),false)));
    }
}
