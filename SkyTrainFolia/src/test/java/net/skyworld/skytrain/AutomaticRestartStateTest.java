package net.skyworld.skytrain;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

public final class AutomaticRestartStateTest {
    static Train train(){var t=new Train(UUID.randomUUID(),"restore",.4,1,1);t.addMember(UUID.randomUUID());t.tims.restore(t.members(),true,null,null);return t;}
    static void sample(Train t,long now){
        var id=t.members().getFirst();t.snapshot(id,new MemberSnapshot(id,"world",.5,64.0625,.5,now));
        t.tims.evaluate(t.members(),List.of(new TrainIntegrityMonitor.Sample(id,"world",.5,64.0625,.5,now,"OBSERVED")),List.of(),1,now);
    }
    static YamlConfiguration config(){var c=new YamlConfiguration();c.set("sal.managed",true);c.set("sal.parked",true);c.set("sal.clean-tims",true);c.set("operating-mode","SB");return c;}
    public static void main(String[] args){
        var t=train();AutomaticRestartState.load(t,config());var r=t.automaticRestart;var ticket=r.ticket;
        assert r.pending&&r.managed&&t.properties().conductionMode==ConductionMode.AUTOMATIC;
        sample(t,1000);assert r.check(t,1000).startsWith("WAITING");
        sample(t,2200);assert r.check(t,2200).startsWith("WAITING");
        sample(t,4199);assert r.check(t,4199).startsWith("WAITING");
        sample(t,4200);assert r.check(t,4200).equals("READY");
        assert t.tims.view(4200).brakeHeld():"Readiness query must not acknowledge TIMS";
        assert t.powerNotch==0&&t.brakeNotch==7&&t.activeAtp.remainingMeters()==null;
        assert r.check(t,5301).startsWith("WAITING"):"Old snapshots cannot complete a restart";
        sample(t,5400);r.check(t,5400);sample(t,7500);r.check(t,7500);
        t.operatingMode=OperatingMode.TR;assert r.check(t,7500).startsWith("BLOCKED");DriverSafety.revokeAuthority(t);assert t.operatingMode==OperatingMode.TR;
        t.operatingMode=OperatingMode.PT;assert r.check(t,7500).startsWith("BLOCKED");DriverSafety.revokeAuthority(t);assert t.operatingMode==OperatingMode.PT;
        t.operatingMode=OperatingMode.SB;t.tims.restore(t.members(),true,null,"GAP_EXCEEDED");assert r.check(t,7500).startsWith("BLOCKED");
        var legacy=train();var old=new YamlConfiguration();old.set("properties.conduction-mode","automatic");AutomaticRestartState.load(legacy,old);
        assert legacy.automaticRestart.pending&&legacy.automaticRestart.check(legacy,1000).startsWith("BLOCKED"):"Legacy auto cannot prove missing protection provenance";
        var second=train();AutomaticRestartState.load(second,config());assert !ticket.equals(second.automaticRestart.ticket):"Each boot gets a new fence";
        var malformed=config();malformed.set("operating-mode","UNKNOWN");var corrupt=train();AutomaticRestartState.load(corrupt,malformed);assert !corrupt.automaticRestart.allowStartupAck;
        r.manual();assert !r.pending&&!r.managed&&r.ticket==null;
        System.out.println("PASS fresh two-second restart proof, no query-side TIMS acknowledgement, Trip/fault/legacy holds, boot fencing and manual cancellation");
    }
}
