package net.skyworld.skytrain;
import java.util.*;
import java.util.concurrent.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

public final class SalConsentRestoreTest {
    record Rig(TrainAutomation controller,Train train){}
    static Rig rig()throws Exception{
        var plugin=(SkyTrainPlugin)DepotControlTransferTest.bare(SkyTrainPlugin.class);var manager=(TrainManager)DepotControlTransferTest.bare(TrainManager.class);
        var controller=(TrainAutomation)DepotControlTransferTest.bare(TrainAutomation.class);var trains=new ConcurrentHashMap<UUID,Train>();var lock=new Object();
        var drivers=new DriverControlService(plugin,lock,trains::get,c->null,()->{});
        DepotControlTransferTest.field(plugin,"manager",manager);DepotControlTransferTest.field(manager,"trains",trains);DepotControlTransferTest.field(manager,"driverLock",lock);DepotControlTransferTest.field(manager,"drivers",drivers);
        DepotControlTransferTest.field(controller,"plugin",plugin);DepotControlTransferTest.field(controller,"sessions",new ConcurrentHashMap<UUID,TrainAutomation.Session>());DepotControlTransferTest.field(controller,"manualReleases",new ConcurrentHashMap<UUID,ManualRelease>());
        var t=AutomaticRestartStateTest.train();trains.put(t.id(),t);long now=System.currentTimeMillis();AutomaticRestartStateTest.sample(t,now-1500);AutomaticRestartStateTest.sample(t,now);t.tims.acknowledge(now,true);
        return new Rig(controller,t);
    }
    static OperationalAuthorityService.Snapshot inactive(String status){return new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,System.currentTimeMillis(),1,status,List.of(),List.of());}
    public static void main(String[] args)throws Exception{
        var target=new ParkingTarget("world",.5,64.0625,.5,"D/L");
        for(var mode:ProtectionMode.values()){
            var x=rig();var c=x.controller();var t=x.train();t.protectionMode=mode;long now=System.currentTimeMillis();
            var driver=UUID.randomUUID();var lease=UUID.randomUUID();var owner=UUID.randomUUID();c.manualReleased(t,driver,lease,now);var receipt=c.manualReleases().iterator().next();
            assert c.park(t.id(),owner,target).equals(mode==ProtectionMode.ACTIVE?"PARKED":"PROTECTION_HOLD"):"Plain capture never upgrades a bypass";
            if(mode==ProtectionMode.ACTIVE)continue;
            assert c.acceptDepotHandover(t.id(),owner,target,new ManualRelease(t.id(),driver,UUID.randomUUID(),UUID.randomUUID(),now)).equals("STALE_RELEASE");
            assert t.protectionMode==mode;
            String result=c.acceptDepotHandover(t.id(),owner,target,receipt);
            if(mode==ProtectionMode.SHADOW||mode==ProtectionMode.BYPASS){assert result.equals("PARKED");assert t.protectionMode==ProtectionMode.ACTIVE&&t.automaticRestart.managed&&t.automaticRestart.parked;assert c.desks().isEmpty();}
            else{assert result.equals("PROTECTION_HOLD");assert t.protectionMode==mode&&!t.automaticRestart.managed;}
        }
        for(var mode:List.of(OperatingMode.TR,OperatingMode.PT)){
            var x=rig();x.train().protectionMode=ProtectionMode.BYPASS;x.train().operatingMode=mode;
            x.controller().manualReleased(x.train(),UUID.randomUUID(),UUID.randomUUID(),System.currentTimeMillis());
            assert x.controller().acceptDepotHandover(x.train().id(),UUID.randomUUID(),target,x.controller().manualReleases().iterator().next()).equals("PROTECTION_HOLD");
            assert x.train().operatingMode==mode;
        }
        for(boolean parked:new boolean[]{true,false}){
            var x=rig();var c=x.controller();var t=x.train();var r=t.automaticRestart;long now=System.currentTimeMillis();
            t.tims.restore(t.members(),true,null,null);AutomaticRestartStateTest.sample(t,now-1500);AutomaticRestartStateTest.sample(t,now);
            r.managed=true;r.parked=parked;r.pending=true;r.allowStartupAck=true;r.ticket=UUID.randomUUID();r.goodSince=now-2500;
            if(parked)r.target=new AutomaticRestartState.Target("world",.5,64.0625,.5,"D/L",.75);
            UUID owner=UUID.randomUUID();var unavailable=inactive("SOURCE_UNAVAILABLE");c.restartAuthority=()->unavailable;
            assert c.restoreAfterRestart(t.id(),r.ticket,owner,parked?target:null,parked).equals("WAITING_STCS_INACTIVE");assert t.tims.view(now).brakeHeld();
            var available=inactive("AVAILABLE");c.restartAuthority=()->available;
            assert c.restoreAfterRestart(t.id(),UUID.randomUUID(),owner,parked?target:null,parked).equals("STALE_RESTART_TICKET");
            assert c.restoreAfterRestart(t.id(),r.ticket,owner,parked?target:null,parked).equals("RESTORED");
            assert !t.tims.view(System.currentTimeMillis()).brakeHeld()&&t.powerNotch==0&&t.brakeNotch==7&&t.operatingMode==OperatingMode.SB;
            assert c.session(t).parking==parked&&t.activeAtp.remainingMeters()==null;
            assert c.restoreAfterRestart(t.id(),r.ticket,owner,parked?target:null,parked).equals("RESTORED");
            assert c.restoreAfterRestart(t.id(),r.ticket,UUID.randomUUID(),parked?target:null,parked).equals("NOT_PENDING");
        }
        System.out.println("PASS consent-only shadow/bypass upgrade, Trip/isolation gates, one-shot restart proof and fresh STCS inactivity before standby/new return ownership");
    }
}
