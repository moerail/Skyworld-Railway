package net.skyworld.skytrain;

import java.util.List;
import java.util.UUID;
import net.skyworld.sta.api.v1.TrainMode;
import net.skyworld.sta.api.v1.TrainTelemetrySnapshot;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

/** Optional STA v6 boundary; this class is loaded only by StaTelemetryPublisher. */
final class StaOperationalIntegration {
    /** Bridge only an already accepted, still-published grant whose entire MA path is unchanged. */
    static final class Continuity {
        private record Proof(UUID grant,UUID lease,UUID controller,net.skyworld.sta.api.v9.TopologyDependency dependency) {}
        private final java.util.Map<UUID,Proof> proofs=new java.util.concurrent.ConcurrentHashMap<>();
        synchronized void clear(){proofs.clear();}
        synchronized OperationalPermission select(OperationalAuthorityService.Snapshot snapshot,UUID train,UUID lease,
                net.skyworld.sta.api.v5.RailNetworkService network,long now,UUID session,
                List<TrainTelemetrySnapshot> history,boolean reversed,String reverser) {
            long revision=network.graphRevision();
            var matches=snapshot==null?List.<OperationalAuthorityService.Grant>of():snapshot.grants().stream().filter(g->g.trainId().equals(train)).toList();
            var grant=matches.size()==1?matches.getFirst():null;
            var proof=proofs.get(train);
            boolean same=grant!=null&&proof!=null&&proof.grant().equals(grant.id())
                    &&proof.lease().equals(lease)&&proof.controller().equals(snapshot.session())
                    &&proof.dependency().edges().keySet().equals(new java.util.HashSet<>(grant.path().stream().map(OperationalAuthorityService.Segment::edgeId).toList()));
            boolean unchanged=false;
            if(same&&snapshot.graphRevision()<revision) {
                var check=network.checkDependencies(proof.dependency());
                unchanged=check!=null&&check.status().equals("UNCHANGED")&&check.graphRevision()==revision;
                if(!unchanged)proofs.remove(train);
            }
            var result=StaOperationalIntegration.select(snapshot,train,lease,revision,now,session,history,reversed,reverser,unchanged);
            if(network.graphRevision()!=revision)return OperationalPermission.unavailable("STALE",network.graphRevision(),snapshot==null?null:snapshot.session());
            if(result.available()&&!same) {
                var dependency=network.captureDependencies(revision,grant.path().stream().map(OperationalAuthorityService.Segment::edgeId).distinct().toList());
                if(dependency!=null)proofs.put(train,new Proof(grant.id(),lease,snapshot.session(),dependency));
                else proofs.remove(train);
            } else if(grant==null||!grant.executable())proofs.remove(train);
            return result;
        }
    }
    static OperationalPermission select(OperationalAuthorityService.Snapshot snapshot,
            UUID train, UUID lease, long graphRevision, long now, UUID session,
            List<TrainTelemetrySnapshot> history, boolean reversed, String reverser) {
        return select(snapshot,train,lease,graphRevision,now,session,history,reversed,reverser,false);
    }
    private static OperationalPermission select(OperationalAuthorityService.Snapshot snapshot,
            UUID train, UUID lease, long graphRevision, long now, UUID session,
            List<TrainTelemetrySnapshot> history, boolean reversed, String reverser,boolean unchangedPath) {
        UUID controlSession = snapshot == null ? null : snapshot.session();
        if (snapshot == null || snapshot.version() != OperationalAuthorityService.VERSION
                || !snapshot.status().equals("AVAILABLE") || snapshot.graphRevision() != graphRevision&&!unchangedPath
                || now < snapshot.emittedAtMillis() || now - snapshot.emittedAtMillis() > 1500)
            return OperationalPermission.unavailable("STALE", graphRevision, controlSession);
        if (lease == null) return OperationalPermission.unavailable("NO_DRIVER", graphRevision, controlSession);
        var grants = snapshot.grants().stream().filter(g -> g.trainId().equals(train)).toList();
        if (grants.size() != 1) return OperationalPermission.unavailable("NO_GRANT", graphRevision, controlSession);
        var grant = grants.getFirst();
        if(grant.graphRevision()!=snapshot.graphRevision())return OperationalPermission.unavailable("INVALID_GRANT",graphRevision,controlSession);
        if (!grant.executable() || !grant.driverLeaseId().equals(lease))
            return OperationalPermission.unavailable("NOT_EXECUTABLE", graphRevision, controlSession);
        if (!grant.telemetrySession().equals(session))
            return OperationalPermission.unavailable("SESSION_CHANGED", graphRevision, controlSession);
        var source = history.stream().filter(s -> s.sequence() == grant.telemetrySequence()).findFirst().orElse(null);
        if (source == null || !source.trainId().equals(train)
                || now < source.observedAtMillis() || now - source.observedAtMillis() > 1500)
            return OperationalPermission.unavailable("SOURCE_UNAVAILABLE", graphRevision, controlSession);
        boolean shunting=grant.mode().equals("SH");
        // SH may pass through neutral without a new demand. Actual travel-direction
        // changes still require a fresh grant based on telemetry in that direction.
        if (source.reversed() != reversed || source.cab() == null
                || (!shunting && !source.cab().reverser().equals(reverser))
                || history.stream().anyMatch(s -> s.sequence() > source.sequence()
                        && (s.reversed() != reversed || !s.world().equals(source.world())
                            || s.cab() == null || (!shunting && !s.cab().reverser().equals(reverser)))))
            return OperationalPermission.unavailable("DIRECTION_CHANGED", graphRevision, controlSession);
        if (grant.path().isEmpty() || !grant.path().getLast().edgeId().equals(grant.eoaEdgeId())
                || grant.ceilingKmh() <= 0 || !Double.isFinite(grant.remainingMeters()))
            return OperationalPermission.unavailable("INVALID_GRANT", graphRevision, controlSession);
        return new OperationalPermission(grant.id(), lease, controlSession, grant.mode(), grant.remainingMeters(),
                grant.ceilingKmh() / 3.6, graphRevision, "VALID");
    }
}
