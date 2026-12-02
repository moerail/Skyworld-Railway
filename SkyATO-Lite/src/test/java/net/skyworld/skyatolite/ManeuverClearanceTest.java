package net.skyworld.skyatolite;
import java.util.concurrent.atomic.AtomicInteger;
public final class ManeuverClearanceTest {
    public static void main(String[] args){
        var g=ManeuverPlannerTest.graph(100,1);var v=ManeuverPlannerTest.train(false);var target=Topology.Target.pos(new Topology.Pos("world",30.5,64.0625,.5));
        for(double clearance:new double[]{7.5,12}){
            var journey=ManeuverPlanner.pickup(g,v,target,p->true,.4,ManeuverPlannerTest.deadline(),clearance);
            assert journey.reversals()==1;
            assert ManeuverPlanner.reverseAt(g,journey.first().end(),10,p->true,clearance)!=null:"Whole tail must clear the actual actuator envelope";
        }
        assert ManeuverPlanner.reverseAt(g,new Topology.Location(g.edges.get("MC"),4.25,0,1),10,p->true)==null:"Old 2-block tail clearance must be rejected";
        var probes=new AtomicInteger();var start=new Topology.Location(g.edges.get("SA"),20,0,1);
        var direct=ManeuverPlanner.search(g,start,10,Topology.Target.pos(new Topology.Pos("world",80.5,64.0625,.5)),p->{probes.incrementAndGet();return true;},at->true,.4,ManeuverPlannerTest.deadline(),true);
        assert direct.reversals()==0&&probes.get()<=2:"A usable shortest path must return without optional reversal exploration";
        var a=ManeuverPlannerTest.node("a","balise",0,0);var b=ManeuverPlannerTest.node("b","balise",100,0);var c=ManeuverPlannerTest.node("c","balise",100,100);var d=ManeuverPlannerTest.node("d","balise",0,100);
        var edges=new java.util.ArrayList<Topology.Edge>();ManeuverPlannerTest.pair(edges,"AB",a,b,"east","west");ManeuverPlannerTest.pair(edges,"BC",b,c,"south","north");ManeuverPlannerTest.pair(edges,"CD",c,d,"west","east");ManeuverPlannerTest.pair(edges,"DA",d,a,"north","south");
        var loop=new Topology(new com.google.gson.Gson().toJson(new Topology.Image(1,1,java.util.List.of(a,b,c,d),edges,java.util.List.of())));
        var backward=ManeuverPlanner.search(loop,new Topology.Location(loop.edges.get("AB"),80,0,1),10,Topology.Target.pos(new Topology.Pos("world",60.5,64.0625,.5)),p->true,at->true,.4,ManeuverPlannerTest.deadline(),true);
        assert backward.reversals()==1&&backward.length()<11:"A short safe initial reversal must beat a complete long loop";
        try{g.shortest(start,Topology.Target.pos(new Topology.Pos("world",80.5,64.0625,.5)),p->true,10,Long.MAX_VALUE);throw new AssertionError("Distance bound ignored");}catch(IllegalArgumentException expected){}
        try{g.shortest(start,target,p->true,Double.POSITIVE_INFINITY,System.nanoTime()-1);throw new AssertionError("Deadline ignored");}catch(IllegalArgumentException expected){}
        System.out.println("PASS direct-route fast path, bounded shortest search, configured whole-tail clearance and old unsafe turnback rejection");
    }
}
