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

    private void sampleRollingRail(Train train,Minecart cart,long now){
        var rail=RailMath.findRail(cart.getLocation());if(rail==null){train.tcRailSamples.remove(cart.getUniqueId());return;}
        var preference=train.rememberedDirection();if(preference.lengthSquared()<.0001)preference=RailMath.yawDirection(cart.getLocation().getYaw());
        var direction=RailMath.direction(rail.rail.getShape(),preference).normalize();int bumper=0;
        var contact=new net.skyworld.skytrain.api.GameplayEngine.RailContact(rail.block.getWorld().getName(),rail.block.getX(),rail.block.getY(),rail.block.getZ(),direction.getX(),direction.getZ());
        train.tcMemberSigns.put(cart.getUniqueId(),new Train.SignObservation(now,GameplayRails.signs(rail.block).stream().map(s->new net.skyworld.skytrain.api.GameplayEngine.SignContact(s,contact)).toList()));
        if(rail.poweredRail&&rail.powered){
            int dx=Math.abs(direction.getX())>.1?(direction.getX()>0?1:-1):0,dz=Math.abs(direction.getZ())>.1?(direction.getZ()>0?1:-1):0;
            Block back=rail.block.getRelative(-dx,0,-dz),front=rail.block.getRelative(dx,0,dz);
            if(Bukkit.isOwnedByCurrentRegion(back.getLocation())&&Bukkit.isOwnedByCurrentRegion(front.getLocation())){
                boolean b=back.getType().isOccluding(),f=front.getType().isOccluding();bumper=b&&f?2:b?1:f?-1:0;
            }
        }
        train.tcRailSamples.put(cart.getUniqueId(),new TcRollingPhysics.Sample(now,rail.poweredRail,rail.powered,direction.getY(),bumper));
    }
    private static double rollingSpeed(Train train,long now){
        double total=0;for(var id:train.members()){
            var sample=train.tcRailSamples.get(id);if(sample==null||now<sample.at()||now-sample.at()>1000)return 0;
            total+=TcRollingPhysics.step(Double.isFinite(train.tcEnergy)?train.tcEnergy:train.currentSpeed(),sample,train.properties().friction,train.properties().gravity);
        }
        return total/Math.max(1,train.memberCount());
    }

    void tickMember(Train train, Minecart cart, ScheduledTask task) {
        UUID entityId = cart.getUniqueId();
        if (!host.validateMemberTick(train, cart, task)) return;

        // Never mutate a cart while its asynchronous relocation is still in flight.
        if (actuator.relocationPending(entityId)) return;
        if (plugin.displaySync() != null) plugin.displaySync().observe(train.id(), cart);
        long now = System.currentTimeMillis();
        long currentTick = Bukkit.getCurrentTick();
        sampleRollingRail(train,cart,now);
        if (plugin.automation()!=null) {
            plugin.automation().passenger(train,cart);
            if (train.indexOf(entityId)==activeLeaderIndex(train)) {
                if(plugin.automation() instanceof GameplayRuntime gameplay) gameplay.tickLeader(train,cart,now);
                plugin.automation().tick(train,now);
                if(task.isCancelled()||!cart.isValid())return;
            }
        }
        applyForcedSpacing(train);
        int index = train.indexOf(entityId);
        boolean integrityHold=false; // Physics availability is checked by GameplayRuntime.
        boolean chunksReady=true;
        if (index == activeLeaderIndex(train)) {
            if (settings.chunkLoadingEnabled() || (plugin.automation()!=null && plugin.automation().owns(train))) {
                chunksReady=chunkLoader.update(train, cart.getLocation(), Math.max(1,settings.chunkLoadingRadius()));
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
        atp=chunkAvailability(train,atp,chunksReady);
        boolean waiting = train.pauseUntilMillis > now;
        if (!waiting && train.pauseUntilMillis > 0L) {
            train.pauseUntilMillis = 0L;
        }
        boolean settlingReverse = reverseBraking(train, now);
        boolean controlledStop = (!train.tcFreeRolling && !train.driveControlEnabled && !train.moving) || waiting || settlingReverse
                || train.emergencyBrake || (atp != null && atp.emergency());
        boolean playerPushCoasting = controlledStop && train.playerPushActive && !train.dispatcherBrake.held() && !integrityHold;
        double desiredTrainSpeed = controlledStop ? 0.0
                : (train.driveControlEnabled ? train.maxSpeed : train.targetSpeed);

        if (!train.gameplayManaged && !controlledStop && index == activeLeaderIndex(train) && rail.poweredRail && rail.powered) {
            desiredTrainSpeed = Math.max(desiredTrainSpeed, settings.poweredRailBoostSpeed());
        }
        if (!train.gameplayManaged && !controlledStop && index == activeLeaderIndex(train)
                && rail.poweredRail && !rail.powered && settings.brakeOnUnpoweredRail()) {
            desiredTrainSpeed *= 0.25;
        }
        desiredTrainSpeed *= RailMath.clamp(train.properties().friction, 0.0, 4.0);
        desiredTrainSpeed = RailMath.clamp(desiredTrainSpeed, 0.0, trainSpeedLimit);
        if((train.tcFreeRolling||train.tcActionVelocity>=0)&&!controlledStop)desiredTrainSpeed=trainSpeedLimit;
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
        if(index==activeLeaderIndex(train)&&train.tcActionVelocity>=0&&!controlledStop){
            train.seedCurrentSpeed(Math.min(train.tcActionVelocity,obstacleLimit.speed));speed=train.currentSpeed();
        }else if(train.tcActionVelocity>=0&&!controlledStop){
            speed=train.currentSpeed();
        }else if(index==activeLeaderIndex(train)&&train.tcFreeRolling&&!controlledStop&&!train.tcRollingUpdated(currentTick)){
            double next=rollingSpeed(train,now);
            if(Double.isFinite(train.tcEnergy))train.tcEnergy=Math.abs(next)>trainSpeedLimit?Math.abs(next):Double.NaN;
            if(next<-.000001){
                train.reversed=!train.reversed;train.reverseRememberedDirection();train.reverseMileageDirection();
                train.clearMemberTargets();host.refreshMemberIndexes(train);direction.multiply(-1);
            }
            speed=train.updateTcRollingSpeed(currentTick,now,Math.min(Math.abs(next),obstacleLimit.speed));
        } else if(train.tcFreeRolling&&!controlledStop){
            speed=train.currentSpeed();
        } else if (speedController && train.driveControlEnabled) {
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
            Vector velocity = direction.lengthSquared() < 0.0001 || speed <= 0.001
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
        if(train.tcActionVelocity>=0||train.tcFreeRolling)elapsedTicks=1; // TC velocity and launch curves are per server tick.
        double plannedDistance = speed * elapsedTicks;
        double automaticDistance=plugin.automation()==null?plannedDistance:plugin.automation().movementLimit(train,plannedDistance);
        double scale=plugin.getConfig().getDouble("infrastructure.blocks-per-meter",1);
        var bound=chunksReady?MotionAdvance.bound(plannedDistance,automaticDistance,train.activeAtp.remainingMeters(),scale,false):new MotionAdvance.Bound(0,"CHUNKS_LOADING");
        var pathForFrame=trackPath;
        var frame=MotionAdvance.advance(train,trackPath,speed,elapsedTicks,bound,()->switchManager.prepareTrain(train,pathForFrame,leaderLocation,bound.distance()));
        speed=frame.speed();double movedThisFrame=frame.moved();
        if (movedThisFrame>0) {
            if (plugin.automation()!=null) plugin.automation().moved(train,movedThisFrame);
            infrastructureManager.observeTrainMovement(
                    train, trackPath.lastMoveProbes(), trackPath.lastMoveDistance());
        } else {
            infrastructureManager.observeTrainMovement(
                    train, trackPath.probeAhead(0.0, train.reversed), 0.0);
        }
        if (plugin.telemetrySink()!=null && train.protectionMode == ProtectionMode.ACTIVE) {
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
        if (plugin.telemetrySink()!=null && plugin.getConfig().getBoolean("settings.stcs-telemetry-enabled", true)) {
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
