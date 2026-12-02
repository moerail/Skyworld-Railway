package net.skyworld.skytrain;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.lang.reflect.Proxy;
import org.bukkit.entity.*;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

public final class ManualControlSynchronizationTest {
    @SuppressWarnings("unchecked")static Map<UUID,UUID> map(DriverControlService d,String key)throws Exception{var f=DriverControlService.class.getDeclaredField(key);f.setAccessible(true);return (Map<UUID,UUID>)f.get(d);}
    public static void main(String[] args)throws Exception{
        for(var mode:List.of(OperatingMode.TR,OperatingMode.PT)){
            var plugin=(SkyTrainPlugin)DepotControlTransferTest.bare(SkyTrainPlugin.class);var t=AutomaticRestartStateTest.train();
            var controller=(TrainAutomation)DepotControlTransferTest.bare(TrainAutomation.class);DepotControlTransferTest.field(controller,"sessions",new ConcurrentHashMap<UUID,TrainAutomation.Session>());
            DepotControlTransferTest.field(plugin,"automation",controller);
            UUID member=t.members().getFirst(),driver=UUID.randomUUID(),lease=UUID.randomUUID();var saved=new AtomicInteger();
            var cart=(Minecart)Proxy.newProxyInstance(ManualControlSynchronizationTest.class.getClassLoader(),new Class[]{Minecart.class},(p,m,a)->switch(m.getName()){case "getUniqueId"->member;default->throw new AssertionError(m.getName());});
            var player=(Player)Proxy.newProxyInstance(ManualControlSynchronizationTest.class.getClassLoader(),new Class[]{Player.class},(p,m,a)->switch(m.getName()){case "getUniqueId"->driver;case "getVehicle"->cart;case "isOnline"->true;case "isDead"->false;default->throw new AssertionError(m.getName());});
            var d=new DriverControlService(plugin,new Object(),id->id.equals(t.id())?t:null,c->c==cart?t:null,saved::incrementAndGet);
            map(d,"trainDrivers").put(t.id(),driver);map(d,"driverTargets").put(driver,t.id());map(d,"driverSeats").put(driver,member);map(d,"driverLeaseIds").put(driver,lease);
            t.operatingMode=mode;t.properties().conductionMode=ConductionMode.AUTOMATIC;t.automaticRestart.managed(true,null);t.automaticRestart.pending=true;
            t.tims.restore(t.members(),true,null,"GAP_EXCEEDED");t.protectionMode=ProtectionMode.ISOLATED;
            assert d.setDrivingTarget(player,t)&&t.properties().conductionMode==ConductionMode.MANUAL&&!t.automaticRestart.managed&&!t.automaticRestart.pending;
            assert t.operatingMode==mode&&t.tims.latched()&&t.tims.latchedReason().equals("GAP_EXCEEDED")&&t.protectionMode==ProtectionMode.ISOLATED;
            assert t.powerNotch==0&&t.brakeNotch==7&&t.emergencyBrake&&saved.get()==1&&map(d,"driverLeaseIds").get(driver).equals(lease);
            assert d.setDrivingTarget(player,t)&&saved.get()==1:"Repeated declaration retains the same human lease";
            @SuppressWarnings("unchecked")var field=TrainAutomation.class.getDeclaredField("sessions");field.setAccessible(true);
            ((Map<UUID,TrainAutomation.Session>)field.get(controller)).put(t.id(),new TrainAutomation.Session(UUID.randomUUID()));
            t.properties().conductionMode=ConductionMode.AUTOMATIC;
            try{d.setDrivingTarget(player,t);throw new AssertionError();}catch(UiException expected){}assert t.properties().conductionMode.automatic():"Never repair over a real automatic session";
        }
        for(var mode:List.of(OperatingMode.TR,OperatingMode.PT)){
            var rig=SalConsentRestoreTest.rig();var t=rig.train();var c=rig.controller();long now=System.currentTimeMillis();
            t.properties().conductionMode=ConductionMode.AUTOMATIC;t.automaticRestart.managed(false,null);t.operatingMode=mode;t.tims.restore(t.members(),true,null,"GAP_EXCEEDED");
            var unavailable=new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,now,1,"SOURCE_UNAVAILABLE",List.of(),List.of());c.restartAuthority=()->unavailable;
            assert c.handoffToManual(t.id(),null,UUID.randomUUID()).equals("WAITING_STCS_INACTIVE")&&t.properties().conductionMode.automatic();
            var available=new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,now,1,"AVAILABLE",List.of(),List.of());c.restartAuthority=()->available;
            assert c.handoffToManual(t.id(),null,UUID.randomUUID()).equals("ALREADY_MANUAL");
            assert !t.properties().conductionMode.automatic()&&!t.automaticRestart.managed&&t.operatingMode==mode&&t.tims.latched();
            assert !c.controlState(t.id()).automaticConfigured()&&!c.controlState(t.id()).automaticSession();
        }
        System.out.println("PASS real repeated-driver synchronization, no automatic-session theft, preserved TR/PT/TIMS/isolation and source-fenced orphan handoff");
    }
}
