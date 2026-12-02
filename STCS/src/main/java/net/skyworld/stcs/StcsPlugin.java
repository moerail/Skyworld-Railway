package net.skyworld.stcs;
import net.skyworld.suite.SuiteCommandUi;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;

import com.google.gson.Gson;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class StcsPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {
    private RailGraphManager manager;
    private TrainPositionRegistry trainPositions;
    private StaIntegration sta;
    private OccupancyMonitor occupancy;
    private volatile ShadowRuntime shadow;
    private final AtomicBoolean ledgerResetQueued = new AtomicBoolean();
    private final CopyOnWriteArrayList<Runnable> pccUpdateListeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean pccUpdateQueued = new AtomicBoolean();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if ("&6[STCS]&r ".equals(getConfig().getString("messages.prefix"))) {
            getConfig().set("messages.prefix", "&e[STCS]&r "); saveConfig();
        }
        getConfig().options().copyDefaults(true);
        getConfig().set("scan.only-loaded-chunks",true);
        saveConfig();
        trainPositions = new TrainPositionRegistry(
                getConfig().getLong("telemetry.stale-after-seconds", 15L) * 1_000L,
                getConfig().getLong("telemetry.expire-after-seconds", 60L) * 1_000L);
        manager = new RailGraphManager(this);
        manager.load();
        sta = StaIntegration.create(this, manager);
        occupancy = OccupancyMonitor.create(this, manager);
        if (getConfig().getBoolean("ma.enabled", true)) try {
            shadow = new ShadowRuntime(this, manager);
            new AutomaticAuthorityBridge(this,shadow);
        } catch (Exception | LinkageError ex) {
            getLogger().log(Level.SEVERE, "Shadow MA unavailable; no ATP action", ex);
        }

        getServer().getPluginManager().registerEvents(new StcsSignListener(this, manager), this);
        PluginCommand command = getCommand("stcs");
        if (command != null) {
            command.setExecutor(this);
            command.setTabCompleter(this);
        }
        Bukkit.getGlobalRegionScheduler().run(this, task -> {
            if (isEnabled()) {
                manager.start();
                getLogger().info("STCS enabled with " + manager.markerCount() + " marker(s).");
            }
        });
    }

    @Override
    public void onDisable() {
        if (shadow != null) shadow.close();
        if (occupancy != null) occupancy.close();
        if (sta != null) sta.close();
        if (manager != null) {
            manager.shutdown();
        }
        if (trainPositions != null) {
            trainPositions.clear();
        }
        pccUpdateListeners.clear();
    }

    /**
     * Read-only integration point used by SkyTrain without a hard plugin dependency.
     * Next-switch fields include nextSwitchState (STRAIGHT/DIVERGING/PENDING/UNKNOWN)
     * and nextSwitchDirection (STRAIGHT/LEFT/RIGHT/UNKNOWN), relative to the approach.
     * These are display observations, not proof of a movement authority.
     */
    public Map<String, Object> queryTrack(String world, int railX, int railY, int railZ,
            double directionX, double directionY, double directionZ) {
        return manager == null ? Map.of()
                : manager.query(world, railX, railY, railZ, directionX, directionY, directionZ);
    }

    /** Stable integration API used by STF and SkyPCC. */
    public int getPccApiVersion() {
        return 1;
    }

    /** Receives a measured train position. The registry is thread-safe for Folia region callers. */
    public void reportTrainPosition(Map<?, ?> position) {
        if (sta != null && sta.ownsTelemetry()) return;
        if (manager != null && trainPositions != null) {
            if (trainPositions.report(position, manager.revision(), System.currentTimeMillis())) {
                notifyPccUpdate();
            }
        }
    }

    public void removeTrainPosition(String trainId) {
        if (sta != null && sta.ownsTelemetry()) return;
        if (trainPositions != null) {
            if (trainPositions.remove(trainId)) {
                notifyPccUpdate();
            }
        }
    }

    /**
     * Registers a lightweight update signal. Callbacks run asynchronously and must return quickly.
     */
    public AutoCloseable subscribePccUpdates(Runnable listener) {
        if (listener == null) {
            throw new IllegalArgumentException("listener cannot be null");
        }
        pccUpdateListeners.add(listener);
        return () -> pccUpdateListeners.remove(listener);
    }

    void notifyPccUpdate() {
        if (!isEnabled() || pccUpdateListeners.isEmpty()
                || !pccUpdateQueued.compareAndSet(false, true)) {
            return;
        }
        try {
            Bukkit.getAsyncScheduler().runDelayed(this, task -> {
                pccUpdateQueued.set(false);
                for (Runnable listener : pccUpdateListeners) {
                    try {
                        listener.run();
                    } catch (RuntimeException ex) {
                        getLogger().log(Level.WARNING, "A PCC update listener failed.", ex);
                    }
                }
            }, 50L, TimeUnit.MILLISECONDS);
        } catch (RuntimeException ex) {
            pccUpdateQueued.set(false);
            if (isEnabled()) {
                throw ex;
            }
        }
    }

    public List<Map<String, Object>> listTrainPositions() {
        if (sta != null && sta.ownsTelemetry()) return sta.legacyPositions();
        if (manager == null || trainPositions == null) {
            return List.of();
        }
        return trainPositions.positions(manager.revision(), System.currentTimeMillis());
    }

    public String getPccSnapshotJson() {
        if (sta != null && sta.ownsTelemetry()) return new Gson().toJson(Map.of(
                "schemaVersion", 1, "serverTimeMillis", System.currentTimeMillis(),
                "graphRevision", manager.revision(), "trains", sta.legacyPositions()));
        Map<String, Object> snapshot = manager == null || trainPositions == null
                ? Map.of("schemaVersion", 1, "serverTimeMillis", System.currentTimeMillis(),
                        "graphRevision", 0, "trains", List.of())
                : trainPositions.snapshot(manager.revision(), System.currentTimeMillis());
        return new Gson().toJson(snapshot);
    }

    public String getRailGraphJson() {
        return manager == null ? "{}" : manager.graphJson();
    }

    /** Diagnostic only; consumers MUST NOT infer clearance or MA from this snapshot. */
    public String getOccupancySnapshotJson() {
        return new Gson().toJson(occupancy == null ? Map.of("state", "UNAVAILABLE") : occupancy.status());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (SuiteCommandUi.handle(this, sender, "stcs", args)) return true;
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "automatic" -> {
                if(!hasAdminPermission(sender)){send(sender,"&c需要 stcs.admin 权限");return true;}
                if(shadow==null){send(sender,"&cUNAVAILABLE");return true;}
                if(args.length>2){send(sender,"&e/stcs automatic [列车名或UUID]");return true;}
                for(var line:shadow.automaticDiagnostics(args.length==2?args[1]:""))send(sender,"&e"+line);return true;
            }
            case "competition" -> {
                if(!hasAdminPermission(sender)){send(sender,"&c需要 stcs.admin 权限");return true;}
                if(shadow==null){send(sender,"&cUNAVAILABLE");return true;}
                if(args.length==3&&args[1].equalsIgnoreCase("cancel")){
                    try{send(sender,"&e"+shadow.cancelCompetition(java.util.UUID.fromString(args[2])));}catch(IllegalArgumentException ex){send(sender,"&c无效竞争组UUID");}return true;
                }
                if(shadow.competitionSnapshot().groups().isEmpty())send(sender,"&7当前无竞争组；可用 /stcs automatic <列车> 查路径、EoA、道岔锁与车身阻挡");
                for(var g:shadow.competitionSnapshot().groups())send(sender,"&e"+g.id()+" "+g.phase()+" "+g.completed()+"/"+g.total()+" "+g.reason());
                send(sender,"&7/stcs competition cancel <UUID> — 整组及迟到列车停稳且撤回许可后取消，保留占用");return true;
            }
            case "integrity" -> {
                if (!hasAdminPermission(sender)) { send(sender,"&c"+protectionText(sender,"protection.permission"));return true; }
                if (args.length>2) { send(sender,"&e/stcs integrity [train-name|uuid]");return true; }
                send(sender,"&e完整度影子核对 / Integrity: snapshot-derived, NOT clearance / 不释放占用");
                if (shadow==null || shadow.integrityFailure()!=null) { send(sender,"&cUNAVAILABLE");return true; }
                long integrityAge=System.currentTimeMillis()-shadow.snapshot().emittedAtMillis();
                if (integrityAge<0 || integrityAge>1500 || !shadow.snapshot().status().equals("SHADOW"))
                    send(sender,"&cSTALE / SOURCE UNAVAILABLE: historical diagnostic only / 仅历史诊断");
                var rows=shadow.integritySnapshot().stream().filter(v -> args.length==1
                        || v.train().toString().equalsIgnoreCase(args[1]) || v.name().equalsIgnoreCase(args[1])).toList();
                if (rows.isEmpty()) send(sender,"&7No observations / 尚无观测");
                for (var row:rows.stream().limit(10).toList()) {
                    send(sender,"&e"+row.name()+" | "+row.train()+" | "+row.status());
                    send(sender,"&7manifest="+row.manifest()+" assigned="+row.memberResources().size()+"/"+row.expected().size()
                            +" continuityLost="+row.continuityLost());
                    if (args.length==2) {
                        send(sender,"&7INFERRED totals: entered="+row.entered().values().stream().mapToInt(Integer::intValue).sum()
                                +" exited="+row.exited().values().stream().mapToInt(Integer::intValue).sum());
                        row.memberResources().entrySet().stream().limit(32).forEach(e -> send(sender,"&7"+e.getKey()+" -> "+e.getValue()));
                        row.transfers().stream().skip(Math.max(0,row.transfers().size()-8)).forEach(e ->
                                send(sender,"&7INFERRED "+e.member()+" @ "+e.node()+" "+e.entryPort()+">"+e.exitPort()));
                    }
                }
                if (rows.size()>10) send(sender,"&7Showing 10; filter by name/UUID / 请按名称或UUID筛选");
                return true;
            }
            case "ma" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("reset-ledger")) {
                    if (!(sender instanceof org.bukkit.command.ConsoleCommandSender)
                            && !(sender instanceof Player && hasAdminPermission(sender))) {
                        send(sender, "&cAdministrator permission required: stcs.admin");
                        return true;
                    }
                    if (args.length != 4 || !args[2].matches("[0-9]{6}") || !args[3].equals("confirm")) {
                        send(sender, "&c/stcs ma reset-ledger <6-digit-code> confirm: obtain a fresh code from /st list, then physically patrol all track and relevant unloaded chunks. Only the shadow MA ledger is reset.");
                        return true;
                    }
                    if (shadow != null || !getConfig().getBoolean("ma.enabled", true)) {
                        send(sender, "&cRefused: shadow MA is running or disabled by configuration. Use per-train clear for a running service.");
                        return true;
                    }
                    if (!ledgerResetQueued.compareAndSet(false, true)) {
                        send(sender, "&cLedger reset is already running.");
                        return true;
                    }
                    send(sender, "&eChecking saved trains and live telemetry before ledger reset...");
                    String code = args[2];
                    String operator = sender instanceof Player player ? player.getUniqueId().toString() : "console";
                    String actor = sender instanceof Player player
                            ? player.getName() + " (" + player.getUniqueId() + ")" : sender.getName();
                    getServer().getAsyncScheduler().runNow(this, task -> {
                        try {
                            String refusal = ledgerResetRefusal();
                            if (refusal != null) {
                                getLogger().warning("Shadow ledger reset refused: " + refusal);
                                replyOperator(sender, "&cLedger reset refused: " + refusal);
                                return;
                            }
                            if (!consumeLedgerResetChallenge(operator, code)) {
                                replyOperator(sender, "&cCode invalid, expired, already used, or the train list changed. Run /st list again; no ledger was changed.");
                                return;
                            }
                            Path file = getDataFolder().toPath().resolve("shadow-occupancy.json");
                            Path backup = ShadowLedgerReset.reset(file, actor);
                            getLogger().warning("Shadow ledger replaced with empty v2 document; actor=" + actor
                                    + " backup=" + (backup == null ? "NONE_FILE_ABSENT" : backup)
                                    + "; full server restart required. Historical M1 ledger retained.");
                            replyOperator(sender, "&aEmpty shadow ledger written. Backup: "
                                    + (backup == null ? "none (source file absent)" : backup.getFileName())
                                    + ". Fully restart the server; verify STCS startup, /st list and MA status before traffic.");
                        } catch (Exception ex) {
                            getLogger().log(Level.SEVERE, "Shadow ledger reset failed; no MA service was started", ex);
                            replyOperator(sender, "&cLedger reset failed. Check STCS log and original/backup files; MA remains unavailable.");
                        } finally {
                            ledgerResetQueued.set(false);
                        }
                    });
                    return true;
                }
                if (args.length >= 2 && args[1].equalsIgnoreCase("clear")) {
                    if (!(sender instanceof org.bukkit.command.ConsoleCommandSender)) {
                        send(sender, "&cConsole only: stcs ma clear <train-name> confirm. Verify all carts are gone first.");
                        return true;
                    }
                    if (args.length != 4 || !args[3].equals("confirm")) {
                        send(sender, "&cstcs ma clear <train-name> confirm: operator confirms physical track clearance; historical M1 ledger is retained. UUID also accepted.");
                        return true;
                    }
                    java.util.UUID id;
                    try { id = net.skyworld.suite.TrainCommandTargets.resolve(shadow==null?Map.of():shadow.diagnostics().trainNames(),args[2]); }
                    catch (IllegalArgumentException ex) { send(sender, "&c"+ex.getMessage()); return true; }
                    getServer().getAsyncScheduler().runNow(this, task -> {
                        String result = shadow == null ? "UNAVAILABLE" : shadow.clearArchived(id, sender.getName());
                        getLogger().info("Shadow clearance " + id + ": " + result);
                    });
                    return true;
                }
                if (args.length == 2 && args[1].equalsIgnoreCase("status")) {
                    if (!hasAdminPermission(sender)) { send(sender, "&c" + protectionText(sender, "protection.permission")); return true; }
                    sendMaDiagnostics(sender, shadow == null ? null : shadow.diagnostics());
                    return true;
                }
                if (!(sender instanceof Player player) || !sender.hasPermission("stcs.ma")) {
                    send(sender, "&c" + protectionText(sender, "ma.usage")); return true;
                }
                if (args.length != 2 || !List.of("fs", "demand", "sh", "sr", "release", "ack").contains(args[1].toLowerCase(java.util.Locale.ROOT))) {
                    send(sender, "&e" + protectionText(sender, "ma.usage")); return true;
                }
                var driver = player.getUniqueId(); String driverName = player.getName(); String action = args[1].toLowerCase(java.util.Locale.ROOT);
                Map<?, ?> releaseTicket = Map.of();
                if (!action.equals("ack")) {
                    var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
                    if (stf == null || !stf.isEnabled()) { send(player, "&c" + protectionText(player, "ma.NO_STF")); return true; }
                    try {
                        String eligibility = String.valueOf(stf.getClass()
                                .getMethod("manualDrivingEligibility", Player.class).invoke(stf, player));
                        if (!eligibility.equals("ELIGIBLE")
                                && !(action.equals("release") && eligibility.equals("RELEASE_PENDING"))) {
                            send(player, "&c" + protectionText(player, "ma." + eligibility)); return true;
                        }
                    } catch (ReflectiveOperationException ex) {
                        send(player, "&c" + protectionText(player, "ma.manualCheckUnavailable")); return true;
                    }
                }
                if (action.equals("release")) {
                    var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
                    if (stf != null && stf.isEnabled()) try {
                        // Require the paired STF bridge; never silently fall back to an unfenced release.
                        stf.getClass().getMethod("completeOperationalAuthorityRelease", UUID.class, UUID.class, boolean.class);
                        Object ticket = stf.getClass().getMethod("beginOperationalAuthorityRelease", Player.class).invoke(stf, player);
                        if (!(ticket instanceof Map<?, ?> details)) throw new ReflectiveOperationException("Invalid release ticket");
                        String onboard = String.valueOf(details.get("status"));
                        if (!onboard.equals("RELEASE_PENDING")) {
                            send(player, "&c" + protectionText(player, "ma." + onboard));
                            return true;
                        }
                        releaseTicket = details;
                    } catch (ReflectiveOperationException ex) {
                        send(player, "&c" + protectionText(player, "ma.releaseUnavailable"));
                        return true;
                    }
                }
                if(action.equals("ack")) {
                    var stf=getServer().getPluginManager().getPlugin("SkyTrainFolia");
                    if(stf==null || !stf.isEnabled()) { send(player,"&c"+protectionText(player,"ma.NO_PROVIDER")); return true; }
                    try {
                        String result=String.valueOf(stf.getClass().getMethod("acknowledgeTrainTrip", Player.class).invoke(stf,player));
                        send(player,"&e"+protectionText(player,"ma."+result));
                    } catch(ReflectiveOperationException ex) {send(player,"&c"+protectionText(player,"ma.ackUnavailable"));}
                    return true;
                }
                Map<?, ?> ticket = releaseTicket;
                var releaseProvider = getServer().getPluginManager().getPlugin("SkyTrainFolia");
                Bukkit.getAsyncScheduler().runNow(this, task -> {
                    String outcome;
                    try {
                        outcome = shadow == null ? "UNAVAILABLE" : action.equals("release")
                                ? shadow.command(driver, action, driverName, UUID.fromString(String.valueOf(ticket.get("trainId"))),
                                        UUID.fromString(String.valueOf(ticket.get("leaseId"))))
                                : shadow.command(driver, action.equals("fs") || action.equals("demand") ? "request" : action, driverName);
                    } catch (RuntimeException ex) {
                        getLogger().log(Level.WARNING, "MA command failed", ex);
                        outcome = "UNAVAILABLE";
                    }
                    if (action.equals("release")) {
                        try {
                            boolean completed = Boolean.TRUE.equals(releaseProvider.getClass()
                                    .getMethod("completeOperationalAuthorityRelease", UUID.class, UUID.class, boolean.class)
                                    .invoke(releaseProvider, UUID.fromString(String.valueOf(ticket.get("trainId"))),
                                            UUID.fromString(String.valueOf(ticket.get("token"))), outcome.equals("RELEASED")));
                            if (outcome.equals("RELEASED") && !completed) outcome = "RELEASE_PENDING";
                        } catch (ReflectiveOperationException | RuntimeException ex) {
                            getLogger().log(Level.WARNING, "Onboard MA release confirmation failed; hold retained", ex);
                            outcome = "RELEASE_PENDING";
                        }
                    }
                    String result = outcome;
                    var diagnostics = shadow == null ? null : shadow.diagnostics();
                    player.getScheduler().run(this, reply -> {
                        if (player.isOnline()) {
                            send(player, "&e" + protectionText(player, "ma." + result));
                            if ((result.equals("REQUESTED") || result.equals("REQUESTED_ACTIVE")) && diagnostics != null) {
                                UUID selectedTrain = diagnostics.drivenTrains().get(driver);
                                if (result.equals("REQUESTED_ACTIVE")) sendActiveMaAuthority(player, selectedTrain);
                                else sendMaAuthority(player, diagnostics, selectedTrain);
                                if (!diagnostics.blockers().isEmpty() && hasAdminPermission(player))
                                    send(player, "&7" + protectionText(player, "ma.diagnosticHint"));
                            }
                        }
                    }, null);
                });
                return true;
            }
            case "sr" -> {
                if(!hasAdminPermission(sender) || args.length!=3) {
                    send(sender,"&c"+protectionText(sender,"ma.srUsage"));return true;
                }
                UUID target;
                try { target=UUID.fromString(args[2]); }
                catch(IllegalArgumentException ex) {send(sender,"&c"+protectionText(sender,"ma.invalidTargetUuid"));return true;}
                var data=shadow==null?null:shadow.diagnostics();
                UUID train;
                try{train=net.skyworld.suite.TrainCommandTargets.resolve(data==null?Map.of():data.trainNames(),args[1]);}
                catch(IllegalArgumentException ex){send(sender,"&c"+ex.getMessage());return true;}
                if(train==null) {send(sender,"&c"+protectionText(sender,"ma.trainNotFound"));return true;}
                Bukkit.getAsyncScheduler().runNow(this, task -> {
                    String result=shadow.approveSr(train,target,sender.getName());
                    if(sender instanceof Player player) player.getScheduler().run(this,
                            t -> send(player,"&eSR: "+protectionText(player,"ma."+result)),null);
                    else send(sender,"&eSR: "+protectionText(sender,"ma."+result));
                });
                return true;
            }
            case "occupancy" -> {
                if (!hasAdminPermission(sender)) { send(sender, "&cYou do not have permission."); return true; }
                if (args.length > 2) { send(sender, "&c/stcs occupancy [train-name|uuid]"); return true; }
                Map<String, Object> snapshot = occupancy == null ? Map.of("state", "UNAVAILABLE") : occupancy.status();
                send(sender, "&eM1: " + snapshot.get("state") + " | observational only; no MA / no clearance");
                var rows = (List<?>) snapshot.getOrDefault("trains", List.of());
                var observations = (List<?>) snapshot.getOrDefault("observations", List.of());
                String filter = args.length == 2 ? args[1] : "";
                send(sender, "&7Retained trains: " + rows.size());
                int shown = 0;
                for (Object value : rows) {
                    var row = (Map<?, ?>) value;
                    Map<?, ?> observation = observations.stream().map(v -> (Map<?, ?>) v)
                            .filter(v -> v.get("train").equals(row.get("train"))).findFirst().orElse(null);
                    String name = observation == null ? "--" : String.valueOf(observation.get("name"));
                    if (!filter.isEmpty() && !filter.equalsIgnoreCase(name) && !filter.equalsIgnoreCase(String.valueOf(row.get("train")))) continue;
                    if (++shown > 20) { send(sender, "&7More trains retained; filter by name or UUID."); break; }
                    send(sender, "&7" + name + " " + row.get("train") + " | " + row.get("quality")
                            + " | resources=" + ((List<?>) row.get("occupied")).size());
                    if (observation != null) send(sender, "&7Members=" + observation.get("observed") + "/" + observation.get("expected")
                            + " missing=" + observation.get("missing") + " stale=" + observation.get("stale")
                            + " inactive=" + observation.get("inactive") + " unmapped=" + observation.get("unmapped")
                            + " sampleFresh=" + observation.get("sampleFresh"));
                    else send(sender, "&7No current observation; retained resources are not cleared.");
                }
                if (shown == 0) send(sender, "&7No matching retained record. This does NOT prove track clear.");
                send(sender, "&7Ledger: plugins/STCS/occupancy-ledger.json");
                return true;
            }
            case "admin" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("ma")) {
                    if (!hasAdminPermission(sender)) { send(sender,"&cYou do not have permission."); return true; }
                    if (args.length != 3 || !args[2].equalsIgnoreCase("restart")) {
                        send(sender,"&e/stcs admin ma restart"); return true;
                    }
                    String actor=sender.getName();
                    send(sender,"&eMA recovery queued. Occupancy is retained; this does not release brakes.");
                    getServer().getAsyncScheduler().runNow(this, task -> {
                        String result=shadow==null?"SERVER_RESTART_REQUIRED":shadow.restartMa(actor);
                        getLogger().info("MA restart actor="+actor+" result="+result);
                        notifyPccUpdate();
                        Runnable reply=() -> send(sender,"&eMA restart: "+result
                                +". RESTARTED: drivers must demand MA again; brakes are not released.");
                        if (sender instanceof Player player) player.getScheduler().run(this,t -> reply.run(),null);
                        else getServer().getGlobalRegionScheduler().run(this,t -> reply.run());
                    });
                    return true;
                }
                handleProtection(sender, args);
                return true;
            }

            case "inspect", "info" -> {
                if (!(sender instanceof Player player)) {
                    send(sender, "&cThis command must be used by a player.");
                    return true;
                }
                if (!hasUsePermission(sender)) {
                    send(sender, "&cYou do not have permission.");
                    return true;
                }
                StcsMarker marker = manager.nearestMarker(player.getLocation(), 3.0);
                if (marker == null) {
                    send(sender, "&cNo registered STCS marker within 3 blocks.");
                    return true;
                }
                for (String line : manager.describe(marker)) {
                    send(sender, line);
                }
                return true;
            }
            case "status" -> {
                if (!hasUsePermission(sender)) {
                    send(sender, "&cYou do not have permission.");
                    return true;
                }
                send(sender, "&7Nodes: &f" + manager.nodeCount()
                        + " &7| Signs: &f" + manager.markerCount()
                        + " &7| Switches: &f" + manager.switchNodeCount()
                        + " &7| Edges: &f" + manager.edgeCount()
                        + " &7| Revision: &f" + manager.revision());
                send(sender, "&7JSON: &f" + manager.graphFile().getAbsolutePath());
                return true;
            }
            case "rebuild", "rescan" -> {
                if (!hasAdminPermission(sender)) {
                    send(sender, "&cYou do not have permission.");
                    return true;
                }
                manager.rebuildGraph(sender instanceof Player p?p.getLocation():null);
                send(sender, "&aLoaded RailGraph review queued, nearest sources first. Unloaded connections are retained.");
                return true;
            }
            case "export" -> {
                if (!hasAdminPermission(sender)) {
                    send(sender, "&cYou do not have permission.");
                    return true;
                }
                manager.exportGraph();
                send(sender, "&aRailGraph export queued.");
                return true;
            }
            case "switch" -> {
                handleSwitch(sender, args);
                return true;
            }
            default -> {
                send(sender, "&cUnknown subcommand. Use /stcs help.");
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if(hasAdminPermission(sender)&&((args.length==2&&Set.of("sr","automatic","occupancy","integrity").contains(args[0].toLowerCase(java.util.Locale.ROOT)))
                ||(args.length==3&&args[0].equalsIgnoreCase("ma")&&args[1].equalsIgnoreCase("clear")&&sender instanceof org.bukkit.command.ConsoleCommandSender))){
            var data=shadow==null?null:shadow.diagnostics();return net.skyworld.suite.TrainCommandTargets.complete(data==null?Map.of():data.trainNames(),args[args.length-1]);
        }
        if(args.length==2&&args[0].equalsIgnoreCase("competition")&&hasAdminPermission(sender))return List.of("cancel");
        if (args.length >= 2 && ("help".equalsIgnoreCase(args[0]) || "version".equalsIgnoreCase(args[0]))) return SuiteCommandUi.complete("stcs", args);
        if (args.length == 2 && args[0].equalsIgnoreCase("ma")) return (sender instanceof org.bukkit.command.ConsoleCommandSender
                ? List.of("status", "clear", "reset-ledger")
                : sender instanceof Player && hasAdminPermission(sender)
                ? List.of("fs", "sh", "sr", "ack", "release", "status", "reset-ledger")
                : List.of("fs", "sh", "sr", "ack", "release")).stream()
                .filter(s -> s.startsWith(args[1].toLowerCase(java.util.Locale.ROOT))).toList();
        if (args.length == 4 && args[0].equalsIgnoreCase("ma") && args[1].equalsIgnoreCase("reset-ledger")
                && (sender instanceof org.bukkit.command.ConsoleCommandSender
                        || sender instanceof Player && hasAdminPermission(sender)))
            return "confirm".startsWith(args[3].toLowerCase(java.util.Locale.ROOT)) ? List.of("confirm") : List.of();
        if (args.length >= 2 && args[0].equalsIgnoreCase("admin") && hasAdminPermission(sender)) {
            List<String> options = args.length == 2 ? java.util.stream.Stream.concat(ProtectionCommand.actions().stream(),java.util.stream.Stream.of("ma")).toList()
                    : args.length == 3 ? (args[1].equalsIgnoreCase("ma")?List.of("restart"):ProtectionCommand.values(args[1])) : List.of();
            String prefix = args[args.length - 1].toLowerCase(java.util.Locale.ROOT);
            return options.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if(args.length==2 && args[0].equalsIgnoreCase("sr") && hasAdminPermission(sender)) {
            var data=shadow==null?null:shadow.diagnostics();
            return data==null?List.of():data.trainNames().values().stream()
                    .filter(name -> name.toLowerCase(java.util.Locale.ROOT).startsWith(args[1].toLowerCase(java.util.Locale.ROOT))).toList();
        }
        if (args.length != 1) {
            if (args.length == 2 && "switch".equalsIgnoreCase(args[0])) {
                String prefix = args[1].toLowerCase(java.util.Locale.ROOT);
                return List.of("info", "change").stream()
                        .filter(value -> value.startsWith(prefix)).toList();
            }
            return List.of();
        }
        String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
        return List.of("help", "version", "inspect", "status", "rebuild", "export", "switch", "admin", "occupancy", "ma", "sr", "integrity", "competition", "automatic").stream()
                .filter(value -> value.startsWith(prefix)).toList();
    }

    private String ledgerResetRefusal() {
        if (shadow != null) return "shadow MA became active";
        var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
        if (stf == null || !stf.isEnabled()) return "SkyTrainFolia is not enabled";
        var services = getServer().getServicesManager();
        var roster = services.load(net.skyworld.sta.api.v3.ConsistObservationService.class);
        var desks = services.load(net.skyworld.sta.api.v5.DriverDeskService.class);
        var tracking = services.load(net.skyworld.sta.api.v5.TrackingService.class);
        if (roster == null || desks == null || tracking == null || !tracking.sourceAvailable()
                || roster.sessionId() == null || !roster.sessionId().equals(desks.sessionId()))
            return "train telemetry unavailable or sessions disagree";
        if (roster.consistObservations().stream().anyMatch(entry -> !entry.removed()))
            return "a train remains in the live roster";
        if (!desks.driverDesks().isEmpty()) return "a driver still controls a train";
        if (tracking.snapshots().stream().anyMatch(message ->
                message.header().kind() == net.skyworld.sta.api.v5.StaMessage.Kind.TRACK_REPORT))
            return "a live train track report remains";
        Path trainsFile = stf.getDataFolder().toPath().resolve("trains.yml");
        if (!Files.isRegularFile(trainsFile)) return "SkyTrainFolia/trains.yml is missing";
        try {
            var saved = new YamlConfiguration();
            saved.load(trainsFile.toFile());
            var trains = saved.getConfigurationSection("trains");
            if (saved.contains("trains") && trains == null)
                return "SkyTrainFolia/trains.yml has a malformed trains section";
            if (trains != null && !trains.getKeys(false).isEmpty())
                return "SkyTrainFolia/trains.yml still contains train records";
        } catch (Exception ex) {
            getLogger().log(Level.WARNING, "Cannot verify saved train roster", ex);
            return "SkyTrainFolia/trains.yml cannot be read";
        }
        return null;
    }

    private boolean consumeLedgerResetChallenge(String operator, String code) {
        var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
        if (stf == null || !stf.isEnabled()) return false;
        try {
            return Boolean.TRUE.equals(stf.getClass().getMethod("consumeShadowLedgerResetChallenge",
                    String.class, String.class).invoke(stf, operator, code));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            getLogger().log(Level.WARNING, "SkyTrainFolia cannot validate the ledger reset challenge", ex);
            return false;
        }
    }

    private void replyOperator(CommandSender sender, String message) {
        if (sender instanceof Player player) {
            player.getScheduler().run(this, task -> { if (player.isOnline()) send(player, message); }, null);
        } else getServer().getGlobalRegionScheduler().run(this, task -> send(sender, message));
    }

    private void handleProtection(CommandSender sender, String[] args) {
        if (!hasAdminPermission(sender)) { send(sender, "&c" + protectionText(sender, "protection.permission")); return; }
        if (!(sender instanceof Player player)) { send(sender, "&c" + protectionText(sender, "protection.select")); return; }
        ProtectionCommand request;
        try { request = ProtectionCommand.parse(args); }
        catch (IllegalArgumentException ex) {
            send(sender, "&c" + protectionText(sender, "protection.invalid")); return;
        }
        var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
        if (stf == null || !stf.isEnabled()) { send(sender, "&c" + protectionText(sender, "protection.compatible")); return; }
        try {
            Object result = stf.getClass().getMethod("changeProtectionMode", Player.class, String.class, boolean.class)
                    .invoke(stf, player, request.action(), request.enabled());
            if (!(result instanceof Map<?, ?> state)) throw new ReflectiveOperationException("Invalid mode response");
            String mode = String.valueOf(state.get("mode"));
            boolean isolated = "ISOLATED".equals(mode);
            send(sender, "&e" + protectionText(sender, "protection.train") + ": " + state.get("train")
                    + " | " + protectionText(sender, "protection.atp") + ": " + protectionText(sender, "protection.mode." + mode));
            String eoa=protectionText(sender,isolated?"protection.isolated":"ma.wait"),ma=eoa;
            String link=protectionText(sender,isolated?"protection.isolated":"ma.stale");
            if (mode.equals("ACTIVE") && shadow != null) {
                var view=shadow.operationalSnapshot();
                long age=System.currentTimeMillis()-view.emittedAtMillis();
                if (age>=0 && age<=1500 && view.graphRevision()==manager.revision()
                        && view.status().equals("AVAILABLE")) {
                    link=protectionText(sender,"ma.activeLink");
                    var grant=view.grants().stream().filter(g -> g.trainId().toString().equals(state.get("trainId"))
                            && g.executable()).findFirst().orElse(null);
                    if (grant != null) {
                        eoa=grant.eoaEdgeId()+" @ "+String.format(java.util.Locale.ROOT,"%.1f m",grant.eoaOffsetMeters());
                        ma=String.format(java.util.Locale.ROOT,"%.1f m",grant.remainingMeters());
                    }
                }
            } else if(!isolated&&shadow!=null) {
                var snapshot=shadow.snapshot();long age=System.currentTimeMillis()-snapshot.emittedAtMillis();
                if(age>=0&&age<=1500&&snapshot.graphRevision()==manager.revision()&&snapshot.status().equals("SHADOW")) {
                    link=protectionText(sender,"ma.link");
                    var authority=snapshot.authorities().stream().filter(a->a.trainId().toString().equals(state.get("trainId")))
                            .findFirst().orElse(null);
                    if(authority!=null && authority.state().equals("ALLOCATED_SHADOW") && authority.signedRemainingMeters()!=null) {
                        eoa=protectionText(sender,"ma.shadow")+" "+String.format(java.util.Locale.ROOT,"%.1f m",authority.signedRemainingMeters());
                        ma=protectionText(sender,"ma.shadow")+" "+String.format(java.util.Locale.ROOT,"%.1f m",authority.creditMeters());
                    } else if(authority!=null) {
                        eoa=protectionText(sender,"ma.notAllocated");
                        ma=protectionText(sender,"ma.reason."+authority.reason());
                    }
                }
            }
            send(sender,"&7EoA: "+eoa+" | MA: "+ma+" | "+protectionText(sender,"protection.rbc")+": "+link);
            send(sender, "&6" + protectionText(sender, mode.equals("ACTIVE")
                    ? "protection.activeExperimental" : "protection.alpha"));
        } catch (java.lang.reflect.InvocationTargetException ex) {
            String key = ex.getCause().getMessage();
            send(sender, "&c" + protectionText(sender, key != null && key.startsWith("protection.") ? key : "protection.invalid"));
        } catch (ReflectiveOperationException ex) {
            send(sender, "&c" + protectionText(sender, "protection.compatible"));
        }
    }

    private void sendActiveMaAuthority(CommandSender sender, UUID train) {
        if (train == null || shadow == null) {
            send(sender, "&7" + protectionText(sender, "ma.activePending")); return;
        }
        var view = shadow.operationalSnapshot();
        long age = System.currentTimeMillis() - view.emittedAtMillis();
        var grant = age >= 0 && age <= 1500 && view.status().equals("AVAILABLE")
                && view.graphRevision() == manager.revision()
                ? view.grants().stream().filter(g -> g.trainId().equals(train) && g.executable()).findFirst().orElse(null)
                : null;
        if (grant == null) {
            send(sender, "&7" + protectionText(sender, "ma.activePending")); return;
        }
        send(sender, "&a" + protectionText(sender, "ma.activeAllocated") + " " + grant.mode()
                + " | " + String.format(java.util.Locale.ROOT, "%.1f m", grant.remainingMeters())
                + " | EoA " + grant.eoaEdgeId() + " @ "
                + String.format(java.util.Locale.ROOT, "%.1f m", grant.eoaOffsetMeters()));
    }

    private void sendMaAuthority(CommandSender sender, ShadowRuntime.Diagnostics data, java.util.UUID train) {
        if (train == null) { send(sender, "&7" + protectionText(sender, "ma.DECLARE_DRIVE")); return; }
        long age = System.currentTimeMillis() - data.snapshot().emittedAtMillis();
        if (age < 0 || age > 1500 || !data.snapshot().status().equals("SHADOW")
                || data.snapshot().graphRevision() != manager.revision()) {
            send(sender, "&7" + protectionText(sender, "ma.stale")); return;
        }
        var authority = data.snapshot().authorities().stream().filter(a -> a.trainId().equals(train)).findFirst().orElse(null);
        String name = data.trainNames().getOrDefault(train, train.toString());
        if (authority == null) { send(sender, "&7" + name + " | " + protectionText(sender, "ma.reason.IDLE")); return; }
        if (authority.state().equals("ALLOCATED_SHADOW") && authority.signedRemainingMeters() != null)
            send(sender, "&e" + name + " | " + protectionText(sender, "ma.shadow")
                    + String.format(java.util.Locale.ROOT, " MA %.1f m | EoA %.1f m | %s",
                            authority.creditMeters(), authority.signedRemainingMeters(), authority.reason()));
        else send(sender, "&e" + name + " | " + protectionText(sender, "ma.reason." + authority.reason())
                + " [" + authority.state() + " / " + authority.reason() + "]");
    }

    private void sendMaDiagnostics(CommandSender sender, ShadowRuntime.Diagnostics data) {
        if (data == null) { send(sender, "&c" + protectionText(sender, "ma.UNAVAILABLE")); return; }
        long age = System.currentTimeMillis() - data.snapshot().emittedAtMillis();
        send(sender, "&e" + protectionText(sender, "ma.diagnostics") + " | " + data.snapshot().status());
        if (age < 0 || age > 1500 || data.snapshot().graphRevision() != manager.revision()) {
            send(sender, "&7" + protectionText(sender, "ma.stale")); return;
        }
        if (!data.sourceAvailable()) send(sender, "&c" + protectionText(sender, "ma.NO_PROVIDER"));
        if (sender instanceof Player player && data.drivenTrains().containsKey(player.getUniqueId()))
            sendMaAuthority(sender, data, data.drivenTrains().get(player.getUniqueId()));
        send(sender, "&7" + protectionText(sender, "ma.blockers") + ": " + data.blockers().size());
        for (var blocker : data.blockers().stream().limit(10).toList()) {
            send(sender, "&e" + blocker.name() + " | " + blocker.train());
            send(sender, "&7" + protectionText(sender, "ma.blocker." + blocker.issue())
                    + " [" + blocker.issue() + "] resources=" + blocker.resources());
        }
        if (data.blockers().size() > 10) send(sender, "&7" + protectionText(sender, "ma.moreBlockers"));
        for (String state : List.of("LIVE_IN_COVERAGE", "FROZEN_IN_COVERAGE", "OUTSIDE_COVERAGE", "AWAITING_COVERAGE", "ARCHIVED_UNLOCATED")) {
            var records = data.coverage().stream().filter(c -> c.state().equals(state)).toList();
            send(sender, "&7" + protectionText(sender, "ma.coverage." + state) + ": " + records.size());
            if (state.equals("LIVE_IN_COVERAGE")) continue;
            for (var record : records.stream().limit(5).toList()) {
                send(sender, "&7" + record.name() + " | " + record.train() + " | resources=" + record.resources());
                if (!record.positions().isEmpty()) {
                    var p = record.positions().getFirst();
                    send(sender, "&7" + protectionText(sender, "ma.lastPosition") + String.format(Locale.ROOT,
                            " %s %.1f / %.1f / %.1f | %s", p.world(), p.x(), p.y(), p.z(),
                            java.time.Instant.ofEpochMilli(p.observedAtMillis())));
                }
            }
            if (records.size() > 5) send(sender, "&7" + protectionText(sender, "ma.moreCoverage"));
        }
        send(sender, "&7" + protectionText(sender, "ma.coverageBoundary"));
        send(sender, "&7" + protectionText(sender, "ma.diagnosticReadOnly"));
    }

    private String protectionText(CommandSender sender, String key) {
        var stf = getServer().getPluginManager().getPlugin("SkyTrainFolia");
        if (stf != null && stf.isEnabled()) try {
            String text = String.valueOf(stf.getClass().getMethod("stcsText", CommandSender.class, String.class).invoke(stf, sender, key));
            if (!text.equals(key)) return text;
        } catch (ReflectiveOperationException ignored) { }
        return "Compatible STF 2.0 required for localized protection UI; check the installed version.";
    }

    private void handleSwitch(CommandSender sender, String[] args) {
        String action = args.length >= 2 ? args[1].toLowerCase(java.util.Locale.ROOT) : "info";
        if (!(sender instanceof Player player)) {
            send(sender, "&cThis command must be used by a player.");
            return;
        }
        if ("info".equals(action)) {
            if (!hasUsePermission(sender)) {
                send(sender, "&cYou do not have permission.");
                return;
            }
            SkyTrainSwitchBridge.SwitchSnapshot snapshot = manager.nearestSwitch(player.getLocation(), 8.0);
            if (snapshot == null) {
                send(sender, "&cNo registered SkyTrain switch within 8 blocks.");
                return;
            }
            sendSwitchInfo(sender, snapshot);
            return;
        }
        if ("change".equals(action)) {
            if (!hasAdminPermission(sender)) {
                send(sender, "&cYou do not have permission.");
                return;
            }
            SkyTrainSwitchBridge.SwitchSnapshot snapshot = manager.changeNearestSwitch(player.getLocation(), 8.0);
            if (snapshot == null) {
                send(sender, "&cNo registered SkyTrain switch within 8 blocks, or SkyTrainFolia is not available.");
                return;
            }
            send(sender, "&aSwitch direction changed.");
            sendSwitchInfo(sender, snapshot);
            return;
        }
        send(sender, "&cUsage: /stcs switch info|change");
    }

    private void sendSwitchInfo(CommandSender sender, SkyTrainSwitchBridge.SwitchSnapshot snapshot) {
        String name = snapshot.localName().isBlank() ? "--" : snapshot.localName();
        send(sender, "&eSwitch &8" + snapshot.id());
        send(sender, "&7Name: &f" + name
                + " &7| Position: &f" + snapshot.pivot().world() + " "
                + snapshot.pivot().x() + "," + snapshot.pivot().y() + "," + snapshot.pivot().z());
        send(sender, "&7State: commanded=&f" + snapshot.commandedState().toLowerCase(java.util.Locale.ROOT)
                + " &7physical=&f" + snapshot.physicalState().toLowerCase(java.util.Locale.ROOT)
                + " &7actuator=&f" + (snapshot.actuatorStatus().isBlank() ? "unknown" : snapshot.actuatorStatus()));
        send(sender, "&7Ports: common=&f" + snapshot.common().name().toLowerCase(java.util.Locale.ROOT)
                + " &7straight=&f" + snapshot.straight().name().toLowerCase(java.util.Locale.ROOT)
                + " &7diverging=&f" + snapshot.diverging().name().toLowerCase(java.util.Locale.ROOT));
    }

    void send(CommandSender sender, String message) {
        String prefix = getConfig().getString("messages.prefix", "&e[STCS]&r ");
        sender.sendMessage(ChatColor.translateAlternateColorCodes('&', prefix + message));
    }

    boolean hasAdminPermission(CommandSender sender) {
        return sender.hasPermission("stcs.admin");
    }

    boolean hasUsePermission(CommandSender sender) {
        return sender.hasPermission("stcs.use");
    }
}
