package net.skyworld.skytrain;

import java.util.List;
import java.util.UUID;
import net.skyworld.sta.api.v1.TrainMode;
import net.skyworld.sta.api.v1.TrainTelemetrySnapshot;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

public final class StaOperationalIntegrationTest {
    public static void main(String[] args) {
        UUID train = UUID.randomUUID(), lease = UUID.randomUUID(), session = UUID.randomUUID();
        var source = new TrainTelemetrySnapshot(train, "test", 7, 1000, "world", 0, 0, 0,
                0, 0, 0, 1, 0, 0, 1, 10, 2, true, false, TrainMode.MANUAL, "driver",
                new TrainTelemetrySnapshot.CabState("ACTIVE", "FORWARD", 0, 0, false, false));
        var segment = new OperationalAuthorityService.Segment("edge", 1, 31);
        var grant = new OperationalAuthorityService.Grant(UUID.randomUUID(), train, lease, session, 7,
                "FS", true, 3, "edge", 31, 30, 80, List.of(segment), 1003, 1015);
        var snapshot = new OperationalAuthorityService.Snapshot(6, UUID.randomUUID(), 1, 1000,
                3, "AVAILABLE", List.of(grant), List.of());
        var valid = StaOperationalIntegration.select(snapshot, train, lease, 3, 1100, session,
                List.of(source), false, "FORWARD");
        assert valid.available() && valid.remainingMeters() == 30 && valid.ceilingMps() == 80 / 3.6;
        // The network may publish a remote edit before STCS publishes its migrated MA snapshot.
        for(var trainMode:List.of(TrainMode.MANUAL,TrainMode.AUTOMATIC)) {
            var revision=new java.util.concurrent.atomic.AtomicLong(3);
            var proofStatus=new java.util.concurrent.atomic.AtomicReference<>("UNCHANGED");
            var network=(net.skyworld.sta.api.v5.RailNetworkService)java.lang.reflect.Proxy.newProxyInstance(
                    StaOperationalIntegrationTest.class.getClassLoader(),new Class[]{net.skyworld.sta.api.v5.RailNetworkService.class},(p,m,a)->switch(m.getName()) {
                        case "graphRevision" -> revision.get();
                        case "captureDependencies" -> new net.skyworld.sta.api.v9.TopologyDependency(9,(Long)a[0],java.util.Map.of("edge","stamp"));
                        case "checkDependencies" -> new net.skyworld.sta.api.v9.TopologyDependency.Check(revision.get(),proofStatus.get(),proofStatus.get().equals("CHANGED")?List.of("edge"):List.of());
                        default -> throw new UnsupportedOperationException(m.getName());
                    });
            var continuity=new StaOperationalIntegration.Continuity();
            var observation=new TrainTelemetrySnapshot(train,"test",7,1000,"world",0,0,0,0,0,0,1,0,0,1,10,2,true,false,trainMode,"driver",source.cab());
            assert continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available();
            var atp=new ActiveAtpState();
            var settings=new ActiveAtpState.Settings(1,5,5/3.6,1,1,10/3.6,10000,5000);
            atp.evaluate(valid,lease,OperatingMode.SB,true,false,"FORWARD",0,7,1100,settings);atp.advance(5);
            revision.set(4);
            var bridged=continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD");
            assert bridged.available()&&bridged.graphRevision()==4&&bridged.id().equals(grant.id()):"Unchanged MA survives asynchronous remote graph publication";
            var decision=atp.evaluate(bridged,lease,OperatingMode.FS,false,false,"FORWARD",1,0,1100,settings);
            assert decision.tractionAllowed()&&atp.remainingMeters()==25:"Graph migration cannot restore consumed distance";
            assert !continuity.select(snapshot,train,lease,network,2501,session,List.of(observation),false,"FORWARD").available():"Proof cannot freshen stale MA";
            proofStatus.set("CHANGED");
            assert !continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available():"Fault in any MA edge invalidates bridge";
            proofStatus.set("UNAVAILABLE");
            assert !continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available();
            proofStatus.set("UNCHANGED");
            assert !continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available():"An invalidated proof cannot resurrect an old MA";
            revision.set(3);
            assert continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available();
            revision.set(4);
            var withdrawn=new OperationalAuthorityService.Snapshot(6,snapshot.session(),2,1100,4,"AVAILABLE",List.of(),List.of());
            assert !continuity.select(withdrawn,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available():"Explicit withdrawal cannot be bridged";
            assert !continuity.select(snapshot,train,lease,network,1100,session,List.of(observation),false,"FORWARD").available():"Withdrawal discarded the cached proof";
        }
        var automatic = new TrainTelemetrySnapshot(train,"test",7,1000,"world",0,0,0,
                0,0,0,1,0,0,1,10,2,true,false,TrainMode.AUTOMATIC,"SkyATO-Lite",source.cab());
        assert StaOperationalIntegration.select(snapshot,train,lease,3,1100,session,List.of(automatic),false,"FORWARD").available();
        assert !StaOperationalIntegration.select(snapshot, train, lease, 4, 1100, session,
                List.of(source), false, "FORWARD").available();
        assert !StaOperationalIntegration.select(snapshot, train, lease, 3, 2501, session,
                List.of(source), false, "FORWARD").available();
        assert !StaOperationalIntegration.select(snapshot, train, UUID.randomUUID(), 3, 1100,
                session, List.of(source), false, "FORWARD").available();
        assert !StaOperationalIntegration.select(snapshot, train, lease, 3, 1100,
                UUID.randomUUID(), List.of(source), false, "FORWARD").available();
        assert !StaOperationalIntegration.select(snapshot, train, lease, 3, 1100,
                session, List.of(source), true, "REVERSE").available();
        var nonExecutable = new OperationalAuthorityService.Grant(grant.id(), train, lease, session,
                7, "FS", false, 3, "edge", 31, 30, 80, List.of(segment), 1003, 1015);
        var pending = new OperationalAuthorityService.Snapshot(6, UUID.randomUUID(), 1, 1000,
                3, "AVAILABLE", List.of(nonExecutable), List.of());
        assert !StaOperationalIntegration.select(pending, train, lease, 3, 1100,
                session, List.of(source), false, "FORWARD").available();
        var shGrant = new OperationalAuthorityService.Grant(UUID.randomUUID(), train, lease, session,
                7, "SH", true, 3, "edge", 31, 30, 40, List.of(segment), 1003, 1015);
        var shSnapshot = new OperationalAuthorityService.Snapshot(6, snapshot.session(), 2, 1000,
                3, "AVAILABLE", List.of(shGrant), List.of());
        assert StaOperationalIntegration.select(shSnapshot, train, lease, 3, 1100,
                session, List.of(source), false, "NEUTRAL").available()
                : "SH neutral handle keeps the same-direction grant";
        assert !StaOperationalIntegration.select(shSnapshot, train, lease, 3, 1100,
                session, List.of(source), true, "BACKWARD").available()
                : "An old forward SH grant cannot authorise reverse travel";
        var reverseSource = new TrainTelemetrySnapshot(train, "test", 8, 1100, "world", 0, 0, 0,
                0, 0, 0, -1, 0, 0, 0, 10, 2, false, true, TrainMode.MANUAL, "driver",
                new TrainTelemetrySnapshot.CabState("ACTIVE", "BACKWARD", 0, 7, false, false));
        assert !StaOperationalIntegration.select(shSnapshot, train, lease, 3, 1100,
                session, List.of(source, reverseSource), false, "FORWARD").available()
                : "A later direction change invalidates old telemetry provenance";
        var reverseGrant = new OperationalAuthorityService.Grant(UUID.randomUUID(), train, lease, session,
                8, "SH", true, 3, "reverse-edge", 20, 20, 40,
                List.of(new OperationalAuthorityService.Segment("reverse-edge", 0, 20)), 1003, 1015);
        var reverseSnapshot = new OperationalAuthorityService.Snapshot(6, snapshot.session(), 3, 1100,
                3, "AVAILABLE", List.of(reverseGrant), List.of());
        assert StaOperationalIntegration.select(reverseSnapshot, train, lease, 3, 1150,
                session, List.of(source, reverseSource), true, "BACKWARD").available()
                : "Fresh reverse SH grant resumes without a driver demand";
        System.out.println("STA v6 permission freshness, provenance, lease, direction and executable gate passed");
    }
}
