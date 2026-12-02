package net.skyworld.skytrain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Minecart;
import org.bukkit.util.Vector;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

/** Runs on member entity schedulers; plans motion before delegating physical application. */
final class TrainMotionController {
    interface Host {
        boolean validateMemberTick(Train train, Minecart cart, ScheduledTask task);
        void refreshMemberIndexes(Train train);
        boolean isSameTrain(Minecart minecart, Entity other);
        String driverName(Train train);
    }

    private final SkyTrainPlugin plugin;
    private final TrainSettings settings;
    private final Host host;
    private final SwitchManager switchManager;
    private final LineInfrastructureManager infrastructureManager;
    private final TrainChunkLoader chunkLoader;
    private final StcsBridge stcsTelemetry;
    private final TrainMemberActuator actuator;
    private final TrainAudio audio;

    TrainMotionController(SkyTrainPlugin plugin, TrainSettings settings, Host host,
            SwitchManager switchManager, LineInfrastructureManager infrastructureManager,
            TrainChunkLoader chunkLoader, StcsBridge stcsTelemetry,
            TrainMemberActuator actuator, TrainAudio audio) {
        this.plugin = plugin;
        this.settings = settings;
        this.host = host;
        this.switchManager = switchManager;
        this.infrastructureManager = infrastructureManager;
        this.chunkLoader = chunkLoader;
        this.stcsTelemetry = stcsTelemetry;
        this.actuator = actuator;
        this.audio = audio;
    }

    /** Loading inhibits actuation, not the driver's selected handle. */
    static ActiveAtpState.Decision chunkAvailability(Train train,ActiveAtpState.Decision decision,boolean ready){
        if(ready)return decision;
        train.activeAtpReason="CHUNKS_LOADING";
        return ActiveAtpState.Decision.hold(train.operatingMode,"CHUNKS_LOADING");
    }

    void tickMember(Train train, Minecart cart, ScheduledTask task) {
        UUID entityId = cart.getUniqueId();
        if (!host.validateMemberTick(train, cart, task)) return;

        // Never mutate a cart while its asynchronous relocation is still in flight.
        if (actuator.relocationPending(entityId)) return;
        if (plugin.displaySync() != null) plugin.displaySync().observe(train.id(), cart);
        long now = System.currentTimeMillis();
        long currentTick = Bukkit.getCurrentTick();
        if (plugin.automation()!=null) {
            plugin.automation().passenger(train,cart);
            if (train.indexOf(entityId)==activeLeaderIndex(train)) {
                if(plugin.automation() instanceof GameplayRuntime gameplay) gameplay.tickLeader(train,cart,now);
                plugin.automation().tick(train,now);
                if(task.isCancelled()||!cart.isValid())return;
            }
        }
        if (train.driverEmergencyHold) DriverSafety.maintainBrake(train);
        if (train.protectionMode == ProtectionMode.RECOVERING) {
            train.powerNotch = 0;
            train.brakeNotch = 7;
            train.emergencyBrake = true;
            train.driveControlEnabled = true;
        }
        applyForcedSpacing(train);
        int index = train.indexOf(entityId);
        if(index==activeLeaderIndex(train)) {
            var before=train.tims.view(now);
            boolean previouslyLatched = train.tims.latched();
            var current=train.sampleIntegrity(now);
            if (!previouslyLatched && train.tims.latched())
                plugin.announceIntegrityHold(train, train.tims.latchedReason());
            if(!current.reason().startsWith("DEBOUNCING_")
                    && (before.state()!=current.state() || (!before.reason().startsWith("DEBOUNCING_")
                            && !before.reason().equals(current.reason()))) && plugin.telemetrySink()!=null)
                plugin.telemetrySink().driverEvent(train,null,"","INTEGRITY_CHANGED",current.state()+":"+current.reason());
        }
        boolean integrityHold=train.tims.view(now).brakeHeld();
        if(integrityHold) {
            train.powerNotch=0;
            if(train.tims.view(now).state()==TrainIntegrityMonitor.State.LOST
                    ||train.tims.latched()&&!AutomaticRestartState.startupOnly(train)) {
                train.moving=false;
                if(train.operatingMode!=OperatingMode.TR&&train.operatingMode!=OperatingMode.PT){train.integrityTrip=true;train.integrityTripReason=train.tims.latchedReason();}
                train.operatingMode=OperatingMode.TR;
            }
        }
        if (index == activeLeaderIndex(train)) {
            boolean stopped = train.currentSpeed() <= .001 && train.maxMemberSpeed() <= .001
                    && !train.members().isEmpty() && train.members().stream().allMatch(id -> {
                        var sample=train.snapshot(id);
                        return sample!=null && now>=sample.timeMillis && now-sample.timeMillis<=1000
                                && sample.velocity.lengthSquared()<=.000001;
                    });
            train.dispatcherBrake.apply(true, stopped,
                    train.operatingMode==OperatingMode.TR || train.operatingMode==OperatingMode.PT, now, trip -> {
                train.activeAtp.clear();
                train.operatingMode=trip ? OperatingMode.TR : OperatingMode.SB;
                if(trip)train.integrityTrip=false;
                train.powerNotch=0; train.brakeNotch=7; train.moving=false;
                train.activeAtpReason=trip ? "DISPATCHER_REVOKED" : "DISPATCHER_REROUTE";
                if (trip && plugin.telemetrySink()!=null)
                    plugin.telemetrySink().driverEvent(train,null,"","EMERGENCY_BRAKE_APPLIED","DISPATCHER_REVOKED");
            });
        }
        boolean chunksReady=true;
        if (index == activeLeaderIndex(train)) {
            if (settings.chunkLoadingEnabled() || (plugin.automation()!=null && plugin.automation().owns(train))) {
                chunksReady=chunkLoader.update(train, cart.getLocation(), settings.chunkLoadingRadius());
            } else {
                chunkLoader.release(train.id());
            }
        }
        cart.setSlowWhenEmpty(false);
        TrainMemberActuator.removeNonPlayerPassengers(cart);
        boolean playerPassenger = TrainMemberActuator.hasPlayerPassenger(cart);
        boolean smoothPassenger = playerPassenger
                && (settings.trainPhysicsHardLock() || settings.passengerSmoothingEnabled());
        double trainSpeedLimit = plugin.trainSpeedLimit(train);
        double entityMaxSpeed = train.updateEffectiveMaxSpeed(now, trainSpeedLimit, settings.maxSpeedChangePerTick());
        double passengerMotionFactor = settings.passengerVanillaMotionFactor();
        double controlledEntityMaxSpeed = smoothPassenger
                ? RailMath.clamp(
                        Math.max(0.4, (entityMaxSpeed + settings.passengerMaxCorrectionPerTick()) / passengerMotionFactor),
                        0.05,
                        VehicleProfile.MAX_SPEED * 2)
                : 0.0;
        cart.setMaxSpeed(smoothPassenger
                ? controlledEntityMaxSpeed
                : (settings.trainPhysicsHardLock() ? 0.0 : RailMath.clamp(entityMaxSpeed, 0.05, VehicleProfile.MAX_SPEED)));
        cart.setGravity(!settings.trainPhysicsHardLock() && train.properties().gravity > 0.0);
        cart.setInvulnerable(train.properties().invincible);
        cart.setSilent(!train.properties().soundEnabled);

        Location location = cart.getLocation();
        RailInfo rail = RailMath.findRail(location);

        if (rail == null) {
            TrainMemberTarget target = train.memberTarget(entityId, currentTick);
            if (settings.trainPhysicsHardLock()) {
                if (target != null && now - target.updatedAtMillis <= 1000L) {
                    actuator.applyTrainTarget(train, cart, entityId, target, location, now);
                } else {
                    MotionAdvance.hardStop(train,"RAIL_AND_TARGET_UNAVAILABLE");
                    TrainMemberActuator.stopMember(train,cart,entityId,location,now);
                }
                return;
            }

            Vector velocity = cart.getVelocity().multiply(0.7 * RailMath.clamp(train.properties().friction, 0.0, 4.0));
            if (velocity.lengthSquared() < 0.001) {
                velocity.zero();
            }
            cart.setVelocity(velocity);
            train.memberSpeed(entityId, TrainMemberActuator.horizontalSpeed(velocity));
            train.snapshot(entityId, new MemberSnapshot(entityId, location, velocity, now));
            return;
        }

        applyReverserDirection(train, now);
        Vector preference = cart.getVelocity();
        if (preference.lengthSquared() < 0.0001) {
            preference = train.rememberedDirection();
        }
        if (preference.lengthSquared() < 0.0001 && index == activeLeaderIndex(train)
                && train.memberCount() > 1) {
            preference = parkedFormationDirection(train, entityId, location, now);
            if (preference.lengthSquared() < 0.0001) {
                // Do not guess the parked leader's orientation from minecart yaw.
                // Another member's fresh position will resolve it on a later tick.
                cart.setVelocity(new Vector());
                train.memberSpeed(entityId, 0.0);
                train.snapshot(entityId, new MemberSnapshot(entityId, location, new Vector(), now));
                return;
            }
            train.rememberDirection(preference);
        }
        if (preference.lengthSquared() < 0.0001) {
            preference = RailMath.yawDirection(location.getYaw());
            if (train.reversed) {
                preference.multiply(-1.0);
            }
        }
        Vector direction = RailMath.direction(rail.rail.getShape(), preference);

        ActiveAtpState.Decision atp = null;
        if (index == activeLeaderIndex(train) && !train.dispatcherBrake.held() && !integrityHold && train.protectionMode == ProtectionMode.ACTIVE
                ) {
            var desk = plugin.driverDesks().stream().filter(d -> d.trainId().equals(train.id()))
                    .findFirst().orElse(null);
            double scale = plugin.getConfig().getDouble("infrastructure.blocks-per-meter", 1);
            OperationalPermission permission;
            OperatingMode before;
            // Read the source snapshot and install its decision atomically with both release phases.
            synchronized (train) {
                permission = plugin.telemetrySink() == null
                        ? OperationalPermission.unavailable("NO_STA")
                        : plugin.telemetrySink().operationalPermission(train.id(),
                                desk == null ? null : desk.leaseId(), now, train.reversed, train.reverser.name());
                permission = permission.cappedAt(plugin.trainSpeedLimit(train) * 20 / scale);
                before = train.operatingMode;
                atp = train.activeAtp.evaluate(permission, desk == null ? null : desk.leaseId(), before,
                        train.currentSpeed() <= .001 && train.maxMemberSpeed() <= .001,
                        train.reversed, train.reverser.name(),
                        Math.max(train.currentSpeed(), train.maxMemberSpeed()) * 20 / scale,
                        train.brakeNotch, now, plugin.activeAtpSettings());
                train.operatingMode = atp.mode();
                train.activeAtpLimitMps = permission.available() || atp.reason().equals("LAST_CONFIRMED_EOA")
                        ? atp.limitMps() : null;
                train.activeAtpReason = atp.reason();
                train.activeAtpBrakeLevel = atp.emergency() ? 8 : atp.minimumBrakeNotch();
            }
            if (permission.available() && atp.mode().permitsTraction()
                    && atp.mode().name().equals(permission.mode()) && plugin.telemetrySink() != null)
                plugin.telemetrySink().acknowledgeOperationalGrant(train.id(), desk.leaseId(),
                        permission.id(), permission.graphRevision());
            if (before != OperatingMode.TR && atp.mode() == OperatingMode.TR) {
                train.integrityTrip=false;
                plugin.getLogger().warning("ATP_TR train="+train.name()+" reason="+atp.reason());
                if (desk != null) plugin.announceAtpTrip(desk.driverId(), desk.leaseId());
                if (plugin.telemetrySink() != null)
                    plugin.telemetrySink().driverEvent(train, desk == null ? null : desk.driverId(),
                            host.driverName(train), "EMERGENCY_BRAKE_APPLIED", atp.reason());
            }
        }

        if (train.activeAtp.releasePending()) {
            atp = ActiveAtpState.Decision.hold(train.operatingMode, "RELEASE_PENDING");
            train.powerNotch = 0;
        }
        if(integrityHold) {
            atp=ActiveAtpState.Decision.hold(train.operatingMode,"TIMS_"+train.tims.view(now).reason());
            train.activeAtpBrakeLevel=8;train.activeAtpLimitMps=0.0;train.activeAtpReason=atp.reason();
        }
        atp=chunkAvailability(train,atp,chunksReady);
        if (train.dispatcherBrake.held()) {
            atp = ActiveAtpState.Decision.hold(train.operatingMode,
                    train.dispatcherBrake.trip() ? "DISPATCHER_REVOKED" : "DISPATCHER_REROUTE");
            train.activeAtpBrakeLevel=8; train.activeAtpLimitMps=0.0;
            train.activeAtpReason=atp.reason(); train.powerNotch=0;
        }

        boolean waiting = train.pauseUntilMillis > now;
        if (!waiting && train.pauseUntilMillis > 0L) {
            train.pauseUntilMillis = 0L;
        }
        boolean settlingReverse = reverseBraking(train, now);
        boolean controlledStop = (!train.driveControlEnabled && !train.moving) || waiting || settlingReverse
                || train.emergencyBrake || (atp != null && atp.emergency())
                || (plugin.gameplayOwns(train) && (integrityHold || train.dispatcherBrake.held() || train.driverEmergencyHold));
        boolean playerPushCoasting = controlledStop && train.playerPushActive && !train.dispatcherBrake.held() && !integrityHold;
        double desiredTrainSpeed = controlledStop ? 0.0
                : (train.driveControlEnabled ? train.maxSpeed : train.targetSpeed);

        if (!controlledStop && index == activeLeaderIndex(train) && rail.poweredRail && rail.powered) {
            desiredTrainSpeed = Math.max(desiredTrainSpeed, settings.poweredRailBoostSpeed());
        }
        if (!controlledStop && index == activeLeaderIndex(train)
                && rail.poweredRail && !rail.powered && settings.brakeOnUnpoweredRail()) {
            desiredTrainSpeed *= 0.25;
        }
        desiredTrainSpeed *= RailMath.clamp(train.properties().friction, 0.0, 4.0);
        desiredTrainSpeed = RailMath.clamp(desiredTrainSpeed, 0.0, trainSpeedLimit);
        SpeedLimit obstacleLimit = index == activeLeaderIndex(train)
                ? frontMinecartSpeedLimit(train, cart, location, direction, desiredTrainSpeed)
                : new SpeedLimit(desiredTrainSpeed, false);
        VehicleProfile vehicle = plugin.vehicleProfile();
        double effectiveGrade = direction.getY();
        if (index == activeLeaderIndex(train) && vehicle.forceMode()) {
            double consistLength = Math.max(0.0, train.spacing * (train.memberCount() - 1));
            TrainRailPath gradePath = train.trackPath();
            if (gradePath == null || !gradePath.isCompatible(location, train.reversed, consistLength)) {
                gradePath = TrainRailPath.create(location, direction, train.reversed, consistLength);
                if (gradePath != null) train.trackPath(gradePath);
            }
            double cap = settings.maxEffectiveGrade();
            effectiveGrade = gradePath == null
                    ? RailMath.clamp(direction.getY(), -cap, cap)
                    : gradePath.effectiveGrade(train.memberCount(), train.spacing, train.reversed, cap);
        }
        boolean speedController = index == activeLeaderIndex(train) && !train.speedControlledRecently(now);
        double speed;
        if (speedController && train.driveControlEnabled) {
            boolean tractionAllowed = !controlledStop
                    && train.moving
                    && train.reverser != Reverser.NEUTRAL
                    && CabOrientation.reversed(train.cabAtRear,train.reverser) == train.reversed
                    && train.powerNotch > 0
                    && train.brakeNotch == 0
                    && !train.emergencyBrake
                    && (atp == null || atp.tractionAllowed())
                    && train.currentSpeed() <= obstacleLimit.speed + 0.001;
            int effectiveBrake = Math.max(train.brakeNotch, atp == null ? 0 : atp.minimumBrakeNotch());
            boolean externalEmergency = obstacleLimit.emergencyBrake || settlingReverse
                    || (atp != null && atp.emergency());
            if (vehicle.forceMode()) {
                speed = train.updateDrivenForceSpeed(
                        now,
                        obstacleLimit.speed,
                        vehicle.tractionForce(train.powerNotch),
                        vehicle.brakeForce(effectiveBrake),
                        vehicle.mass(),
                        vehicle.rollingForce(),
                        vehicle.airForceFactor(),
                        vehicle.grade(),
                        effectiveGrade,
                        vehicle.baseSpeed(),
                        vehicle.weakeningSpeed(),
                        vehicle.minimumRatio(),
                        vehicle.autoDeceleration(),
                        vehicle.emergencyForce(),
                        externalEmergency,
                        tractionAllowed);
            } else {
                speed = train.updateDrivenSpeed(
                        now,
                        obstacleLimit.speed,
                        vehicle.powerAcceleration(train.powerNotch),
                        vehicle.brakeAcceleration(effectiveBrake),
                        vehicle.rolling(),
                        vehicle.air(),
                        vehicle.autoDeceleration(),
                        vehicle.autoEmergency(),
                        externalEmergency,
                        tractionAllowed);
            }
        } else if (speedController) {
            speed = train.updateCurrentSpeed(
                    now,
                    obstacleLimit.speed,
                    vehicle.autoAcceleration(),
                    playerPushCoasting ? settings.playerPushDecelerationPerTick() : vehicle.autoDeceleration(),
                    vehicle.autoEmergency(),
                    obstacleLimit.emergencyBrake || settlingReverse || (atp != null && atp.emergency()));
            if (playerPushCoasting && speed <= 0.001) {
                train.clearPlayerPush();
            }
        } else {
            speed = train.currentSpeed();
        }

        if (index == activeLeaderIndex(train)) {
            audio.playTracksideRunningSound(train, cart, speed, currentTick);
            audio.playBrakeSound(train, cart, now);
        }

        if (index == activeLeaderIndex(train) && !train.targetLayoutUpdatedRecently(now)) {
            layoutTrainTargets(train, location, direction, speed, now, currentTick,chunksReady);
        }
        // Layout may hard-stop or truncate a frame at its physical boundary.
        // The fallback actuator must not reuse the pre-layout integration speed.
        speed=train.currentSpeed();

        TrainMemberTarget target = train.memberTarget(entityId, currentTick);
        if (target == null || now - target.updatedAtMillis > 1000L) {
            if (settings.trainPhysicsHardLock()) {
                MotionAdvance.hardStop(train,"STALE_MOTION_TARGET");
                TrainMemberActuator.stopMember(train,cart,entityId,location,now);
                return;
            }
            Vector velocity = direction.lengthSquared() < 0.0001 || speed <= 0.0
                    ? new Vector()
                    : direction.clone().multiply(speed);
            cart.setVelocity(velocity);
            train.memberSpeed(entityId, speed);
            train.snapshot(entityId, new MemberSnapshot(entityId, location, velocity, now));
            return;
        }

        actuator.applyTrainTarget(train, cart, entityId, target, location, now);
    }

    static Vector parkedFormationDirection(Train train, UUID leaderId, Location leaderLocation, long now) {
        List<UUID> members = train.members();
        int leader = train.reversed ? members.size() - 1 : 0;
        if (members.size() < 2 || !members.get(leader).equals(leaderId)
                || leaderLocation.getWorld() == null) return new Vector();
        MemberSnapshot adjacent = train.snapshot(members.get(train.reversed ? leader - 1 : leader + 1));
        if (adjacent == null || !adjacent.worldName.equals(leaderLocation.getWorld().getName())
                || adjacent.timeMillis > now || now - adjacent.timeMillis > 2000) return new Vector();
        Vector direction = leaderLocation.toVector().subtract(adjacent.toVector());
        double lengthSquared = direction.lengthSquared();
        return lengthSquared >= 0.01 && lengthSquared <= 144.0 ? direction.normalize() : new Vector();
    }

    void layoutTrainTargets(Train train, Location leaderLocation, Vector direction, double speed,
            long now, long currentTick,boolean chunksReady) {
        List<UUID> members = train.members();
        if (members.isEmpty()) {
            return;
        }

        double consistLength = Math.max(0.0, train.spacing * (members.size() - 1));
        TrainRailPath trackPath = train.trackPath();
        if (trackPath == null || !trackPath.isCompatible(leaderLocation, train.reversed, consistLength)) {
            trackPath = TrainRailPath.create(leaderLocation, direction, train.reversed, consistLength);
            if (trackPath == null) {
                MotionAdvance.hardStop(train,"TRACK_PATH_UNAVAILABLE");
                return;
            }
            train.trackPath(trackPath);
        }

        double elapsedTicks = train.beginMotionFrame(now);
        double plannedDistance = speed * elapsedTicks;
        double automaticDistance=plugin.automation()==null?plannedDistance:plugin.automation().movementLimit(train,plannedDistance);
        double scale=plugin.getConfig().getDouble("infrastructure.blocks-per-meter",1);
        var bound=chunksReady?MotionAdvance.bound(plannedDistance,automaticDistance,train.activeAtp.remainingMeters(),scale,train.protectionMode==ProtectionMode.ACTIVE):new MotionAdvance.Bound(0,"CHUNKS_LOADING");
        if (chunksReady && (settings.chunkLoadingEnabled() || (plugin.automation()!=null && plugin.automation().owns(train)))
                && !chunkLoader.readyForMovement(trackPath, train.reversed, bound.distance()))
            bound = new MotionAdvance.Bound(0,"CHUNKS_LOADING");
        var pathForFrame=trackPath;
        var boundForFrame=bound;
        var frame=MotionAdvance.advance(train,trackPath,speed,elapsedTicks,bound,()->switchManager.prepareTrain(train,pathForFrame,leaderLocation,boundForFrame.distance()));
        speed=frame.speed();double movedThisFrame=frame.moved();
        if (movedThisFrame>0) {
            if (plugin.automation()!=null) plugin.automation().moved(train,movedThisFrame);
            infrastructureManager.observeTrainMovement(
                    train, trackPath.lastMoveProbes(), trackPath.lastMoveDistance());
        } else {
            infrastructureManager.observeTrainMovement(
                    train, trackPath.probeAhead(0.0, train.reversed), 0.0);
        }
        if (train.protectionMode == ProtectionMode.ACTIVE) {
            if (Double.isFinite(scale) && scale > 0) train.activeAtp.advance(movedThisFrame / scale);
        }
        Map<UUID, TrainMemberTarget> targets = new LinkedHashMap<>();
        List<TrainRailPath.MemberPlacement> placements = trackPath.placements(
                members.size(), train.spacing, train.reversed);
        switchManager.observeTrainLayout(train, placements, now);
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            TrainRailPath.MemberPlacement placement = placements.get(memberIndex);
            Location targetLocation = placement.location();
            Vector targetDirection = placement.direction();
            targetLocation.setYaw(TrainMemberActuator.yawFromDirection(targetDirection));
            targetLocation.setPitch(0.0F);
            targets.put(members.get(memberIndex),
                    new TrainMemberTarget(targetLocation, targetDirection, speed, now));
        }
        train.publishMotionFrame(targets, now, currentTick);
        if (plugin.displaySync() != null) plugin.displaySync().publish(train.id(), targets);
        if (speed > 0.001) {
            int leaderIndex = activeLeaderIndex(train);
            train.rememberDirection(placements.get(leaderIndex).direction());
        }
        if (plugin.getConfig().getBoolean("settings.stcs-telemetry-enabled", true)) {
            long publishTicks = Math.max(1L,
                    plugin.getConfig().getLong("settings.stcs-telemetry-publish-interval-ticks", 5L));
            long reconcileTicks = Math.max(20L,
                    plugin.getConfig().getLong("settings.stcs-telemetry-reconcile-interval-ticks",
                            plugin.getConfig().getLong("settings.stcs-telemetry-heartbeat-ticks", 100L)));
            stcsTelemetry.observe(train, host.driverName(train), movedThisFrame,
                    now, publishTicks * 50L, reconcileTicks * 50L);
        }
    }

    void applyReverserDirection(Train train, long now) {
        if (!train.driveControlEnabled || train.reverser == Reverser.NEUTRAL) {
            return;
        }
        boolean desiredReversed = CabOrientation.reversed(train.cabAtRear,train.reverser);
        if (train.reversed == desiredReversed) {
            return;
        }
        if (Math.max(train.currentSpeed(), train.maxMemberSpeed()) > settings.driveDirectionChangeSpeed()) {
            return;
        }

        train.reversed = desiredReversed;
        host.refreshMemberIndexes(train);
        train.reverseRememberedDirection();
        train.reverseMileageDirection();
        train.clearSnapshots();
        train.clearMemberSpeeds();
        train.clearMemberTargets();
        train.seedCurrentSpeed(0.0);
        train.reverseSettleUntilMillis = Math.max(train.reverseSettleUntilMillis, now + settings.reverseSettleTicks() * 50L);
    }

    boolean reverseBraking(Train train, long now) {
        if (!train.reversePending && train.reverseSettleUntilMillis <= 0L && train.reverseBrakeDeadlineMillis <= 0L) {
            return false;
        }
        if (now < train.reverseSettleUntilMillis) {
            return true;
        }
        if (now < train.reverseBrakeDeadlineMillis
                && Math.max(train.currentSpeed(), train.maxMemberSpeed()) > settings.reverseReleaseSpeed()) {
            return true;
        }

        train.reverseSettleUntilMillis = 0L;
        train.reverseBrakeDeadlineMillis = 0L;
        if (train.reversePending) {
            train.reversePending = false;
            train.reversed = !train.reversed;
            host.refreshMemberIndexes(train);
            train.reverseRememberedDirection();
            train.reverseMileageDirection();
            train.clearSnapshots();
            train.clearMemberSpeeds();
            train.clearMemberTargets();
            train.seedCurrentSpeed(0.0);
            return true;
        }
        return false;
    }

    SpeedLimit frontMinecartSpeedLimit(Train train, Minecart cart, Location location, Vector direction,
            double desiredSpeed) {
        if (!settings.frontMinecartDetectionEnabled() || desiredSpeed <= 0.001 || direction.lengthSquared() < 0.0001) {
            return new SpeedLimit(desiredSpeed, false);
        }

        Vector forward = direction.clone().setY(0.0);
        if (forward.lengthSquared() < 0.0001) {
            return new SpeedLimit(desiredSpeed, false);
        }
        forward.normalize();

        double detectionDistance = settings.frontMinecartDetectionDistance();
        double stopDistance = Math.min(settings.frontMinecartStopDistance(), detectionDistance - 0.1);
        double lateralDistance = settings.frontMinecartLateralDistance();
        double closest = Double.MAX_VALUE;

        for (Entity entity : cart.getNearbyEntities(detectionDistance, 2.0, detectionDistance)) {
            if (!(entity instanceof Minecart other) || !other.isValid() || other.isDead()) {
                continue;
            }
            if (other.getUniqueId().equals(cart.getUniqueId()) || train.contains(other.getUniqueId())
                    || host.isSameTrain(cart, other)) {
                continue;
            }
            if (!other.getWorld().equals(cart.getWorld())) {
                continue;
            }

            Vector offset = other.getLocation().toVector().subtract(location.toVector());
            if (Math.abs(offset.getY()) > 1.75) {
                continue;
            }
            Vector flat = offset.clone().setY(0.0);
            double aheadDistance = flat.dot(forward);
            if (aheadDistance <= 0.0 || aheadDistance > detectionDistance) {
                continue;
            }
            double lateralSquared = Math.max(0.0, flat.lengthSquared() - aheadDistance * aheadDistance);
            if (lateralSquared > lateralDistance * lateralDistance) {
                continue;
            }
            closest = Math.min(closest, aheadDistance);
        }

        if (closest == Double.MAX_VALUE) {
            return new SpeedLimit(desiredSpeed, false);
        }
        if (closest <= stopDistance) {
            return new SpeedLimit(0.0, true);
        }

        double range = Math.max(0.1, detectionDistance - stopDistance);
        double ratio = RailMath.clamp((closest - stopDistance) / range, 0.0, 1.0);
        boolean emergencyBrake = closest <= stopDistance + 0.75;
        return new SpeedLimit(Math.min(desiredSpeed, desiredSpeed * ratio), emergencyBrake);
    }

    double coupledMemberSpeed(Train train, double baseSpeed, MemberSnapshot target, double followDistance,
            boolean controlledStop) {
        if (target == null || followDistance < 0.0) {
            return baseSpeed;
        }

        double spacing = Math.max(0.1, train.spacing);
        double targetSpeed = TrainMemberActuator.horizontalSpeed(target.velocity);
        double hardStopDistance = spacing * settings.coupledHardStopRatio();

        if (followDistance <= hardStopDistance) {
            return 0.0;
        }
        if (controlledStop || train.reversePending) {
            return RailMath.clamp(Math.min(baseSpeed, targetSpeed + settings.coupledBrakeSpeedBuffer()), 0.0, train.maxSpeed);
        }

        return RailMath.clamp(baseSpeed, 0.0, train.maxSpeed);
    }

    int activeLeaderIndex(Train train) {
        return train.reversed ? Math.max(0, train.memberCount() - 1) : 0;
    }

    void applyForcedSpacing(Train train) {
        if (settings.forceTightSpacing()) {
            train.spacing = settings.tightSpacing();
        }
    }

    static boolean sameWorld(MemberSnapshot snapshot, Location location) {
        return location.getWorld() != null && snapshot.worldName.equals(location.getWorld().getName());
    }

    private static final class SpeedLimit {
        private final double speed;
        private final boolean emergencyBrake;
        private SpeedLimit(double speed, boolean emergencyBrake) {
            this.speed = speed;
            this.emergencyBrake = emergencyBrake;
        }
    }
}
