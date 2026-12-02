package net.skyworld.skytrain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class SkyTrainPlugin extends JavaPlugin {
    /** Thread-safe immutable member pose from the same frame used by the client display synchronizer. */
    public java.util.Optional<MemberVisualPose> visualMemberPose(java.util.UUID memberId) {
        TrainDisplaySync sync = displaySync;
        return sync == null ? java.util.Optional.empty() : sync.visualPose(memberId);
    }
    private TrainManager manager;
    private final LedgerResetChallenge ledgerResetChallenge = new LedgerResetChallenge();
    private SwitchManager switchManager;
    double maneuverClearanceBlocks(){return switchManager==null?7.5:switchManager.maneuverClearanceBlocks();}
    private LineInfrastructureManager infrastructureManager;
    private StationManager stationManager;
    private CabUiManager cabUiManager;
    private UiMessages uiMessages;
    private TelemetrySink telemetrySink;
    private AutomationController automation;
    private GameplayRuntime gameplay;
    boolean gameplayOwns(Train train) { return gameplay!=null&&gameplay.controls(train); }
    boolean gameplayMode() { return gameplay!=null&&gameplay.activeProvider(); }
    boolean gameplayPermitsPush(Train train){return gameplay==null||gameplay.permitsPush(train);}
    String gameplayLanguage(java.util.UUID player){return uiMessages==null?"zh":uiMessages.sharedLanguage(player);}
    void gameplayProperty(String name,String key,String value) { manager.setProperty(name,key,value); }
    AutomationController automation() { return automation; }
    boolean registerAutomation(Train train,Runnable claim) { return manager!=null && !gameplayOwns(train) && manager.registerAutomation(train,claim); }
    Train createGameplayTrain(String name,List<org.bukkit.entity.Minecart> carts){return manager.createTrain(name,carts);}
    void destroyGameplayTrain(String name){manager.removeTrain(name);}
    void saveAutomationState(){if(manager!=null)manager.saveAutomationState();}
    void prepareRestartChunks(Train train){if(manager!=null)manager.prepareRestartChunks(train);}
    java.util.Collection<DriverDeskSnapshot> manualDesks() { return manager == null ? List.of() : manager.driverDesks(); }
    private TrainDisplaySync displaySync;
    private volatile VehicleProfile vehicleProfile;
    private volatile boolean railInfrastructureReady;
    private volatile Map<String, MaSoundSettings.Tone> maSounds = Map.of();
    private record SoundChannel(java.util.UUID driver, String kind) {
        boolean speedWarning() { return kind.equals("SPEED"); }
    }
    private final java.util.concurrent.ConcurrentMap<SoundChannel, java.util.UUID> maSoundTokens = new java.util.concurrent.ConcurrentHashMap<>();

    /** Called asynchronously by STCS; all player access for playback runs on the owning entity scheduler. */
    public void playMaNotice(java.util.UUID driver, java.util.UUID lease, String cue) {
        Player player = getServer().getPlayer(driver);
        if (player == null) return;
        java.util.UUID token = java.util.UUID.randomUUID();
        var channel = soundChannel(driver, cue);
        if (channel.speedWarning()) {
            if (maSoundTokens.putIfAbsent(channel, token) != null) return;
            startSpeedWarning(player, lease, channel, token);
            return;
        } else maSoundTokens.put(channel, token);
        var scheduled = player.getScheduler().run(this, task -> {
            if (!validMaListener(player, lease, token, cue)) { maSoundTokens.remove(channel, token); return; }
            var cues = java.util.Set.of(cue.split("\\+"));
            var settings = maSounds;
            var tones = cues.stream().map(settings::get).filter(java.util.Objects::nonNull)
                    .filter(MaSoundSettings.Tone::enabled).toList();
            var pending = new java.util.concurrent.atomic.AtomicInteger(1);
            Runnable finished = () -> { if (pending.decrementAndGet() == 0) maSoundTokens.remove(channel, token); };
            for (var tone : tones) {
                player.playSound(player, tone.sound(), tone.category(), tone.volume(), tone.pitchAt(0));
                for (int i = 1; i < tone.notes(); i++) {
                    float pitch = tone.pitchAt(i);
                    pending.incrementAndGet();
                    var note = player.getScheduler().runDelayed(this, second -> {
                        try {
                            if (validMaListener(player, lease, token, cue))
                                player.playSound(player, tone.sound(), tone.category(), tone.volume(), pitch);
                            else maSoundTokens.remove(channel, token);
                        } finally { finished.run(); }
                    }, finished, tone.interval() * i);
                    if (note == null) finished.run();
                }
            }
            finished.run();
        }, () -> maSoundTokens.remove(channel, token));
        if (scheduled == null) maSoundTokens.remove(channel, token);
    }
    private boolean validMaListener(Player player, java.util.UUID lease, java.util.UUID token, String cue) {
        boolean speedWarning = isSpeedWarning(cue);
        return player.isOnline() && token.equals(maSoundTokens.get(soundChannel(player.getUniqueId(), cue))) && driverDesks().stream()
                .anyMatch(d -> d.driverId().equals(player.getUniqueId()) && d.leaseId().equals(lease)
                        && (cue.equals("RELEASED") || !java.util.Set.of("ISOLATED", "RECOVERING").contains(d.atpMode()))
                        && (!speedWarning || AtpDriverFeedback.speedWarningChannel(d.atpMode())));
    }

    private static boolean isSpeedWarning(String cue) {
        return cue.equals("NEAR_LIMIT") || cue.equals("OVERSPEED");
    }

    private static SoundChannel soundChannel(java.util.UUID driver, String cue) {
        return new SoundChannel(driver, AtpDriverFeedback.soundChannel(cue));
    }

    void announceAtpTrip(java.util.UUID driver, java.util.UUID lease) {
        if(gameplayMode())return;
        Player player = getServer().getPlayer(driver);
        if (player == null) return;
        player.getScheduler().run(this, task -> {
            if (gameplayMode() || !player.isOnline() || driverDesks().stream().noneMatch(d -> d.driverId().equals(driver)
                    && d.leaseId().equals(lease) && d.atpMode().equals("ACTIVE"))) return;
            send(player, "&c" + uiMessages.text(player, "protection.tripNotice"));
            playMaNotice(driver, lease, "ATP_EMERGENCY");
        }, () -> {});
    }

    private void startSpeedWarning(Player player, java.util.UUID lease, SoundChannel channel, java.util.UUID token) {
        var notice = new ShadowSpeedNotice();
        var playback = new SpeedWarningPlayback();
        MaSoundSettings.Tone[] playing = {null};
        Runnable retired = () -> maSoundTokens.remove(channel, token);
        var scheduled = player.getScheduler().runAtFixedRate(this, task -> {
            if (!validMaListener(player, lease, token, "NEAR_LIMIT")) {
                stopWarningSound(player, playing[0]);
                task.cancel();
                retired.run();
                return;
            }
            String active = speedWarningCue(player, lease, notice);
            if (active == null) {
                stopWarningSound(player, playing[0]);
                task.cancel();
                retired.run();
                return;
            }
            var tone = maSounds.get(active);
            var audible = tone != null && tone.enabled() ? tone : null;
            if (playing[0] != audible) stopWarningSound(player, playing[0]);
            playing[0] = audible;
            Float pitch = playback.tick(active, tone);
            if (pitch != null) player.playSound(player, tone.sound(), tone.category(), tone.volume(), pitch);
        }, retired, 1, 1);
        if (scheduled == null) retired.run();
    }

    private void stopWarningSound(Player player, MaSoundSettings.Tone tone) {
        if (tone != null && player.isOnline()) player.stopSound(tone.sound(), tone.category());
    }

    private String speedWarningCue(Player player, java.util.UUID lease, ShadowSpeedNotice notice) {
        var desk = driverDesks().stream().filter(d -> d.driverId().equals(player.getUniqueId())
                && d.leaseId().equals(lease)).findFirst().orElse(null);
        Train train = desk == null ? null : manager.train(desk.trainId());
        var sink = telemetrySink;
        if (train == null || !manager.isDriver(player, train)) return null;
        double scale = getConfig().getDouble("infrastructure.blocks-per-meter", 1);
        double speed = Math.max(train.currentSpeed(), train.maxMemberSpeed()) * 20 / scale;
        if (train.protectionMode == ProtectionMode.ACTIVE && !train.properties().conductionMode.automatic())
            return notice.update(lease, train.activeAtpLimitMps, speed, shadowSpeedNoticeSettings);
        if (train.protectionMode != ProtectionMode.SHADOW || sink == null) return null;
        var input = sink.shadowCurveInput(train.id(), lease, System.currentTimeMillis(), train.reversed, train.reverser.name());
        var curve = ShadowCurve.calculate(shadowCurveSettings, input, speed, trainSpeedLimit(train) * 20 / scale,
                vehicleProfile.brakeAcceleration(7) * 400 / scale);
        return notice.update(lease, curve.permittedMps(), speed, shadowSpeedNoticeSettings);
    }

    public boolean isRailInfrastructureReady() { return railInfrastructureReady; }

    /** Admin bridge. Must be invoked on the player's owning region, not a global task. */
    public Map<String, String> changeProtectionMode(Player player, String action, boolean enabled) {
        if (!player.hasPermission("stcs.admin")) throw new IllegalArgumentException("protection.permission");
        if (!railInfrastructureReady || !(player.getVehicle() instanceof org.bukkit.entity.Minecart cart))
            throw new IllegalArgumentException("protection.select");
        Train train = manager.trainForCart(cart);
        if (train == null) throw new IllegalArgumentException("protection.select");
        if (train.properties().conductionMode.automatic() && !"status".equals(action))
            throw new IllegalArgumentException("protection.automatic");
        synchronized (train) {
            if (!"status".equals(action)) {
                long now = System.currentTimeMillis();
                boolean membersKnown = !train.members().isEmpty() && train.members().stream().allMatch(id -> {
                    MemberSnapshot snapshot = train.snapshot(id);
                    return snapshot != null && now >= snapshot.timeMillis && now - snapshot.timeMillis <= 1000
                            && snapshot.velocity.lengthSquared() <= .000001;
                });
                boolean stopped = membersKnown && train.currentSpeed() <= .001 && train.maxMemberSpeed() <= .001;
                ProtectionMode previous = train.protectionMode;
                ProtectionMode next = previous.change(action, enabled, stopped);
                if (next != previous) {
                    train.protectionMode = next;
                    train.operatingMode = OperatingMode.SB;
                    train.activeAtp.clear();
                    train.activeAtpLimitMps = null;
                    train.activeAtpBrakeLevel = 0;
                    train.moving = false;
                    train.powerNotch = 0;
                    train.brakeNotch = 7;
                    train.emergencyBrake = next != ProtectionMode.ACTIVE;
                    train.manualTakeover = true;
                    train.manualReleaseConfirmed = false;
                    manager.save();
                    if (telemetrySink != null) telemetrySink.protectionEvent(train, player.getUniqueId(), player.getName(), previous.name(), next.name());
                    getLogger().warning("Protection mode: " + player.getUniqueId() + " train=" + train.id() + " " + previous + " -> " + next);
                }
            }
            return Map.of("train", train.name(), "trainId", train.id().toString(), "mode", train.protectionMode.name(),
                    "controlChannel", Boolean.toString(train.protectionMode.controlChannel()),
                    "supervisionAvailable", "false", "maAvailable", "false");
        }
    }

    /** Player-region bridge for the manual-train Trip acknowledgement command. */
    public String acknowledgeTrainTrip(Player player) {
        if (!(player.getVehicle() instanceof org.bukkit.entity.Minecart cart)) return "NOT_ON_TRAIN";
        Train train = manager.trainForCart(cart);
        if (train == null || train.properties().conductionMode.automatic()) return "MANUAL_ONLY";
        if (!manager.isDriver(player, train)) return "NOT_DRIVER";
        synchronized (train) {
            if (train.tims.view(System.currentTimeMillis()).brakeHeld()) return "TIMS_HOLD";
            if (train.operatingMode != OperatingMode.TR) return "NO_TRIP";
            if (train.currentSpeed() > .001 || train.maxMemberSpeed() > .001) return "STOP_FIRST";
            train.operatingMode = train.operatingMode.acknowledge(true);
            manager.save();
            return "ACKNOWLEDGED_PT";
        }
    }

    /** Withdraw onboard permission before STCS releases any forward reservation. */
    public String releaseOperationalAuthority(Player player) {
        return beginOperationalAuthorityRelease(player).get("status");
    }

    /** Player-region first phase. No stale control snapshot may reinstall a grant while release is in flight. */
    public Map<String, String> beginOperationalAuthorityRelease(Player player) {
        if (!(player.getVehicle() instanceof org.bukkit.entity.Minecart cart)) return Map.of("status", "NOT_ON_TRAIN");
        Train train = manager.trainForCart(cart);
        if (train == null || train.properties().conductionMode.automatic()) return Map.of("status", "MANUAL_ONLY");
        if (!manager.isDriver(player, train)) return Map.of("status", "NOT_DRIVER");
        var desk = manager.driverDesks().stream().filter(d -> d.trainId().equals(train.id())
                && d.driverId().equals(player.getUniqueId())).findFirst().orElse(null);
        if (desk == null) return Map.of("status", "NOT_DRIVER");
        synchronized (train) {
            if (train.currentSpeed() > .001 || train.maxMemberSpeed() > .001) return Map.of("status", "STOP_FIRST");
            if (train.tims.view(System.currentTimeMillis()).brakeHeld()) return Map.of("status", "TIMS_HOLD");
            if (train.operatingMode == OperatingMode.TR) return Map.of("status", "ACK_TRIP_FIRST");
            if (train.dispatcherBrake.held() && !train.dispatcherBrake.trip()) return Map.of("status", "DISPATCHER_BUSY");
            train.dispatcherBrake.clear();
            UUID token = train.activeAtp.beginRelease();
            train.operatingMode = OperatingMode.SB;
            train.activeAtpLimitMps = null;
            train.activeAtpBrakeLevel = 0;
            train.activeAtpReason = "RELEASE_PENDING";
            train.powerNotch = 0;
            train.brakeNotch = 7;
            train.moving = false;
            manager.save();
            return Map.of("status", "RELEASE_PENDING", "trainId", train.id().toString(),
                    "leaseId", desk.leaseId().toString(), "token", token.toString());
        }
    }

    /** Second phase, after STCS command completion. A late completion cannot finish a newer release. */
    public boolean completeOperationalAuthorityRelease(UUID trainId, UUID token, boolean released) {
        Train train = manager.train(trainId);
        if (train == null) return false;
        synchronized (train) {
            if (!train.activeAtp.completeRelease(token, released)) return false;
            // A trip or integrity fault may have occurred while the async command was running.
            if (train.operatingMode == OperatingMode.SB) {
                train.activeAtpLimitMps = null;
                train.activeAtpBrakeLevel = 0;
                train.activeAtpReason = "RELEASED";
            }
            return true;
        }
    }

    /** Player-region guard for STCS manual-train commands, including shadow requests. */
    public String manualDrivingEligibility(Player player) {
        if (!(player.getVehicle() instanceof org.bukkit.entity.Minecart cart)) return "NOT_ON_TRAIN";
        Train train = manager.trainForCart(cart);
        if (train == null || train.properties().conductionMode.automatic()) return "MANUAL_ONLY";
        if (!manager.isDriver(player, train)) return "NOT_DRIVER";
        return train.activeAtp.releasePending() ? "RELEASE_PENDING" : "ELIGIBLE";
    }
    private volatile double serverSpeedLimit;

    /** Shared rail-control UI follows the same per-player preference as /st lang. */
    public String commandUiLanguage(CommandSender sender) {
        return uiMessages == null ? "zh" : uiMessages.language(sender).code;
    }

    public String stcsText(CommandSender sender, String key) {
        return uiMessages.text(sender, key);
    }

    VehicleProfile vehicleProfile() { return vehicleProfile; }
    private volatile ShadowCurve.Settings shadowCurveSettings;
    private volatile ShadowSpeedNotice.Settings shadowSpeedNoticeSettings;
    private volatile ActiveAtpState.Settings activeAtpSettings;
    private volatile DriverGuideLexicon driverGuideLexicon;
    DriverGuideLexicon driverGuideLexicon() { return driverGuideLexicon; }
    ShadowSpeedNotice.Settings shadowSpeedNoticeSettings() { return shadowSpeedNoticeSettings; }
    ShadowCurve.Settings shadowCurveSettings() { return shadowCurveSettings; }
    ActiveAtpState.Settings activeAtpSettings() { return activeAtpSettings; }
    double serverSpeedLimit() { return serverSpeedLimit; }
    double trainSpeedLimit(Train train) {
        return vehicleProfile.speedLimit(serverSpeedLimit, train.maxSpeed);
    }

    Runnable resetCabForReload() {
        return cabUiManager == null ? () -> {} : cabUiManager.resetForReload();
    }

    void reloadVehicleConfiguration() {
        try {
            var config = VehicleProfiles.read(new java.io.File(getDataFolder(), "config.yml"));
            var candidate = VehicleProfiles.load(new java.io.File(getDataFolder(), "vehicles"),
                    config.getString("settings.default-vehicle-profile"));
            double limit = VehicleProfile.number(config, "settings.server-speed-limit-kmh", 3.6, 576) / 72;
            var curveSettings = ShadowCurveSettings.load(config);
            var noticeSettings = ShadowSpeedNotice.Settings.load(config);
            var activeSettings = ActiveAtpSettings.load(config, candidate,
                    config.getDouble("infrastructure.blocks-per-meter", 1));
            var guideLexicon = DriverGuideLexicon.load(this);
            reloadConfig();
            maSounds = MaSoundSettings.load(getConfig(), message -> getLogger().warning(message));
            maSoundTokens.clear();
            vehicleProfile = candidate;
            shadowCurveSettings = curveSettings;
            shadowSpeedNoticeSettings = noticeSettings;
            activeAtpSettings = activeSettings;
            driverGuideLexicon = guideLexicon;
            serverSpeedLimit = limit;
            getLogger().info("Vehicle profile: " + candidate.id() + ", fixed mass " + candidate.mass()
                    + " t, effective cap " + Math.min(candidate.maxSpeed(), limit) * 72
                    + " km/h. Minecraft consist length does not affect performance.");
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IllegalArgumentException("Cannot load vehicle configuration: " + ex.getMessage(), ex);
        }
    }

    TrainDisplaySync displaySync() { return displaySync; }

    TelemetrySink telemetrySink() { return telemetrySink; }

    java.util.Collection<Train> observedTrains() { return manager == null ? List.of() : manager.trains(); }

    java.util.Collection<DriverDeskSnapshot> driverDesks() {
        var desks = new java.util.ArrayList<DriverDeskSnapshot>(manualDesks());
        if (automation != null) desks.addAll(automation.desks());
        return List.copyOf(desks);
    }

    public java.util.concurrent.CompletionStage<String> changeSwitchById(String id, String expected, String target) {
        return java.util.concurrent.CompletableFuture.completedFuture("REJECTED_POSITION_REQUIRED");
    }
    public java.util.concurrent.CompletionStage<String> changeSwitchById(String id, String expected, String target,
            String world,int x,int y,int z,java.util.function.BooleanSupplier guard,java.util.function.Consumer<String> progress) {
        return switchManager.changeById(java.util.UUID.fromString(id), SwitchState.parse(expected,null), SwitchState.parse(target,null),
                new SwitchBlockPosition(world,x,y,z),guard,progress);
    }

    /** Read-only switch geometry API for signalling and graph plugins. */
    public Map<String, String> querySwitchGeometry(String worldName, int x, int y, int z) {
        if (switchManager == null || worldName == null) {
            return Map.of();
        }
        SkyTrainSwitch railwaySwitch = switchManager.switchAt(worldName, x, y, z);
        if (railwaySwitch == null) {
            return Map.of();
        }
        return switchGeometry(railwaySwitch);
    }

    /** Immutable snapshot of all registered switches for infrastructure graph rebuilds. */
    public List<Map<String, String>> listSwitchGeometries() {
        if (!railInfrastructureReady) throw new IllegalStateException("Rail infrastructure is still loading");
        if (switchManager == null) {
            return List.of();
        }
        List<Map<String, String>> result = new ArrayList<>();
        for (SkyTrainSwitch railwaySwitch : switchManager.switchesSnapshot()) {
            result.add(switchGeometry(railwaySwitch));
        }
        return List.copyOf(result);
    }

    /** Toggles the nearest registered switch. Used by STCS/admin bridge commands. */
    public Map<String, String> changeNearestSwitch(String worldName, double x, double y, double z, double radius) {
        if (switchManager == null || worldName == null) {
            return Map.of();
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return Map.of();
        }
        SkyTrainSwitch railwaySwitch = switchManager.nearest(new Location(world, x, y, z), radius);
        if (railwaySwitch == null) {
            return Map.of();
        }
        switchManager.toggleCommandedState(railwaySwitch);
        return switchGeometry(railwaySwitch);
    }

    /** Immutable station snapshots used by STCS without sharing train internals. */
    public List<Map<String, String>> listStationMarkers() {
        if (!railInfrastructureReady) throw new IllegalStateException("Rail infrastructure is still loading");
        return stationManager == null ? List.of() : stationManager.snapshots();
    }

    private static Map<String, String> switchGeometry(SkyTrainSwitch railwaySwitch) {
        SwitchState physical = railwaySwitch.physicalState();
        return Map.ofEntries(
                Map.entry("id", railwaySwitch.id.toString()),
                Map.entry("world", railwaySwitch.pivot.worldName()),
                Map.entry("x", Integer.toString(railwaySwitch.pivot.x())),
                Map.entry("y", Integer.toString(railwaySwitch.pivot.y())),
                Map.entry("z", Integer.toString(railwaySwitch.pivot.z())),
                Map.entry("common", railwaySwitch.commonFace.name()),
                Map.entry("straight", railwaySwitch.straightFace.name()),
                Map.entry("diverging", railwaySwitch.divergingFace.name()),
                Map.entry("localName", railwaySwitch.localName),
                Map.entry("commandedState", railwaySwitch.commandedState().name()),
                Map.entry("physicalState", physical == null ? "UNKNOWN" : physical.name()),
                Map.entry("actuatorStatus", railwaySwitch.actuatorStatus()));
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if ("&6[SkyTrain]&r ".equals(getConfig().getString("messages.prefix"))) {
            getConfig().set("messages.prefix", "&7[SkyTrain]&r "); saveConfig();
        }
        try {
            for (String id : VehicleProfiles.BUNDLED) {
                String resource = "vehicles/" + id + ".yml";
                if (!new java.io.File(getDataFolder(), resource).exists()) saveResource(resource, false);
            }
            VehicleProfiles.migrate(new java.io.File(getDataFolder(), "config.yml"),
                    new java.io.File(getDataFolder(), "vehicles"));
            reloadVehicleConfiguration();
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException | IllegalArgumentException ex) {
            getLogger().log(java.util.logging.Level.SEVERE, "Vehicle configuration rejected; plugin will not start.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getConfig().options().copyDefaults(true);
        telemetrySink = TelemetrySink.create(this);
        try {
            displaySync = new TrainDisplaySync(this);
        } catch (RuntimeException | LinkageError ex) {
            getLogger().log(java.util.logging.Level.WARNING,
                    "Train display adapter unavailable; retaining vanilla network synchronization.", ex);
        }

        uiMessages = new UiMessages(this);
        uiMessages.load();
        switchManager = new SwitchManager(this);
        infrastructureManager = new LineInfrastructureManager(this);
        stationManager = new StationManager(this);
        manager = new TrainManager(this, switchManager, infrastructureManager, stationManager);
        if (getServer().getPluginManager().isPluginEnabled("SkyworldTrainAPI")) automation = new TrainAutomation(this);
        gameplay = new GameplayRuntime(this, automation);
        automation = gameplay;
        getServer().getServicesManager().register(net.skyworld.skytrain.api.GameplayEngine.class,
                gameplay, this, org.bukkit.plugin.ServicePriority.Normal);
        cabUiManager = new CabUiManager(this, manager, infrastructureManager, uiMessages);

        getServer().getPluginManager().registerEvents(
                new TrainListener(manager, switchManager, infrastructureManager, stationManager, uiMessages), this);
        getServer().getPluginManager().registerEvents(cabUiManager, this);

        SkyTrainCommand skyTrainCommand = new SkyTrainCommand(
                this, manager, switchManager, infrastructureManager, stationManager, cabUiManager, uiMessages);
        PluginCommand command = getCommand("st");
        if (command != null) {
            command.setExecutor(skyTrainCommand);
            command.setTabCompleter(skyTrainCommand);
        }
        for (String shortcut : List.of("p1", "p2", "p3", "p4", "n",
                "b1", "b2", "b3", "b4", "b5", "b6", "b7", "eb")) {
            PluginCommand shortcutCommand = getCommand(shortcut);
            if (shortcutCommand != null) {
                shortcutCommand.setExecutor(skyTrainCommand);
            }
        }

        loadTrainDataAsync();
        getLogger().info("SkyTrainFolia bootstrap complete. Train data is loading asynchronously.");
    }

    @Override
    public void onDisable() {
        if (automation != null) automation.close();
        railInfrastructureReady = false;
        ledgerResetChallenge.clear();
        if (displaySync != null) displaySync.close();
        if (cabUiManager != null) {
            cabUiManager.shutdown();
        }
        if (manager != null) {
            manager.shutdown();
            manager.save();
        }
        if (telemetrySink != null) telemetrySink.close();
        if (switchManager != null) {
            switchManager.shutdown();
            switchManager.save();
        }
        if (infrastructureManager != null) {
            infrastructureManager.shutdown();
            infrastructureManager.save();
        }
        if (stationManager != null) {
            stationManager.shutdown();
        }
        if (uiMessages != null) {
            uiMessages.save();
        }
    }


    void announceAutomaticTargetSpeed(Train train, double targetSpeed) {
        if (cabUiManager != null) cabUiManager.announceAutomaticTargetSpeed(train, targetSpeed);
    }

    void announceIntegrityHold(Train train, String reason) {
        getLogger().warning("TIMS_HOLD train=" + train.name() + " reason=" + reason);
        if (cabUiManager != null) cabUiManager.announceIntegrityHold(train, reason);
    }


    void send(CommandSender sender, String message) {
        if(gameplayMode())message=message.replace("/st ","/train ");
        sender.sendMessage(prefix() + color(message));
    }

    static String ledgerResetOperatorKey(CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId().toString() : "console";
    }

    String issueShadowLedgerResetChallenge(CommandSender sender, boolean emptyList) {
        return ledgerResetChallenge.issue(ledgerResetOperatorKey(sender),
                isRailInfrastructureReady() && manager != null && manager.trainCount() == 0 && emptyList);
    }

    void revokeShadowLedgerResetChallenge(CommandSender sender) {
        ledgerResetChallenge.issue(ledgerResetOperatorKey(sender), false);
    }

    /** Called by STCS after its own administrator and live-roster checks. Consumes the code on any attempt. */
    public boolean consumeShadowLedgerResetChallenge(String operator, String code) {
        return ledgerResetChallenge.consume(operator, code,
                isEnabled() && isRailInfrastructureReady() && manager != null && manager.trainCount() == 0);
    }

    String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    private String prefix() {
        return color(getConfig().getString("messages.prefix", "&7[SkyTrain]&r "));
    }


    private void loadTrainDataAsync() {
        long startedAt = System.currentTimeMillis();
        Bukkit.getAsyncScheduler().runNow(this, task -> {
            try {
                manager.load();
                switchManager.load();
                infrastructureManager.load();
                stationManager.load();
                railInfrastructureReady = true;
            } catch (RuntimeException ex) {
                getLogger().log(java.util.logging.Level.SEVERE, "Failed to load SkyTrainFolia data", ex);
            }

            long elapsed = System.currentTimeMillis() - startedAt;
            Bukkit.getGlobalRegionScheduler().run(this, finishTask -> {
                if (!isEnabled()) {
                    return;
                }
                manager.startAutosave();
                switchManager.start();
                infrastructureManager.start();
                stationManager.start();
                cabUiManager.start();
                getLogger().info("SkyTrainFolia enabled with " + manager.trainCount()
                        + " saved train(s) and " + switchManager.switchCount()
                        + " switch(es), " + infrastructureManager.markerCount()
                        + " infrastructure marker(s). Data load took " + elapsed + "ms.");
            });
        });
    }

    UiLanguage uiLanguage(Player player) {
        return uiMessages == null ? UiLanguage.ZH : uiMessages.language(player);
    }
}
