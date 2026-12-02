package net.skyworld.skytrain;

import java.util.*;
import net.skyworld.sta.api.v6.OperationalAuthorityService;
import net.skyworld.sta.api.v8.AutomaticTrainService.Intent;

/** Running recovery must progress without repeated external RECOVER requests. */
public final class AutomaticTimsRunningRecoveryTest {
    public static void main(String[] args)throws Exception {
        for(String reason:List.of("TIMS_STALE","MEMBER_UNAVAILABLE","SAMPLING_SKEW","PATH_UNAVAILABLE")) {
            var x=SalConsentRestoreTest.rig();var t=x.train();var c=x.controller();long now=System.currentTimeMillis();
            AutomaticTimsRestartTest.fault(t,reason,false,now);
            var s=new TrainAutomation.Session(UUID.randomUUID());
            s.intent=new Intent(s.owner,42,now+1000,10,.4,true,"L","S","RUNNING");
            c.recoverTims(t,s,now);
            assert !t.tims.view(now).brakeHeld()&&!t.integrityTrip&&t.operatingMode==OperatingMode.SB:reason;
            assert s.recoveryFence!=null&&t.activeAtp.releasePending();
            assert !s.recover:"Automatic recovery needs no external request";
            var token=s.recoveryFence;
            c.restartAuthority=()->AutomaticTimsRestartTest.authority(now,"SOURCE_UNAVAILABLE");
            c.recoverTims(t,s,now);assert token.equals(s.recoveryFence);
            c.restartAuthority=()->AutomaticTimsRestartTest.authority(now-1001,"AVAILABLE");
            c.recoverTims(t,s,now);assert token.equals(s.recoveryFence):"Stale empty snapshot cannot prove release";
            var pending=new OperationalAuthorityService.PendingSr(t.id(),t.name(),s.owner,s.owner,now);
            c.restartAuthority=()->new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,now,1,"AVAILABLE",List.of(),List.of(pending));
            c.recoverTims(t,s,now);assert token.equals(s.recoveryFence):"Pending SR is still authority";
            var grant=new OperationalAuthorityService.Grant(UUID.randomUUID(),t.id(),s.owner,UUID.randomUUID(),1,"FS",true,1,"e",10,10,20,
                    List.of(new OperationalAuthorityService.Segment("e",0,10)),1003,1015);
            c.restartAuthority=()->new OperationalAuthorityService.Snapshot(6,UUID.randomUUID(),1,now,1,"AVAILABLE",List.of(grant),List.of());
            c.recoverTims(t,s,now);assert token.equals(s.recoveryFence):"Old grant must disappear";
            c.restartAuthority=()->AutomaticTimsRestartTest.authority(now,"AVAILABLE");
            t.operatingMode=OperatingMode.TR;c.recoverTims(t,s,now);
            assert token.equals(s.recoveryFence)&&t.operatingMode==OperatingMode.TR:"New independent Trip stays held";
            t.operatingMode=OperatingMode.SB;
            c.recoverTims(t,s,now);
            assert s.recoveryFence==null&&!t.activeAtp.releasePending():"Release must progress without a second RECOVER";
            assert s.status.equals("RECOVERED")&&s.recoveryIntentSequence==42:"Old traction demand stays fenced";
            assert t.powerNotch==0&&t.brakeNotch==7;
            c.recoverTims(t,s,now);assert s.recoveryFence==null:"Completed recovery must not start another release";
        }
        for(String reason:List.of("GAP_EXCEEDED","GAP_SUSPECTED","MEMBER_REMOVED","COMPOSITION_CHANGED","PATH_AMBIGUOUS")) {
            var x=SalConsentRestoreTest.rig();var t=x.train();long now=System.currentTimeMillis();
            AutomaticTimsRestartTest.fault(t,reason,false,now);var s=new TrainAutomation.Session(UUID.randomUUID());s.recover=true;
            x.controller().recoverTims(t,s,now);
            assert t.tims.view(now).brakeHeld()&&t.operatingMode==OperatingMode.TR&&s.recoveryFence==null:reason;
        }
        var x=SalConsentRestoreTest.rig();var t=x.train();long now=System.currentTimeMillis();
        AutomaticTimsRestartTest.fault(t,"TIMS_STALE",false,now);
        t.snapshot(t.members().getFirst()).velocity.setX(.1);
        var s=new TrainAutomation.Session(UUID.randomUUID());x.controller().recoverTims(t,s,now);
        assert t.tims.view(now).brakeHeld()&&s.recoveryFence==null:"Moving member cannot be acknowledged";
        System.out.println("PASS automatic running TIMS ack, autonomous release polling, stale/grant/SR/Trip fences, fresh-demand barrier and real fault holds");
    }
}
