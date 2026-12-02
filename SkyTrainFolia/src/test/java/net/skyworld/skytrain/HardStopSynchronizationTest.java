package net.skyworld.skytrain;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.bukkit.Location;
import org.bukkit.entity.Minecart;
import org.bukkit.util.Vector;
public final class HardStopSynchronizationTest {
 public static void main(String[] args)throws Exception{
  AutomaticBrakingMotionTest.rails();
  var t=new Train(UUID.randomUUID(),"hard",0,8,1);var first=UUID.randomUUID();var second=UUID.randomUUID();t.addMember(first);t.addMember(second);t.seedCurrentSpeed(.4);t.memberSpeed(first,.4);t.memberSpeed(second,.4);
  var place=new Location(RailSignAccessTest.world,.5,64.0625,.5);t.snapshot(first,new MemberSnapshot(first,place,new Vector(0,0,.4),1000));t.snapshot(second,new MemberSnapshot(second,place.clone().add(0,0,-1),new Vector(0,0,.4),1000));
  var target=new TrainMemberTarget(place,new Vector(0,0,1),.4,1000);t.publishMotionFrame(Map.of(first,target,second,target),1000,1);t.publishMotionFrame(Map.of(first,target,second,target),1001,1);
  var settings=new ActiveAtpState.Settings(1,5,1,1,1,1,1000,1000);var lease=UUID.randomUUID();
  t.activeAtp.evaluate(new OperationalPermission(UUID.randomUUID(),lease,UUID.randomUUID(),"FS",5,20,1,"VALID"),lease,OperatingMode.SB,true,false,"FORWARD",0,7,1000,settings);
  t.operatingMode=OperatingMode.TR;t.protectionMode=ProtectionMode.ACTIVE;t.tims.restore(t.members(),true,null,"GAP_EXCEEDED");
  var path=TrainRailPath.create(place,new Vector(0,0,1),false,1);assert path!=null;
  var result=MotionAdvance.advance(t,path,.4,1,new MotionAdvance.Bound(0,"CHUNKS_LOADING"),()->{throw new AssertionError("No point request past a hard fence");});
  assert result.speed()==0&&result.moved()==0&&t.currentSpeed()==0&&t.memberTarget(first,2)==null&&t.latestMemberTarget(second)==null;
  assert t.motionStopReason.equals("CHUNKS_LOADING")&&t.operatingMode==OperatingMode.TR&&t.tims.latched()&&t.activeAtp.remainingMeters()==5;
  assert t.maxMemberSpeed()==.4&&t.snapshot(first).velocity.lengthSquared()>0:"Never fake member observations from a global model stop";
  var writes=new AtomicInteger();Minecart cart=RailSignAccessTest.proxy(Minecart.class,(m,a)->{if(m.equals("setVelocity")){assert ((Vector)a[0]).lengthSquared()==0;writes.incrementAndGet();}return null;});
  TrainMemberActuator.stopMember(t,cart,first,place,1002);assert t.maxMemberSpeed()==.4;
  TrainMemberActuator.stopMember(t,cart,second,place.clone().add(0,0,-1),1002);assert t.maxMemberSpeed()==0&&t.currentSpeed()==0&&writes.get()==2;
  assert t.snapshot(first).velocity.lengthSquared()==0&&t.tims.latched()&&t.operatingMode==OperatingMode.TR;
  var cap=MotionAdvance.bound(.4,.3,.1,2,true);assert cap.distance()==.2&&cap.reason().equals("EOA_BOUNDARY");
  t.seedCurrentSpeed(.4);var partial=MotionAdvance.advance(t,path,.4,1,cap,()->true);assert partial.moved()<=.2+1e-9&&partial.speed()<=.2+1e-9&&t.currentSpeed()==partial.speed();
  var stop=MotionAdvance.advance(t,path,.2,1,MotionAdvance.bound(.2,1,0.0,1,true),()->true);assert stop.speed()==0&&stop.moved()==0&&t.currentSpeed()==0&&t.motionStopReason.equals("EOA_BOUNDARY");
  t.operatingMode=OperatingMode.PT;MotionAdvance.advance(t,path,.2,1,new MotionAdvance.Bound(.2,""),()->false);assert t.currentSpeed()==0&&t.motionStopReason.equals("SWITCH_BLOCKED")&&t.operatingMode==OperatingMode.PT&&t.tims.latched();
  assert MotionAdvance.bound(.4,.3,0.0,2,false).distance()==.3:"Shadow/bypass modes do not acquire executable EOA enforcement";
  System.out.println("PASS hard-fence model/target synchronization, entity-owned zero observations, partial-frame EOA cap, preserved MA/TR/PT/TIMS and real point blocking");
 }
}
