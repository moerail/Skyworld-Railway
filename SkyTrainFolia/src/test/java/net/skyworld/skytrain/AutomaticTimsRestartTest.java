package net.skyworld.skytrain;

import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.ParkingTarget;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

public final class AutomaticTimsRestartTest {
    static OperationalAuthorityService.Snapshot authority(long now,String status){return new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,now,1,status,List.of(),List.of());}
    static void fault(Train t,String reason,boolean acknowledged,long now){
        t.tims.restore(t.members(),true,null,reason);
        AutomaticRestartStateTest.sample(t,now-1500);AutomaticRestartStateTest.sample(t,now);
        t.operatingMode=OperatingMode.TR;t.integrityTrip=true;t.integrityTripReason=reason;
        if(acknowledged)assert t.tims.acknowledge(now,true);
    }
    public static void main(String[] args)throws Exception{
        for(String reason:List.of("TIMS_STALE","MEMBER_UNAVAILABLE","SAMPLING_SKEW","PATH_UNAVAILABLE"))for(boolean ack:new boolean[]{false,true})for(boolean parked:new boolean[]{false,true}){
            var x=SalConsentRestoreTest.rig();var t=x.train();var r=t.automaticRestart;long now=System.currentTimeMillis();
            AutomaticRestartState.load(t,AutomaticRestartStateTest.config());r.parked=parked;r.goodSince=now-2500;
            if(parked)r.target=new AutomaticRestartState.Target("world",.5,64.0625,.5,"D/L",.75);
            fault(t,reason,ack,now);
            assert r.check(t,now).equals("READY"):reason+" ack="+ack;
            assert t.operatingMode==OperatingMode.TR:"Readiness does not clear Trip";
            var source=authority(now,"AVAILABLE");x.controller().restartAuthority=()->source;
            String result=x.controller().restoreAfterRestart(t.id(),r.ticket,UUID.randomUUID(),parked?new ParkingTarget("world",.5,64.0625,.5,"D/L"):null,parked);
            assert result.equals("RESTORED"):reason+" ack="+ack+" parked="+parked+" result="+result;
            assert t.operatingMode==OperatingMode.SB&&!t.integrityTrip&&!t.tims.view(now).brakeHeld();
            assert t.powerNotch==0&&t.brakeNotch==7&&t.activeAtp.remainingMeters()==null;
        }
        var x=SalConsentRestoreTest.rig();var t=x.train();long now=System.currentTimeMillis();
        fault(t,"TIMS_STALE",true,now);AutomaticRestartState.load(t,AutomaticRestartStateTest.config());
        t.integrityTrip=false;assert t.automaticRestart.check(t,now).startsWith("BLOCKED"):"Independent TR is not a TIMS Trip";
        t.integrityTrip=true;t.operatingMode=OperatingMode.PT;assert t.automaticRestart.check(t,now).startsWith("BLOCKED");
        fault(t,"GAP_EXCEEDED",false,now);assert t.automaticRestart.check(t,now).startsWith("BLOCKED");
        fault(t,"TIMS_STALE",true,now);var s=new TrainAutomation.Session(UUID.randomUUID());s.parking=true;s.parkedRecoverySince=now-2500;
        var unavailable=authority(now,"SOURCE_UNAVAILABLE");x.controller().restartAuthority=()->unavailable;x.controller().recoverParked(t,s,now);assert t.operatingMode==OperatingMode.TR;
        var available=authority(now,"AVAILABLE");x.controller().restartAuthority=()->available;x.controller().recoverParked(t,s,now);
        assert t.operatingMode==OperatingMode.SB&&s.parking&&!t.integrityTrip;
        System.out.println("PASS restart/parked transient TIMS Trip recovery before/after manual ack, no independent TR/PT/gap clearance and inactive-authority fence");
    }
}
