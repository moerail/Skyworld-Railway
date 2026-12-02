package net.skyworld.skytrain;
import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;
public final class RestartAdjustmentTest {
    public static void main(String[] args)throws Exception{
        var x=SalConsentRestoreTest.rig();var c=x.controller();var t=x.train();var r=t.automaticRestart;long now=System.currentTimeMillis();
        t.tims.restore(t.members(),true,null,null);AutomaticRestartStateTest.sample(t,now-1500);AutomaticRestartStateTest.sample(t,now);
        r.managed=true;r.parked=true;r.pending=true;r.allowStartupAck=true;r.ticket=UUID.randomUUID();r.goodSince=now-2500;
        var source=new ParkingTarget("world",.5,64.0625,.5,"D/L");r.target=new AutomaticRestartState.Target(source.world(),source.x(),source.y(),source.z(),source.berth(),source.Q_Stop_Location_Tolerance());
        var authority=SalConsentRestoreTest.inactive("AVAILABLE");c.restartAuthority=()->authority;var owner=UUID.randomUUID();
        assert c.restoreAfterRestart(t.id(),r.ticket,owner,null,false).equals("RESTART_KIND_CHANGED");
        assert c.restoreAfterRestart(t.id(),r.ticket,owner,new ParkingTarget("world",2.5,64.0625,.5,"D/L"),false).equals("NOT_AT_SAVED_BERTH");
        t.operatingMode=OperatingMode.PT;assert !c.restoreAfterRestart(t.id(),r.ticket,owner,source,false).equals("RESTORED");assert t.operatingMode==OperatingMode.PT;
        t.operatingMode=OperatingMode.SB;r.goodSince=now-2500;
        assert c.restoreAfterRestart(t.id(),r.ticket,owner,source,false).equals("RESTORED");
        assert !c.session(t).parking&&c.session(t).intent==null&&t.powerNotch==0&&t.brakeNotch==7&&t.activeAtp.remainingMeters()==null;
        assert !r.parked&&r.target==null&&!r.pending&&r.restoredOwner.equals(owner);
        assert SwitchManager.maneuverClearanceBlocks(4,2.25)>=7.5;
        assert SwitchManager.maneuverClearanceBlocks(12,3)>=13*Math.sqrt(2);
        assert SwitchManager.maneuverClearanceBlocks(4,15)>=15*Math.sqrt(2);
        System.out.println("PASS unchanged-source restart-to-adjustment, no MA/intent replay, preserved PT and conservative configured point clearance");
    }
}
