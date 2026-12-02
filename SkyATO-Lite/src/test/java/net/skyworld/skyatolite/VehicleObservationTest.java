package net.skyworld.skyatolite;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.lang.reflect.Proxy;
import net.skyworld.sta.api.v8.*;
public final class VehicleObservationTest {
 public static void main(String[] args){
  var g=DepotLayoutTest.graph("switch","end");var plan=g.shortest(g.locate(DepotLayoutTest.p(10),1,0,0),Topology.Target.pos(DepotLayoutTest.p(20)));
  var j=new SkyATOLitePlugin.Job();j.train=UUID.randomUUID();j.owner=UUID.randomUUID();j.phase="RETURN_RELEASE";j.journey=new ManeuverPlanner.Journey(List.of(new ManeuverPlanner.Leg(plan,true)),plan.length(),1);
  var clock=new AtomicLong(1000);var releases=new AtomicInteger();var reverses=new AtomicInteger();
  var v=ManeuverControlTest.view(j,1020,0,"RUNNING",false,"FS");
  var source=(AutomaticTrainService)Proxy.newProxyInstance(AutomaticTrainService.class.getClassLoader(),new Class[]{AutomaticTrainService.class},(p,m,a)->switch(m.getName()){
   case "trains"->{clock.set(1020);yield List.of(v);}case "reverse"->{reverses.incrementAndGet();yield "QUEUED";}default->throw new AssertionError(m.getName());});
  var authority=(AutomaticAuthorityService)Proxy.newProxyInstance(AutomaticAuthorityService.class.getClassLoader(),new Class[]{AutomaticAuthorityService.class},(p,m,a)->{if(m.getName().equals("release")){releases.incrementAndGet();return CompletableFuture.completedFuture("RELEASED");}throw new AssertionError(m.getName());});
  long cycleStart=clock.get();var observed=VehicleObservation.capture(source,clock::get);
  assert observed.checkedAt()==1020&&observed.train(j.train)==v&&observed.train(UUID.randomUUID())==null;
  ManeuverControl.step(j,v,source,authority,cycleStart,x->true,()->{},()->{});assert releases.get()==0&&j.reason.contains("晚于"):"Reproduces old cycle-start timestamp rejection";
  ManeuverControl.step(j,observed.train(j.train),source,authority,observed.checkedAt(),x->true,()->{},()->{});
  assert releases.get()==1&&reverses.get()==1&&j.phase.equals("RETURN_REVERSING"):"Real release/reverse flow must advance using sample-after clock";
  assert ManeuverControl.blocked(v,2021).contains("过期");assert ManeuverControl.blocked(v,1019).contains("晚于");
  assert ManeuverControl.blocked(ManeuverControlTest.view(j,1020,.1,"RUNNING",false,"FS"),1020).contains("停稳");
  assert ManeuverControl.blocked(ManeuverControlTest.view(j,1020,0,"RUNNING",true,"FS"),1020).contains("TIMS保持");
  assert ManeuverControl.blocked(ManeuverControlTest.view(j,1020,0,"RUNNING",false,"TR"),1020).contains("ATP保护");
  var unknown=new AutomaticTrainService.View(v.train(),v.name(),v.members(),v.world(),v.x(),v.y(),v.z(),v.dx(),v.dy(),v.dz(),0,v.lengthBlocks(),1020,v.integrity(),v.integrityReason(),false,"FS",v.owner(),v.status(),0,v.header(),List.of());
  assert ManeuverControl.blocked(unknown,1020).contains("车身观测");
  System.out.println("PASS delayed sampling reproduces RETURN_RELEASE hold, fresh frame advances real release/reverse, specific reasons and unchanged safety gates");
 }
}
