package net.skyworld.skytrain;
import java.util.*;
public final class AutomaticBodySnapshotTest {
 public static void main(String[] args){
  var a=new MemberSnapshot(UUID.randomUUID(),"world",.5,64.0625,.5,1001);var b=new MemberSnapshot(UUID.randomUUID(),"world",1.5,64.0625,.5,1002);
  var sampled=List.of(a,b);assert TrainAutomation.bodySamples(sampled,1000).isEmpty();
  var body=TrainAutomation.bodySamples(sampled,1002);assert body.size()==2&&body.getFirst().x()==.5&&body.getLast().x()==1.5;
  assert TrainAutomation.bodySamples(sampled,1001).isEmpty():"Genuine future rows remain invalid";
  assert TrainAutomation.bodySamples(sampled,2002).isEmpty():"Genuine stale rows remain invalid";
  assert TrainAutomation.bodySamples(Arrays.asList(a,null),1002).isEmpty();
  assert TrainAutomation.bodySamples(List.of(a,new MemberSnapshot(b.entityId,"other",1.5,64,.5,1002)),1002).isEmpty();
  assert TrainAutomation.bodySamples(List.of(),1002).isEmpty();
  System.out.println("PASS source body samples validated after capture, ordered identity, missing/stale/future/cross-world rejection without tolerance widening");
 }
}
