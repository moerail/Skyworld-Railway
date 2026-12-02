package net.skyworld.skytrain;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.bukkit.plugin.ServicePriority;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.skyworld.sta.api.v1.*;
import net.skyworld.sta.api.v5.*;
import net.skyworld.sta.api.v3.*;
import java.util.function.Consumer;

final class StaTelemetryPublisher implements TelemetrySink, TelemetryService, ConsistObservationService, net.skyworld.sta.api.v5.DriverDeskService, net.skyworld.sta.api.v6.DispatcherBrakeService {
    private final SkyTrainPlugin plugin;
    private final UUID session = UUID.randomUUID();
    private final StaOperationalIntegration.Continuity operationalContinuity=new StaOperationalIntegration.Continuity();
    private final AtomicLong sequence = new AtomicLong();
    private final LatestMessageStore store;
    private final ConcurrentMap<UUID, TrainTelemetrySnapshot> previous = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, List<TrainTelemetrySnapshot>> curveHistory = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, UUID> acknowledgedOperational = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, UUID> acknowledgementPending = new ConcurrentHashMap<>();
    private final double scale;
    private final ScheduledTask task;
    private volatile boolean closed;
    private volatile boolean warned;
    private volatile List<ConsistObservation> consists = List.of();
    private long nextConsistSample;
    private final ConcurrentMap<UUID, ConsistObservation> destructions = new ConcurrentHashMap<>();
    private final java.nio.file.Path destructionFile;
    private String savedDestructions = "";
    StaTelemetryPublisher(SkyTrainPlugin plugin) {
        this.plugin = plugin;
        destructionFile = plugin.getDataFolder().toPath().resolve("confirmed-destructions.json");
        try {
            if (java.nio.file.Files.exists(destructionFile)) {
                var saved = new com.google.gson.Gson().fromJson(java.nio.file.Files.readString(destructionFile), ConsistObservation[].class);
                for (var receipt : saved) {
                    if (!receipt.confirmedDestruction()) throw new UiException("Incomplete destruction receipt", "Неполное подтверждение удаления");
                    destructions.put(receipt.train(), receipt);
                }
            }
        } catch (java.io.IOException | RuntimeException ex) {
            throw new IllegalStateException("Invalid destruction receipts; original file retained", ex);
        }
        scale = plugin.getConfig().getDouble("infrastructure.blocks-per-meter", 1.0);
        if (!Double.isFinite(scale) || scale <= 0) throw new UiException("Invalid distance scale", "Недопустимый масштаб расстояния");
        store = new LatestMessageStore(session, 16384, ex -> plugin.getLogger().warning("STA consumer failed: " + ex));
        task = plugin.getServer().getAsyncScheduler().runAtFixedRate(plugin, t -> {
            store.dispatch(); store.pruneRemovals(System.currentTimeMillis() - 120000);
            try { sampleConsists(); }
            catch (RuntimeException ex) { warn("STA consist sampling failed; previous observations retained: " + ex); }
        }, 50, 50, TimeUnit.MILLISECONDS);
        plugin.getServer().getServicesManager().register(TelemetryService.class, this, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(ConsistObservationService.class, this, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(net.skyworld.sta.api.v5.DriverDeskService.class, this, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(net.skyworld.sta.api.v6.DispatcherBrakeService.class, this, plugin, ServicePriority.Normal);
        plugin.getLogger().info("STA v5 telemetry provider active; legacy position reporting disabled.");
    }
    public UUID sessionId() { return session; }
    public CompletionStage<String> hold(UUID trainId, UUID operationId, boolean stoppedOnly) {
        if (closed) return CompletableFuture.completedFuture("UNAVAILABLE");
        var train=plugin.observedTrains().stream().filter(t->t.id().equals(trainId)).findFirst().orElse(null);
        return train==null ? CompletableFuture.completedFuture("UNKNOWN_TRAIN")
                : train.dispatcherBrake.request(operationId,stoppedOnly,System.currentTimeMillis());
    }
    public boolean resume(UUID trainId, UUID operationId) {
        var train=plugin.observedTrains().stream().filter(t->t.id().equals(trainId)).findFirst().orElse(null);
        return !closed && train!=null && train.dispatcherBrake.resume(operationId);
    }
    public boolean stoppedHeld(UUID trainId, UUID operationId) {
        var train=plugin.observedTrains().stream().filter(t->t.id().equals(trainId)).findFirst().orElse(null);
        long now=System.currentTimeMillis();
        return !closed && train!=null && train.dispatcherBrake.held(operationId)
                && train.currentSpeed()<=.001 && train.maxMemberSpeed()<=.001 && !train.members().isEmpty()
                && train.members().stream().allMatch(id->{ var sample=train.snapshot(id);
                    return sample!=null && now>=sample.timeMillis && now-sample.timeMillis<=1000
                            && sample.velocity.lengthSquared()<=.000001; });
    }
    public Collection<net.skyworld.sta.api.v5.DriverDeskService.Desk> driverDesks() { return toDesks(plugin.driverDesks()); }
    static List<net.skyworld.sta.api.v5.DriverDeskService.Desk> toDesks(Collection<DriverDeskSnapshot> desks) {
        return desks.stream().map(d -> new net.skyworld.sta.api.v5.DriverDeskService.Desk(
                d.trainId(), d.driverId(), d.leaseId(), d.atpMode())).toList();
    }
    @Override public CabAuthorityView cabAuthority(UUID train, UUID lease, long now) {
        return StaCabIntegration.query(plugin.getServer().getServicesManager(), train, lease, now);
    }
    @Override public ShadowCurve.Input shadowCurveInput(UUID train, UUID lease, long now,
            boolean reversed, String reverser) {
        try {
            var services = plugin.getServer().getServicesManager();
            var authority = services.load(net.skyworld.sta.api.v5.ShadowAuthorityService.class);
            var network = services.load(RailNetworkService.class);
            if (network == null || Double.compare(network.blocksPerMeter(), scale) != 0
                    || Double.compare(plugin.getConfig().getDouble("infrastructure.blocks-per-meter", 1), scale) != 0)
                return ShadowCurve.Input.unavailable("SCALE_UNAVAILABLE");
            return StaCabIntegration.curveInput(authority == null ? null : authority.snapshot(),
                    train, lease, network.graphRevision(), now, session,
                    curveHistory.getOrDefault(train, List.of()), reversed, reverser);
        } catch (RuntimeException | LinkageError ex) { return ShadowCurve.Input.unavailable("UNAVAILABLE"); }
    }
    @Override public OperationalPermission operationalPermission(UUID train, UUID lease, long now,
            boolean reversed, String reverser) {
        try {
            var services = plugin.getServer().getServicesManager();
            var authority = services.load(net.skyworld.sta.api.v6.OperationalAuthorityService.class);
            var network = services.load(RailNetworkService.class);
            if (network == null || Double.compare(network.blocksPerMeter(), scale) != 0)
                return OperationalPermission.unavailable("SOURCE_UNAVAILABLE");
            if (authority == null)
                return OperationalPermission.unavailable("SOURCE_UNAVAILABLE", network.graphRevision(), null);
            return operationalContinuity.select(authority.operationalSnapshot(), train, lease,
                    network, now, session,
                    curveHistory.getOrDefault(train, List.of()), reversed, reverser);
        } catch (RuntimeException | LinkageError ex) {
            return OperationalPermission.unavailable("UNAVAILABLE");
        }
    }
    @Override public void acknowledgeOperationalGrant(UUID train, UUID lease, UUID grant, long graphRevision) {
        if (grant == null || grant.equals(acknowledgedOperational.get(train))
                || grant.equals(acknowledgementPending.get(train))) return;
        acknowledgementPending.put(train, grant);
        try {
            plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
                try {
                    var service = plugin.getServer().getServicesManager()
                            .load(net.skyworld.sta.api.v6.OperationalAuthorityService.class);
                    if (service != null && service.acknowledgeGrant(train, lease, grant, graphRevision))
                        acknowledgedOperational.put(train, grant);
                } catch (RuntimeException | LinkageError ignored) {
                    // A lost acknowledgement conservatively retains the previous reservation.
                } finally {
                    acknowledgementPending.remove(train, grant);
                }
            });
        } catch (RuntimeException ex) {
            acknowledgementPending.remove(train, grant);
        }
    }
    public void driverEvent(Train train, UUID driver, String driverName, String type, String reason) {
        try {
            var service = plugin.getServer().getServicesManager().load(RailwayEventService.class);
            if (service != null) service.publish("STF", RailwayEvent.Type.valueOf(type), train.id(), train.name(),
                    driver, driverName, reason);
            else warn("STA event service unavailable; driver safety actions still applied");
        } catch (RuntimeException | LinkageError ex) { warn("Driver event delivery failed: " + ex); }
    }
    private static TrainIntegrity integrityReport(Train train,long now) {
        var v=train.tims.view(now);
        return new TrainIntegrity(TrainIntegrity.State.valueOf(v.state().name()),v.reason(),v.observedAtMillis(),
                v.confirmedAtMillis(),v.expectedMembers(),v.affectedMembers(),v.brakeHeld());
    }
    public Collection<ConsistObservation> consistObservations() { return consists; }
    public Consumer<UUID> beginRemoval(Train train) {
        var expected = List.copyOf(train.members());
        var evidence = train.memberEvidence();
        List<ConsistObservation.Member> members = new ArrayList<>();
        for (UUID id : expected) {
            var e = evidence.get(id);
            if (e == null) return ignored -> {};
            var p = e.position();
            members.add(new ConsistObservation.Member(id, p.worldName, p.x, p.y, p.z,
                    p.timeMillis, System.currentTimeMillis(), ConsistObservation.State.REMOVED));
        }
        return new RemovalConfirmation(expected, () -> destructions.put(train.id(),
                new ConsistObservation(session, sequence.incrementAndGet(), train.id(), train.name(),
                        System.currentTimeMillis(), expected, members, true)));
    }
    public void protectionEvent(Train train, UUID actor, String actorName, String previous, String next) {
        try {
            var operational = plugin.getServer().getServicesManager()
                    .load(net.skyworld.sta.api.v6.OperationalAuthorityService.class);
            if (operational != null) operational.revokeForChannelChange(train.id());
        } catch (RuntimeException | LinkageError ex) { warn("Protection-channel revocation failed: " + ex); }
        try {
            var service = plugin.getServer().getServicesManager().load(RailwayEventService.class);
            if (service != null) service.publishDetailed("STF", RailwayEvent.Type.ATP_MODE_CHANGED,
                    train.id(), train.name(), null, "", "MODE_COMMAND",
                    Map.of("actorId", actor.toString(), "actorName", actorName, "previous", previous, "next", next));
        } catch (RuntimeException | LinkageError ex) { warn("Protection event delivery failed: " + ex); }
    }
    public void switchEvent(UUID trainId, String trainName, SkyTrainSwitch railwaySwitch,
            String type, String reason, String previous, String next, String entry) {
        try {
            var service = plugin.getServer().getServicesManager().load(RailwayEventService.class);
            if (service != null) service.publishDetailed("STF", RailwayEvent.Type.valueOf(type), trainId, trainName,
                    null, "", reason, Map.of("switchId", railwaySwitch.id.toString(),
                    "switchName", railwaySwitch.localName, "world", railwaySwitch.pivot.worldName(),
                    "previous", previous, "next", next, "entry", entry));
        } catch (RuntimeException | LinkageError ex) { warn("Switch event delivery failed: " + ex); }
    }
    private void sampleConsists() {
        long now = System.currentTimeMillis();
        if (closed || now < nextConsistSample || !plugin.isRailInfrastructureReady()) return;
        nextConsistSample = now + 250;
        List<ConsistObservation> result = new ArrayList<>();
        for (Train train : plugin.observedTrains()) {
            List<ConsistObservation.Member> members = new ArrayList<>();
            train.memberEvidence().forEach((id, e) -> {
                var p = e.position();
                members.add(new ConsistObservation.Member(id, p.worldName, p.x, p.y, p.z,
                        p.timeMillis, e.stateAtMillis(), ConsistObservation.State.valueOf(e.state())));
            });
            result.add(new ConsistObservation(session, sequence.incrementAndGet(), train.id(), train.name(),
                    now, train.tims.manifest(), members, false, integrityReport(train,now)));
        }
        // Persist before publication; receipts survive missed sampling and server restarts.
        var receipts = destructions.values().stream().sorted(Comparator.comparing(r -> r.train().toString())).toList();
        String json = new com.google.gson.Gson().toJson(receipts);
        if (!json.equals(savedDestructions)) {
            try {
                var tmp = destructionFile.resolveSibling(destructionFile.getFileName() + ".tmp");
                java.nio.file.Files.writeString(tmp, json);
                try { java.nio.file.Files.move(tmp, destructionFile, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                    java.nio.file.Files.move(tmp, destructionFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                savedDestructions = json;
            } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot persist destruction receipts", ex); }
        }
        var live = result.stream().map(ConsistObservation::train).collect(java.util.stream.Collectors.toSet());
        for (var receipt : receipts) if (!live.contains(receipt.train())) result.add(new ConsistObservation(
                session, sequence.incrementAndGet(), receipt.train(), receipt.name(), now,
                receipt.expectedMembers(), receipt.members(), true));
        // Absence alone never means track clear.
        consists = List.copyOf(result);
    }
    public Collection<StaMessage> snapshots() { return store.snapshots(); }
    public Subscription subscribe(Consumer<StaMessage> listener) { return store.subscribe(listener); }
    public void observe(Train train, String driver, long now, long interval) {
        if (closed) return;
        try {
            TrainRailPath path = train.trackPath();
            TrainTrackPosition p = path == null ? null : path.activeLeaderTrackPosition(train.reversed);
            if (p == null || train.memberCount() < 1) return;
            double speed = Math.max(train.currentSpeed(), train.maxMemberSpeed());
            TrainMode mode = train.properties().conductionMode.automatic() ? TrainMode.AUTOMATIC : TrainMode.MANUAL;
            var old = previous.get(train.id());
            var cab = new TrainTelemetrySnapshot.CabState(train.protectionMode.name(), train.reverser.name(),
                    train.powerNotch, train.brakeNotch, train.emergencyBrake,
                    train.protectionMode == ProtectionMode.RECOVERING || train.driverEmergencyHold);
            boolean moving = speed > 0.001;
            if (old != null && now - old.observedAtMillis() < Math.max(50, interval)
                    && old.reversed() == train.reversed && old.moving() == moving && old.mode() == mode
                    && Objects.equals(old.cab(), cab)
                    && Objects.equals(old.trainNumber(), train.properties().trainNumber)
                    && Objects.equals(old.driverName(), Objects.requireNonNullElse(driver, ""))
                    && old.world().equals(p.worldName) && old.memberCount() == train.memberCount()) return;
            long seq = sequence.incrementAndGet();
            var state = new TrainTelemetrySnapshot(train.id(), train.name(), seq, now, p.worldName,
                    p.railX, p.railY, p.railZ, p.x, p.y, p.z, p.motionX, p.motionY, p.motionZ,
                    Math.max(0, speed) * 20.0 / scale, train.spacing * Math.max(0, train.memberCount() - 1) / scale,
                    train.memberCount(), moving, train.reversed, mode, driver, cab, train.properties().trainNumber);
            var m = new StaMessage(new StaMessage.Header(StaMessage.VERSION, StaMessage.Kind.TELEMETRY_REPORT,
                    StaMessage.Source.STF, session, seq, now, train.id()), new StaMessage.Physical(state, scale), null);
            if (store.offer(m)) {
                curveHistory.compute(train.id(), (id, history) -> {
                    var next = new ArrayList<TrainTelemetrySnapshot>();
                    if (history != null) history.stream().filter(s -> now - s.observedAtMillis() <= 1500)
                            .skip(Math.max(0, history.size() - 63)).forEach(next::add);
                    next.add(state);
                    return List.copyOf(next);
                });
                previous.put(train.id(), state);
                if (old != null && old.cab() != null && !old.cab().emergencyBrake() && cab.emergencyBrake()) {
                    driverEvent(train, null, driver, "EMERGENCY_BRAKE_APPLIED",
                            train.driverEmergencyHold ? "DRIVER_HOLD"
                            : train.protectionMode == ProtectionMode.RECOVERING ? "RECOVERING" : "EB_INPUT");
                }
            }
            else warn("STA capacity/order rejected telemetry");
        } catch (RuntimeException ex) { warn("STA observation failed: " + ex); }
    }
    private void warn(String message) { if (!warned) { warned = true; plugin.getLogger().warning(message); } }
    public void remove(UUID id) {
        if (id == null || closed) return;
        previous.remove(id);
        curveHistory.remove(id);
        acknowledgedOperational.remove(id);
        acknowledgementPending.remove(id);
        store.offer(new StaMessage(new StaMessage.Header(StaMessage.VERSION, StaMessage.Kind.TRAIN_REMOVED,
                StaMessage.Source.STF, session, sequence.incrementAndGet(), System.currentTimeMillis(), id), null, null));
    }
    public StcsTrackSnapshot query(TrainTrackPosition p) {
        var service = plugin.getServer().getServicesManager().load(RailNetworkService.class);
        if (service == null || service.protocolVersion() != net.skyworld.sta.api.v5.StaMessage.VERSION) return null;
        try {
            var n = service.query(new RailNetworkService.RailQuery(p.worldName, p.railX, p.railY, p.railZ,
                    p.motionX, p.motionY, p.motionZ));
            if (n == null || n.position() == null) return StcsTrackSnapshot.unavailable();
            var t = n.position();
            String switchState = "UNKNOWN", switchDirection = "UNKNOWN";
            try {
                switchState = n.nextSwitchState();
                switchDirection = n.nextSwitchDirection();
            } catch (NoSuchMethodError oldSta) { /* Older STA still supplies navigation and distance. */ }
            return new StcsTrackSnapshot(t.edgeId(), t.edgeFromNodeId(), t.edgeToNodeId(), t.edgeOffsetMeters(),
                    t.edgeLengthMeters(), t.graphRevision(), t.line(), t.mileageMeters(), n.nextType(), n.nextName(),
                    n.nextMileageMeters(), n.distanceMeters(), n.nextSwitchName(), n.nextSwitchMileageMeters(),
                    n.nextSwitchPosition(), n.nextSwitchDistanceMeters(), switchState, switchDirection);
        } catch (RuntimeException ex) { warn("STA navigation unavailable: " + ex); return StcsTrackSnapshot.unavailable(); }
    }
    public void close() {
        closed = true; task.cancel();
        plugin.getServer().getServicesManager().unregister(TelemetryService.class, this);
        plugin.getServer().getServicesManager().unregister(ConsistObservationService.class, this);
        plugin.getServer().getServicesManager().unregister(net.skyworld.sta.api.v5.DriverDeskService.class, this);
        plugin.getServer().getServicesManager().unregister(net.skyworld.sta.api.v6.DispatcherBrakeService.class, this);
        consists = List.of();
        store.close(); previous.clear();operationalContinuity.clear();
        curveHistory.clear();
        acknowledgedOperational.clear();
        acknowledgementPending.clear();
    }
    public StationForecast stationAhead(TrainTrackPosition p,double maxBlocks) {
        try {
            var service=plugin.getServer().getServicesManager().load(RailNetworkService.class);
            if(service==null || service.protocolVersion()!=net.skyworld.sta.api.v5.StaMessage.VERSION || Math.abs(service.blocksPerMeter()-scale)>0.000001) return null;
            var target=service.stationAhead(new RailNetworkService.RailQuery(p.worldName,p.railX,p.railY,p.railZ,
                    p.motionX,p.motionY,p.motionZ),maxBlocks/scale);
            if(target==null || target.graphRevision()!=service.graphRevision()
                    || System.currentTimeMillis()-target.observedAtMillis()>1000) return null;
            double fraction=(p.x-(p.railX+0.5))*p.motionX+(p.z-(p.railZ+0.5))*p.motionZ;
            return new StationForecast(target.graphRevision(),target.observedAtMillis(),
                    target.world()+":"+target.signX()+":"+target.signY()+":"+target.signZ(),
                    Math.max(0,target.distanceMeters()*target.blocksPerMeter()-fraction));
        } catch(RuntimeException|LinkageError ex) { warn("STA station forecast unavailable: "+ex); return null; }
    }
}
