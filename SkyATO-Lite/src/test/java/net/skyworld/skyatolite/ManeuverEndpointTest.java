package net.skyworld.skyatolite;
import java.util.*;
public final class ManeuverEndpointTest {
 public static void main(String[] args){
  var a=DepotLayoutTest.edge("a","n1","n2",0,.1);var b=DepotLayoutTest.edge("b","n2","n3",.1,.3);
  // Force the non-exact decimal distance from real accumulated route lengths.
  b=new Topology.Edge(b.id(),b.from(),b.to(),b.sourcePort(),b.targetPort(),.2,List.of(new Topology.Point("world",.1,64,0,0),new Topology.Point("world",.3,64,0,.2)));
  var plan=new Topology.Plan(List.of(new Topology.Part(a,0,.1),new Topology.Part(b,0,.2)),.1+.2,1,1);
  assert plan.samples(plan.length(),plan.length(),1).isEmpty():"Reproduces floating endpoint lookup failure in old projection";
  var end=ManeuverProjection.endpoint(plan);assert Math.abs(end.x()-.8)<1e-12&&end.y()==64.0625&&end.z()==.5;
  var partial=new Topology.Plan(List.of(new Topology.Part(b,.05,.15)),.1,1,1);assert Math.abs(ManeuverProjection.endpoint(partial).x()-.75)<1e-12;
  System.out.println("PASS fractional path endpoint no longer depends on an empty floating-point sample window; partial edge endpoints remain exact");
 }
}
