package net.skyworld.skytrain;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.bukkit.*;
import org.bukkit.block.data.Rail;
import org.bukkit.util.Vector;
import org.bukkit.configuration.file.YamlConfiguration;
import net.skyworld.sta.api.v8.AutomaticTrainService.Intent;
public final class AutomaticBrakingMotionTest {
 static void rails()throws Exception{
  RailSignAccessTest.main(new String[0]);RailSignAccessTest.data.clear();RailSignAccessTest.loaded=true;RailSignAccessTest.owned=true;
  var worldId=UUID.randomUUID();RailSignAccessTest.world=RailSignAccessTest.proxy(World.class,(m,a)->switch(m){
   case "getName"->"braking-world";case "getUID"->worldId;case "getMinHeight"->-64;case "getMaxHeight"->320;case "isChunkLoaded"->true;
   case "getBlockAt"->a[0] instanceof Location p?RailSignAccessTest.block(p.getBlockX(),p.getBlockY(),p.getBlockZ()):RailSignAccessTest.block((int)a[0],(int)a[1],(int)a[2]);default->null;});
  RailSignAccessTest.blocks.clear();
  for(int z=-32;z<=800;z++)RailSignAccessTest.data.put(RailSignAccessTest.key(0,64,z),RailSignAccessTest.proxy(Rail.class,(m,a)->m.equals("getShape")?Rail.Shape.NORTH_SOUTH:null));
 }
 static VehicleProfile profile(String id)throws Exception{try(var reader=new InputStreamReader(AutomaticBrakingMotionTest.class.getResourceAsStream("/vehicles/"+id+".yml"),StandardCharsets.UTF_8)){var y=new YamlConfiguration();y.load(reader);return VehicleProfile.parse(id,y);}}
 public static void main(String[] args)throws Exception{
  rails();
  for(String name:VehicleProfiles.BUNDLED){
   var t=new Train(UUID.randomUUID(),"brake",0,8,1);t.addMember(UUID.randomUUID());t.seedCurrentSpeed(.25);
   var controller=(TrainAutomation)DepotControlTransferTest.bare(TrainAutomation.class);var sessions=new ConcurrentHashMap<UUID,TrainAutomation.Session>();DepotControlTransferTest.field(controller,"sessions",sessions);
   var owner=UUID.randomUUID();var s=new TrainAutomation.Session(owner);sessions.put(t.id(),s);
   assert controller.movementLimit(t,.25)==0:"A new session has no movement target";
   var drive=new Intent(owner,1,System.currentTimeMillis()+1000,200,.4,true,"L","D","RETURN");assert controller.intent(t.id(),drive);TrainAutomation.applyDemand(s,s.intent);
   var path=TrainRailPath.create(new Location(RailSignAccessTest.world,.5,64.0625,.5),new Vector(0,0,1),false,0);assert path!=null;
   var p=profile(name);var settings=AutomaticHandlePolicy.Settings.read(new YamlConfiguration());double actual=0;int frames=0;
   for(int tick=1;tick<=4000;tick++){
    double before=t.currentSpeed(),oldBound=s.remaining;var brake=Intent.brakeToStop(owner,tick+1,System.currentTimeMillis()+1000,"L","D","REPLAN");assert controller.intent(t.id(),brake);TrainAutomation.applyDemand(s,s.intent);
    assert s.remaining==oldBound:"Repeated braking must retain the prior physical bound";
    var h=AutomaticHandlePolicy.select(p,settings,before,0,null,s.remaining,false);assert h.power()==0&&h.brake()==7;
    double speed=p.forceMode()?t.updateDrivenForceSpeed(1000+tick*50L,p.maxSpeed(),0,p.brakeForce(h.brake()),p.mass(),p.rollingForce(),p.airForceFactor(),p.grade(),0,p.baseSpeed(),p.weakeningSpeed(),p.minimumRatio(),p.autoDeceleration(),p.emergencyForce(),false,false)
      :t.updateDrivenSpeed(1000+tick*50L,p.maxSpeed(),0,p.brakeAcceleration(h.brake()),p.rolling(),p.air(),p.autoDeceleration(),p.autoEmergency(),false,false);
    double z=path.placements(1,1,false).getFirst().location().getZ();var bound=MotionAdvance.bound(speed,controller.movementLimit(t,speed),null,1,true);
    var frame=MotionAdvance.advance(t,path,speed,1,bound,()->true);controller.moved(t,frame.moved());
    assert Math.abs(path.placements(1,1,false).getFirst().location().getZ()-z-frame.moved())<1e-7;
    assert frame.speed()==t.currentSpeed()&&frame.speed()<=before+1e-9;
    if(frame.speed()>0){assert frame.moved()>0:"Braking still moves physically while HMI speed is positive";frames++;}
    actual+=frame.moved();assert Math.abs(s.remaining-(200-actual))<1e-7;
    if(frame.speed()==0)break;
    if(tick==4000)throw new AssertionError("Failed to stop "+name);
   }
   assert frames>1&&actual>0&&t.currentSpeed()==0&&t.motionStopReason.isEmpty():name;
   assert Math.abs(s.travelled-actual)<1e-7;
   // A hard target must still stop motion rather than silently converting to coasting.
   var zero=new Intent(owner,10000,System.currentTimeMillis()+1000,0,0,true,"L","D","ARRIVED");assert controller.intent(t.id(),zero);TrainAutomation.applyDemand(s,s.intent);assert controller.movementLimit(t,1)==0;
   s.envelope.reset();TrainAutomation.applyDemand(s,Intent.brakeToStop(owner,10001,System.currentTimeMillis()+1000,"L","","WAIT"));assert controller.movementLimit(t,1)==0;
  }
  System.out.println("PASS all vehicle profiles brake along real rail geometry, coherent model/frame distance, preserved target under repeated holds, actual travel and cold/precise-target fences");
 }
}
