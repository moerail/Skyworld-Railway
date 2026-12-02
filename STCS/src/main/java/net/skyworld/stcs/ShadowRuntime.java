package net.skyworld.stcs;

import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import org.bukkit.plugin.ServicePriority;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.skyworld.sta.api.v5.*;
import net.skyworld.sta.api.v3.*;
import net.skyworld.sta.api.v5.*;

/** Observational model only. M1 durable evidence is never cleared or promoted by this adapter. */
final class ShadowRuntime implements ShadowAuthorityService, net.skyworld.sta.api.v6.OperationalAuthorityService,
        SwitchControlService, net.skyworld.sta.api.v11.TrafficCompetitionService, AutoCloseable {
    private final StcsPlugin plugin;
    private final RailGraphManager manager;
    private final java.util.function.Supplier<Inputs> inputSource;
    interface PointControl {
        CompletionStage<String> change(Request request, java.util.function.BooleanSupplier guard, java.util.function.Consumer<String> progress);
    }
    private final PointControl pointControl;
    private final Map<UUID,Set<String>> maPoints=new HashMap<>();
    private final Map<UUID,Request> pendingPoints=new HashMap<>();
    private final Map<UUID,String> switchProgress=new HashMap<>();
    private final UUID session=UUID.randomUUID();
    private final Map<UUID,Set<String>> occupied=new LinkedHashMap<>(), reserved=new LinkedHashMap<>();
    private final Map<UUID,ShadowOccupancyStore.TrainRecord> retained=new LinkedHashMap<>();
    private final Map<UUID,Intent> intents=new LinkedHashMap<>();
    private final Map<UUID,String> reasons=new HashMap<>();
    private final Map<UUID,Boolean> reversed=new HashMap<>();
    private final Set<UUID> uncertain=new HashSet<>();
    private final Map<UUID,Set<String>> occupiedPoints=new HashMap<>();
    private final LinkedHashMap<UUID,CompletableFuture<Reply>> switchResults=new LinkedHashMap<>();
    private final Map<UUID,Request> switchRequests=new HashMap<>();
    private final Path file;
    private ScheduledTask task;
    private final MaSettings settings;
    private final DynamicSwitchLock dynamicLock;
    private ShadowGraph model;
    private final GraphContinuity continuity=new GraphContinuity();
    private long sequence;
    private String persisted="";
    private long lastPersistedAt;
    private Map<UUID,Set<String>> persistedResources=Map.of();
    private Set<UUID> persistedOutside=Set.of();
    private boolean closed,failed,unbounded=true;
    private boolean restartable;
    private volatile ShadowAuthorityService.Snapshot latest;
    private volatile net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot operational;
    private final Map<UUID,net.skyworld.sta.api.v6.OperationalAuthorityService.Grant> liveGrants=new HashMap<>();
    private final Map<UUID,UUID> acknowledgedGrants=new HashMap<>();
    private final Map<UUID,UUID> dispatcherSuspended=new HashMap<>();
    private final Set<UUID> dispatcherTripped=new HashSet<>();
    private final Map<UUID,Set<String>> dispatcherRetainedPoints=new HashMap<>();
    private final Map<UUID,UUID> rerouteTrains=new HashMap<>();
    private record RevokeJob(UUID train, CompletableFuture<String> result) {}
    private final Map<UUID,RevokeJob> revokeJobs=new LinkedHashMap<>();
    java.util.function.Supplier<net.skyworld.sta.api.v6.DispatcherBrakeService> brakeSource=()->null;
    private final Set<UUID> warnedLostGrants=new HashSet<>();
    private final Set<UUID> driverReleases=new HashSet<>();
    private volatile Diagnostics diagnostics;
    private final NodePassageMonitor integrity = new NodePassageMonitor();
    private volatile String integrityFailure;
    List<NodePassageMonitor.View> integritySnapshot() { return integrity.snapshot(); }
    String integrityFailure() { return integrityFailure; }
    private record AutoPath(UUID lease,long revision,List<String> edges,long at,long generation) {}
    private final Map<UUID,AutoPath> automaticPaths=new HashMap<>();
    private record AutoFence(UUID lease,long sequence) {}
    private final Map<UUID,AutoFence> automaticFences=new HashMap<>();
    final TrafficCompetition competition;
    private final Map<UUID,AutoPath> competitionPaths=new HashMap<>();
    java.util.function.Supplier<Collection<net.skyworld.sta.api.v8.AutomaticTrainService.View>> competitionVehicles=List::of;
    private volatile net.skyworld.sta.api.v11.TrafficCompetitionService.Snapshot trafficSnapshot;
    private boolean aligningAutomatic;
    private final Map<UUID,Long> nextAutomaticPoint=new HashMap<>();
    private final Map<UUID,String> lastAutomaticPointResult=new HashMap<>();
    private record AutomaticPointLease(UUID train,UUID lease,long revision,long generation) {}
    private final Map<UUID,AutomaticPointLease> automaticPointLeases=new HashMap<>();
    synchronized String automaticRenew(UUID train,UUID driver,UUID lease,long revision,long sequence) {
        if(closed||failed||model==null)return "GRAPH_CHANGED";
        var currentPath=automaticPaths.get(train);
        if(model.graph.revision!=revision&&(currentPath==null||!continuity.unchanged(revision,currentPath.edges())))return "GRAPH_CHANGED";
        revision=model.graph.revision;
        if(inputSource.get().desks().stream().noneMatch(d->d.trainId().equals(train)&&d.driverId().equals(driver)&&d.leaseId().equals(lease)&&d.atpMode().equals("ACTIVE")))return "NOT_OWNER";
        var path=automaticPaths.get(train);var fence=automaticFences.get(train);
        if(sequence<0||fence!=null&&fence.lease().equals(lease)&&sequence<=fence.sequence())return "STALE_REQUEST";
        if(path==null||!path.lease().equals(lease)||path.revision()!=revision||!intents.containsKey(train)
            ||System.currentTimeMillis()-path.at()>1500)return "NO_ROUTE";
        automaticFences.put(train,new AutoFence(lease,sequence));
        automaticPaths.put(train,new AutoPath(lease,revision,path.edges(),System.currentTimeMillis(),path.generation()));
        return "RENEWED";
    }
    synchronized String automaticSr(UUID train,UUID driver,UUID lease,long revision,long sequence) {
        tick();
        if(model==null||model.graph.revision!=revision)return "GRAPH_CHANGED";
        if(inputSource.get().desks().stream().noneMatch(d->d.trainId().equals(train)&&d.driverId().equals(driver)&&d.leaseId().equals(lease)&&d.atpMode().equals("ACTIVE")))return "NOT_OWNER";
        var fence=automaticFences.get(train);
        if(sequence<0||fence!=null&&fence.lease().equals(lease)&&sequence<=fence.sequence())return "STALE_REQUEST";
        var existing=intents.get(train);
        if(existing!=null&&existing.mode().equals("SR")&&existing.target()!=null)return "ALREADY_APPROVED";
        automaticFences.put(train,new AutoFence(lease,sequence));
        automaticPaths.put(train,new AutoPath(lease,revision,List.of(),System.currentTimeMillis(),sequence));
        return command(driver,"sr","SkyATO-Lite recovery",train,lease,true);
    }
    synchronized String automaticRelease(UUID train,UUID driver,UUID lease,long sequence) {
        if(inputSource.get().desks().stream().noneMatch(d->d.trainId().equals(train)&&d.driverId().equals(driver)&&d.leaseId().equals(lease)))return "NOT_OWNER";
        var before=automaticFences.get(train);
        if(before!=null&&before.lease().equals(lease)&&sequence<=before.sequence())return "STALE_REQUEST";
        automaticFences.put(train,new AutoFence(lease,sequence));
        String result=command(driver,"release","SkyATO-Lite",train,lease,true);
        if(result.equals("RELEASED"))automaticPaths.remove(train);
        return result;
    }
    synchronized String automaticRequest(UUID train,UUID driver,UUID lease,long revision,List<String> edges,long sequence) {
        tick();
        if(closed||failed||model==null||model.graph.revision!=revision&&!continuity.unchanged(revision,edges))return "GRAPH_CHANGED";
        revision=model.graph.revision;
        if(edges.isEmpty()||edges.size()>256||edges.stream().distinct().count()!=edges.size())return "INVALID_PATH";
        for(int i=0;i<edges.size();i++) {
            var edge=model.edges.get(edges.get(i));if(edge==null)return "UNKNOWN_EDGE";
            if(i>0) {
                var previous=model.edges.get(edges.get(i-1));var node=model.nodes.get(edge.from());
                if(!previous.to().equals(edge.from())||previous.targetPort().equals(edge.sourcePort())
                        || ("switch".equals(node.type())&&(node.allowedTransitions()==null
                        || !node.allowedTransitions().contains(previous.targetPort()+">"+edge.sourcePort()))))return "INVALID_TRANSITION";
            }
        }
        var desks=inputSource.get().desks();
        if(desks.stream().noneMatch(d->d.trainId().equals(train)&&d.driverId().equals(driver)&&d.leaseId().equals(lease)
                && d.atpMode().equals("ACTIVE")))return "NOT_OWNER";
        var fence=automaticFences.get(train);
        if(sequence<0||fence!=null&&fence.lease().equals(lease)&&sequence<=fence.sequence())return "STALE_REQUEST";
        automaticFences.put(train,new AutoFence(lease,sequence));
        var previous=automaticPaths.get(train);var existing=intents.get(train);
        if(!competition.mayRun(train)){
            competitionPaths.putIfAbsent(train,new AutoPath(lease,revision,List.copyOf(edges),System.currentTimeMillis(),sequence));
            return "COMPETITION_WAIT";
        }
        if(previous!=null&&previous.lease().equals(lease)&&previous.revision()==revision&&previous.edges().equals(edges)
            &&existing!=null&&existing.mode().equals("FS")&&System.currentTimeMillis()-previous.at()<=1500) {
            automaticPaths.put(train,new AutoPath(lease,revision,previous.edges(),System.currentTimeMillis(),previous.generation()));
            return "ROUTE_ACTIVE";
        }
        automaticPaths.put(train,new AutoPath(lease,revision,List.copyOf(edges),System.currentTimeMillis(),sequence));
        return command(driver,"request","SkyATO-Lite",train,lease,true);
    }

    private void alignAutomaticRoutes(Inputs input,long now) {
        if(aligningAutomatic)return;aligningAutomatic=true;
        try {for(var entry:List.copyOf(automaticPaths.entrySet())) {
            UUID train=entry.getKey();var path=entry.getValue();var intent=intents.get(train);
            if(!competition.mayRun(train))continue;
            if(intent==null||!intent.mode().equals("FS")||path.revision()!=model.graph.revision||now-path.at()>1500
                ||now<nextAutomaticPoint.getOrDefault(train,0L))continue;
            var desk=input.desks().stream().filter(d->d.trainId().equals(train)&&d.leaseId().equals(path.lease())&&d.atpMode().equals("ACTIVE")).findFirst().orElse(null);
            var report=input.reports().stream().filter(r->r.header().trainId().equals(train)).findFirst().orElse(null);
            if(desk==null||report==null||report.tracking().quality()!=StaMessage.Quality.VALID
                ||!reportGraphValid(report)||!fresh(report.physical().state().observedAtMillis(),now)
                ||!report.tracking().telemetrySessionId().equals(input.driverSession()))continue;
            var p=report.tracking().position();
            var demand=AutomaticPointRouter.next(model,path.edges(),new ShadowGraph.Start(p.edgeId(),p.edgeOffsetMeters()),
                dynamicLock.forSpeed(settings,report.physical().state().speedMetersPerSecond()).lockDistanceMeters(),input.switchStates());
            if(demand==null||demand.node().rail()==null)continue;
            var id=UUID.fromString(demand.node().id());var actual=input.switchStates().get(demand.node().id());
            if(actual==null||!Set.of("straight","diverging").contains(actual.toLowerCase(Locale.ROOT))||pendingPoints.containsKey(id))continue;
            var pos=demand.node().rail();var request=new Request(UUID.randomUUID(),id,path.revision(),actual,demand.desired(),
                new SwitchControlService.Position(pos.world(),pos.x(),pos.y(),pos.z()));
            nextAutomaticPoint.put(train,now+1000);
            automaticPointLeases.put(request.requestId(),new AutomaticPointLease(train,path.lease(),path.revision(),path.generation()));
            change(request).whenComplete((reply,error)->{synchronized(this){
                lastAutomaticPointResult.put(train,error!=null?error.getClass().getSimpleName():reply==null?"NO_REPLY":reply.status()+" / "+reply.reason());
                automaticPointLeases.remove(request.requestId());
            }});
        }}finally{aligningAutomatic=false;}
    }
    record Intent(UUID driver,UUID lease,UUID provider,String channel,String mode,UUID target,long requestedAt) {
        Intent target(UUID node) { return new Intent(driver,lease,provider,channel,mode,node,requestedAt); }
    }
    record MaAction(UUID train, String trainName, UUID driver, String driverName,
            String action, String state, String reason, String mode, boolean executable) {}
    java.util.function.Consumer<MaAction> eventSink = event -> {};
    record SoundNotice(UUID driver, UUID lease, String cue) {}
    java.util.function.Consumer<SoundNotice> soundSink = notice -> {};
    private final MaSoundTracker soundTracker = new MaSoundTracker();
    private double soundJumpMeters = 20;
    private double soundLowMeters = 50;
    private long soundCooldownMillis = 1500;
    record Blocker(UUID train,String name,String issue,int resources) {}
    record Coverage(UUID train,String name,String state,int resources,List<ConsistObservation.Member> positions) {
        Coverage { positions=List.copyOf(positions); }
    }
    record Diagnostics(ShadowAuthorityService.Snapshot snapshot,boolean sourceAvailable,List<Blocker> blockers,
            Map<UUID,UUID> drivenTrains,Map<UUID,String> trainNames,List<Coverage> coverage) {
        Diagnostics {
            blockers=List.copyOf(blockers);drivenTrains=Map.copyOf(drivenTrains);trainNames=Map.copyOf(trainNames);coverage=List.copyOf(coverage);
        }
    }
    record Inputs(RailGraph graph, Map<String,String> switchStates, boolean available, UUID driverSession, UUID rosterSession,
            Collection<DriverDeskService.Desk> desks, Collection<ConsistObservation> roster, Collection<StaMessage> reports) {}
    ShadowRuntime(StcsPlugin plugin,RailGraphManager manager) throws java.io.IOException {
        this(plugin, manager, plugin.getDataFolder().toPath().resolve("shadow-occupancy.json"),
                MaSettings.load(plugin.getConfig()),
                () -> inputs(plugin, manager), (request,guard,progress) -> {
                    try {
                        var actuator=plugin.getServer().getServicesManager().load(net.skyworld.sta.api.v8.SwitchActuatorService.class);
                        return actuator==null?CompletableFuture.completedFuture("FAILED_INCOMPATIBLE_STF"):actuator.change(net.skyworld.sta.api.v8.AtoProtocol.Packet.SWITCH_CHANGE.header(),request,guard,progress);
                    } catch(RuntimeException|LinkageError ex) {return CompletableFuture.completedFuture("FAILED_INCOMPATIBLE_STF");}
                });
        plugin.getLogger().info("Shadow MA distances (metres): look-ahead=" + settings.lookAheadMeters()
                + ", point-lock eligibility=" + settings.lockDistanceMeters()
                + ", max-authority=" + settings.maxAuthorityDistanceMeters() + ", margin=" + settings.marginMeters()
                + "; no ATP or physical point interlocking.");
        plugin.getLogger().info("FS dynamic point eligibility: enabled=" + dynamicLock.enabled()
                + ", lead-seconds=" + dynamicLock.leadSeconds() + ", deceleration-mps2=" + dynamicLock.decelerationMps2()
                + ", buffer-metres=" + dynamicLock.bufferMeters() + "; search and MA caps still apply.");
        plugin.getLogger().info("MA whole-train exit-capacity check: " + settings.checkExitCapacity());
        if (plugin.getConfig().contains("ma.horizon-meters", true))
            plugin.getLogger().info("Legacy ma.horizon-meters supplies missing distance settings; explicit new keys take priority.");
        var services=plugin.getServer().getServicesManager();
        brakeSource=()->services.load(net.skyworld.sta.api.v6.DispatcherBrakeService.class);
        double jump = plugin.getConfig().getDouble("ma.sound.jump-threshold-meters", 20);
        soundJumpMeters = Double.isFinite(jump) && jump >= 1 ? jump : 20;
        double low = plugin.getConfig().getDouble("ma.sound.low-remaining-meters", 50);
        soundLowMeters = Double.isFinite(low) && low >= 0 ? low : 50;
        soundCooldownMillis = Math.max(0, plugin.getConfig().getLong("ma.sound.cooldown-ms", 1500));
        soundSink = notice -> {
            if (!plugin.getConfig().getBoolean("ma.sound.enabled", true)) return;
            try {
                var stf = plugin.getServer().getPluginManager().getPlugin("SkyTrainFolia");
                if (stf != null && stf.isEnabled()) stf.getClass().getMethod("playMaNotice", UUID.class, UUID.class, String.class)
                        .invoke(stf, notice.driver(), notice.lease(), notice.cue());
            } catch (ReflectiveOperationException | RuntimeException ignored) { /* Optional audio cannot stop MA. */ }
        };
        eventSink = event -> {
            var events = services.load(RailwayEventService.class);
            if (events != null) events.publishDetailed("STCS",
                    event.action().equals("release") ? RailwayEvent.Type.MA_RELEASED
                            : event.action().equals("unavailable") ? RailwayEvent.Type.MA_UNAVAILABLE
                            : RailwayEvent.Type.MA_REQUESTED,
                    event.train(), event.trainName(), event.driver(), event.driverName(), event.reason(),
                    Map.of("state", event.executable()&&event.state().equals("ALLOCATED_SHADOW")?"ALLOCATED":event.state(), "mode", event.mode(),
                            "simulationOnly", Boolean.toString(!event.executable()),
                            "executable", Boolean.toString(event.executable())));
        };
        services.register(ShadowAuthorityService.class,this,plugin,ServicePriority.Normal);
        services.register(net.skyworld.sta.api.v6.OperationalAuthorityService.class,this,plugin,ServicePriority.Normal);
        services.register(SwitchControlService.class,this,plugin,ServicePriority.Normal);
        services.register(net.skyworld.sta.api.v11.TrafficCompetitionService.class,this,plugin,ServicePriority.Normal);
        competitionVehicles=()->{var source=services.load(net.skyworld.sta.api.v8.AutomaticTrainService.class);return source==null?List.of():source.trains();};
        task=plugin.getServer().getAsyncScheduler().runAtFixedRate(plugin,t->tick(),250,250,TimeUnit.MILLISECONDS);
    }
    ShadowRuntime(StcsPlugin plugin, RailGraphManager manager, Path file, double horizon, double margin,
            java.util.function.Supplier<Inputs> source, java.util.function.Function<Request,CompletionStage<String>> control) throws java.io.IOException {
        this(plugin, manager, file, MaSettings.legacy(horizon, margin), source, control);
    }
    ShadowRuntime(StcsPlugin plugin, RailGraphManager manager, Path file, MaSettings settings,
            java.util.function.Supplier<Inputs> source, java.util.function.Function<Request,CompletionStage<String>> control) throws java.io.IOException {
        this(plugin,manager,file,settings,source,(request,guard,progress)->control.apply(request));
    }
    ShadowRuntime(StcsPlugin plugin, RailGraphManager manager, Path file, MaSettings settings,
            java.util.function.Supplier<Inputs> source, PointControl control) throws java.io.IOException {
        this.plugin=plugin;this.manager=manager;this.file=file;this.inputSource=source;this.pointControl=control;
        this.settings=Objects.requireNonNull(settings);
        this.competition=new TrafficCompetition(plugin==null?5000:TrafficCompetition.configuredStop(plugin.getConfig()));
        trafficSnapshot=new net.skyworld.sta.api.v11.TrafficCompetitionService.Snapshot(session,0,System.currentTimeMillis(),"STARTING",List.of());
        this.dynamicLock=plugin==null?DynamicSwitchLock.DEFAULT:DynamicSwitchLock.load(plugin.getConfig());
        retained.putAll(ShadowOccupancyStore.load(file));
        retained.forEach((id,record)->{occupied.put(id,record.resources());uncertain.add(id);});
        latest=new ShadowAuthorityService.Snapshot(5,true,false,session,0,System.currentTimeMillis(),0,"STARTING",List.of(),List.of());
        operational=new net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot(6,session,0,
                System.currentTimeMillis(),0,"STARTING",List.of(),List.of());
        diagnostics=new Diagnostics(latest,false,List.of(),Map.of(),Map.of(),List.of());
    }
    private static Inputs inputs(StcsPlugin plugin,RailGraphManager manager) {
        var services=plugin.getServer().getServicesManager();
        var tracking=services.load(TrackingService.class);var roster=services.load(ConsistObservationService.class);
        var desks=services.load(DriverDeskService.class);
        boolean available=tracking!=null&&tracking.sourceAvailable()&&roster!=null&&desks!=null;
        return new Inputs(manager.occupancyGraph(),manager.shadowSwitchStates(),available,
                desks==null?null:desks.sessionId(),roster==null?null:roster.sessionId(),
                desks==null?List.of():List.copyOf(desks.driverDesks()),
                roster==null?List.of():List.copyOf(roster.consistObservations()),
                tracking==null?List.of():List.copyOf(tracking.snapshots()));
    }
    public ShadowAuthorityService.Snapshot snapshot() { return latest; }
    public net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot operationalSnapshot() { return operational; }
    Diagnostics diagnostics() { return diagnostics; }
    synchronized List<String> automaticDiagnostics(String selector){
        var input=inputSource.get();long now=System.currentTimeMillis();var lines=new ArrayList<String>();
        for(var report:input.reports()){
            var id=report.header().trainId();var physical=report.physical().state();
            if(selector!=null&&!selector.isBlank()&&!id.toString().equalsIgnoreCase(selector)&&!physical.trainName().equalsIgnoreCase(selector))continue;
            if((selector==null||selector.isBlank())&&physical.mode()!=net.skyworld.sta.api.v1.TrainMode.AUTOMATIC)continue;
            lines.add(physical.trainName()+" | "+id+" | mode="+physical.mode()+" reportAge="+(now-report.header().emittedAtMillis())+"ms quality="+report.tracking().quality());
            var path=automaticPaths.get(id);boolean captured=false;if(path==null){path=competitionPaths.get(id);captured=path!=null;}
            var grant=liveGrants.get(id);var authority=latest.authorities().stream().filter(a->a.trainId().equals(id)).findFirst().orElse(null);
            lines.add("正式MA="+(grant==null?"NONE":grant.mode()+" executable="+grant.executable()+" EoA="+grant.eoaEdgeId()+"+"+grant.eoaOffsetMeters()+" remaining="+grant.remainingMeters())+" reason="+(authority==null?"--":authority.reason()));
            if(path==null||model==null){lines.add("STCS没有自动路径；SAL须提交新路径，不能仅凭旧MA终点继续");continue;}
            lines.add("自动路径 kind="+(captured?"COMPETITION_CAPTURED":"LIVE")+" rev="+path.revision()+" age="+(now-path.at())+"ms edgeCount="+path.edges().size()+" firstEdges="+path.edges().stream().limit(8).toList()+" lastEdge="+(path.edges().isEmpty()?"NONE":path.edges().getLast()));
            if(report.tracking().position()!=null)lines.add("当前位置 edge="+report.tracking().position().edgeId()+" offset="+report.tracking().position().edgeOffsetMeters());
            if(report.tracking().quality()==StaMessage.Quality.VALID){
                var p=report.tracking().position();double range=dynamicLock.forSpeed(settings,physical.speedMetersPerSecond()).lockDistanceMeters();
                var next=AutomaticPointRouter.next(model,path.edges(),new ShadowGraph.Start(p.edgeId(),p.edgeOffsetMeters()),10000,input.switchStates());
                if(next==null)lines.add("路径内无待转换道岔：核对路径是否已在当前边结束；不要将ROUTE_END当成整条运营线路已完成");
                else{var point=next.node().id();var currentOwners=new HashSet<UUID>();maPoints.forEach((t,points)->{if(points.contains(point))currentOwners.add(t);});
                    var oldOwners=new HashSet<UUID>();dispatcherRetainedPoints.forEach((t,points)->{if(points.contains(point))oldOwners.add(t);});
                    lines.add("下一待排道岔="+next.node().name()+" ["+point+"] desired="+next.desired()+" actual="+input.switchStates().get(point)+" distance="+next.distanceMeters()+" eligibleRange="+range);
                    lines.add("道岔当前MA锁="+currentOwners+" 历史锁="+oldOwners+" 本车="+id+" lastResult="+lastAutomaticPointResult.getOrDefault(id,"NONE"));
                }
            }
            var demand=competitionDemand(path,report);int blockers=0;
            for(var entry:occupied.entrySet())if(!entry.getKey().equals(id)){var cells=model.obstacleCells(entry.getValue());if(cells==null){lines.add("占用资源无法映射："+entry.getKey());continue;}var hit=new HashSet<>(cells);hit.retainAll(demand);
                if(!hit.isEmpty()){var record=retained.get(entry.getKey());lines.add("路径车身阻挡="+(record==null?entry.getKey():record.name())+" ["+entry.getKey()+"] frozen="+uncertain.contains(entry.getKey())+" cells="+hit.stream().sorted().limit(3).toList());if(++blockers>=8)break;}}
            if(blockers==0)lines.add("当前自动路径未发现他车车身交集；仍须满足道岔、预约与完整路径检查");
            if(lines.size()>80)break;
        }
        if(lines.isEmpty())lines.add("未找到新鲜／保留的对应TRACK_REPORT；请指定列车名或UUID");return List.copyOf(lines);
    }
    synchronized String command(UUID driver,String action) {
        return command(driver, action, "");
    }
    synchronized String command(UUID driver,String action,String driverName) {
        return command(driver, action, driverName, null, null);
    }
    synchronized String command(UUID driver,String action,String driverName,UUID expectedTrain,UUID expectedLease) {
        return command(driver,action,driverName,expectedTrain,expectedLease,false);
    }
    private synchronized String command(UUID driver,String action,String driverName,UUID expectedTrain,UUID expectedLease,boolean automatic) {
        tick();
        if(closed||failed) return "UNAVAILABLE";
        var input=inputSource.get();
        if(input.driverSession()==null) return "NO_PROVIDER";
        var matches=input.desks().stream().filter(d->d.driverId().equals(driver)).toList();
        if(matches.size()!=1) return "DECLARE_DRIVE";
        var desk=matches.getFirst(); UUID train=desk.trainId();
        if ((expectedTrain != null || expectedLease != null)
                && (!train.equals(expectedTrain) || !desk.leaseId().equals(expectedLease))) return "DECLARE_DRIVE";
        var report=input.reports().stream().filter(m -> m.header().trainId().equals(train)
                && m.header().kind()==StaMessage.Kind.TRACK_REPORT).findFirst().orElse(null);
        if (!automatic && report != null && report.physical().state().mode()==net.skyworld.sta.api.v1.TrainMode.AUTOMATIC)
            return "AUTOMATIC_TRAIN";
        if (report == null && !action.equals("request") && !action.equals("release")) return "NO_REPORT";
        if(action.equals("release")) {
            var c=input.roster().stream().filter(v->v.train().equals(train)).findFirst().orElse(null);
            if(c==null || !c.integrity().permitsClearance(c.expectedMembers(),System.currentTimeMillis())) return "TIMS_HOLD";
            if (report == null && liveGrants.containsKey(train) && liveGrants.get(train).executable())
                return "NO_REPORT";
            if (report != null && report.physical().state().speedMetersPerSecond() > .05) return "STOP_FIRST";
            soundTracker.reset(train);
            dispatcherSuspended.remove(train); dispatcherTripped.remove(train);
            dispatcherRetainedPoints.remove(train);
            intents.remove(train);reserved.remove(train);maPoints.remove(train);reversed.remove(train);reasons.put(train,"RELEASED");
            liveGrants.remove(train);
            acknowledgedGrants.remove(train);
            warnedLostGrants.remove(train);
            driverReleases.remove(train);
        } else if(List.of("request","sh","sr").contains(action)) {
            if(driverReleases.contains(train)) return "DRIVER_RELEASE_PENDING";
            if(dispatcherSuspended.containsKey(train)) return "DISPATCHER_HOLD";
            if(Set.of("ISOLATED","RECOVERING").contains(desk.atpMode())) return desk.atpMode();
            if(!action.equals("request") && report.physical().state().speedMetersPerSecond() > .05) return "STOP_FIRST";
            String requestedMode=action.equals("request")?"FS":action.toUpperCase(Locale.ROOT);
            var previousGrant=liveGrants.get(train);
            if (previousGrant!=null && previousGrant.executable()
                    && !previousGrant.mode().equals(requestedMode)
                    && !(previousGrant.mode().equals("FS") && requestedMode.equals("SH")))
                return "RELEASE_FIRST";
            if (!intents.containsKey(train)) { reversed.remove(train); soundTracker.reset(train); }
            intents.put(train,new Intent(driver,desk.leaseId(),input.driverSession(),desk.atpMode(),
                    requestedMode,null,System.currentTimeMillis()));
            reasons.put(train,"REQUESTED");
        } else return "INVALID";
        tick();
        var authority = latest.authorities().stream().filter(a -> a.trainId().equals(train)).findFirst().orElse(null);
        if (action.equals("release")) sound(new SoundNotice(driver, desk.leaseId(), "RELEASED"));
        try {
            var grant = liveGrants.get(train);
            eventSink.accept(new MaAction(train, diagnostics.trainNames().getOrDefault(train, train.toString()),
                    driver, driverName, action, authority == null ? "INACTIVE" : authority.state(),
                    action.equals("release") ? "RELEASED" : authority == null ? "UNAVAILABLE" : authority.reason(),
                    grant == null ? "SB" : grant.mode(), grant != null && grant.executable()));
        } catch (RuntimeException ex) {
            if (plugin != null) plugin.getLogger().warning("MA action event delivery failed: " + ex.getClass().getSimpleName());
        }
        return action.equals("release")?"RELEASED":action.equals("sr")?"SR_PENDING"
                : desk.atpMode().equals("ACTIVE")?"REQUESTED_ACTIVE":"REQUESTED";
    }

    public synchronized String approveSr(UUID trainId, UUID targetNodeId, String actor) {
        tick();
        if (closed || failed || model == null || trainId == null || targetNodeId == null || actor == null || actor.isBlank())
            return "UNAVAILABLE";
        var intent=intents.get(trainId);
        if (intent==null || !intent.mode().equals("SR") || intent.target()!=null) return "NO_PENDING_SR";
        var node=model.nodes.get(targetNodeId.toString());
        if (node==null || !Set.of("balise","switch","end","origin").contains(node.type())) return "INVALID_TARGET";
        var input=inputSource.get();
        var report=input.reports().stream().filter(m -> m.header().trainId().equals(trainId)
                && m.header().kind()==StaMessage.Kind.TRACK_REPORT).findFirst().orElse(null);
        var automatic=automaticPaths.get(trainId);
        boolean supported=report!=null&&(report.physical().state().mode()==net.skyworld.sta.api.v1.TrainMode.MANUAL
                ||automatic!=null&&automatic.lease().equals(intent.lease())&&report.physical().state().mode()==net.skyworld.sta.api.v1.TrainMode.AUTOMATIC);
        if(!supported
                || report.physical().state().speedMetersPerSecond()>.05) return "STOP_FIRST";
        if (report.tracking().graphRevision()!=model.graph.revision
                || !fresh(report.physical().state().observedAtMillis(),System.currentTimeMillis())
                || !report.tracking().telemetrySessionId().equals(input.driverSession())) return "POSITION_UNCERTAIN";
        ShadowGraph.Start start = report.tracking().quality()==StaMessage.Quality.VALID
                ? new ShadowGraph.Start(report.tracking().position().edgeId(),
                        report.tracking().position().edgeOffsetMeters()) : null;
        if(start==null) return "POSITION_UNCERTAIN";
        var route=SrRoute.find(model,start,targetNodeId.toString(),
                setting("ma.sr.max-target-distance-meters",5000,10,10000));
        if(!route.reachable()) return route.reason();
        intents.put(trainId,intent.target(targetNodeId));
        tick();
        boolean granted=operational.grants().stream().anyMatch(g -> g.trainId().equals(trainId)
                && g.mode().equals("SR") && g.remainingMeters()>0);
        if(!granted) {
            String reason=reasons.getOrDefault(trainId,"ROUTE_UNAVAILABLE");
            intents.put(trainId,intent);tick();return reason;
        }
        if (plugin != null) {
            var events = plugin.getServer().getServicesManager().load(RailwayEventService.class);
            if (events != null) events.publishDetailed("STCS", RailwayEvent.Type.SR_GRANTED,
                    trainId, diagnostics.trainNames().getOrDefault(trainId, trainId.toString()),
                    intent.driver(), actor, "SR_GRANTED",
                    Map.of("targetNodeId", targetNodeId.toString(), "mode", "SR", "executable",
                            Boolean.toString(operational.grants().stream().anyMatch(g -> g.trainId().equals(trainId)
                                    && g.mode().equals("SR") && g.executable()))));
        }
        if(plugin!=null)plugin.getLogger().info("SR approved by "+actor+" train="+trainId+" target="+targetNodeId);
        return "APPROVED";
    }
    public synchronized boolean acknowledgeGrant(UUID trainId, UUID driverLeaseId, UUID grantId, long graphRevision) {
        var grant=liveGrants.get(trainId);
        if (grant==null || !grant.executable() || !grant.id().equals(grantId)
                || !grant.driverLeaseId().equals(driverLeaseId) || grant.graphRevision()!=graphRevision
                || model==null || model.graph.revision!=graphRevision) return false;
        acknowledgedGrants.put(trainId,grantId);
        return true;
    }
    public synchronized CompletionStage<String> revokeMa(UUID requestId, UUID trainId, String actor) {
        var previous=revokeJobs.get(requestId);
        if(previous!=null) return previous.train().equals(trainId) ? previous.result()
                : CompletableFuture.completedFuture("REQUEST_ID_CONFLICT");
        var brake=brakeSource.get();
        if(closed || failed || brake==null) return CompletableFuture.completedFuture("UNAVAILABLE");
        if(dispatcherTripped.contains(trainId)) return CompletableFuture.completedFuture("REVOKED_TR");
        if(dispatcherSuspended.containsKey(trainId)) return CompletableFuture.completedFuture("BUSY");
        if(revokeJobs.size()>=256) {
            var old=revokeJobs.entrySet().stream().filter(e->e.getValue().result().isDone()).map(Map.Entry::getKey).findFirst().orElse(null);
            if(old==null) return CompletableFuture.completedFuture("BUSY");
            revokeJobs.remove(old);
        }
        var result=new CompletableFuture<String>();
        revokeJobs.put(requestId,new RevokeJob(trainId,result));
        dispatcherSuspended.put(trainId,requestId);
        Set<String> retainedPoints=new HashSet<>(maPoints.getOrDefault(trainId,Set.of()));
        var oldGrant=liveGrants.get(trainId);
        if(oldGrant!=null && model!=null) for(var segment:oldGrant.path()) {
            var edge=model.edges.get(segment.edgeId());
            if(edge!=null) {retainedPoints.add(edge.from());retainedPoints.add(edge.to());}
        }
        dispatcherRetainedPoints.put(trainId,Set.copyOf(retainedPoints));
        onboardHold(brake,trainId,requestId,false).orTimeout(6,TimeUnit.SECONDS).whenComplete((status,error)->{
            synchronized(ShadowRuntime.this) {
                if(error!=null || !"TR".equals(status)) {
                    dispatcherSuspended.remove(trainId,requestId);
                    if(error==null) dispatcherRetainedPoints.remove(trainId);
                    result.complete(error!=null?"UNCONFIRMED":status); return;
                }
                intents.remove(trainId); dispatcherTripped.add(trainId);
                warnedLostGrants.add(trainId);
                reasons.put(trainId,"DISPATCHER_REVOKED");
                try { eventSink.accept(new MaAction(trainId,diagnostics.trainNames().getOrDefault(trainId,trainId.toString()),
                        null,actor,"unavailable","TR","DISPATCHER_REVOKED","TR",false)); }
                catch(RuntimeException ignored) { /* Event delivery cannot undo the confirmed Trip. */ }
                tick(); result.complete("REVOKED_TR");
            }
        });
        return result;
    }
    private boolean stoppedForDispatch(UUID train) {
        var input=inputSource.get(); long now=System.currentTimeMillis();
        return input.available() && !uncertain.contains(train) && input.reports().stream().anyMatch(m->
                m.header().trainId().equals(train) && m.header().kind()==StaMessage.Kind.TRACK_REPORT
                && m.tracking().quality()==StaMessage.Quality.VALID
                && m.tracking().telemetrySessionId().equals(input.driverSession())
                && reportGraphValid(m)
                && fresh(m.header().emittedAtMillis(),now) && fresh(m.physical().state().observedAtMillis(),now)
                && Math.abs(m.physical().state().speedMetersPerSecond())<=.02);
    }
    private void clearForward(UUID train) {
        reserved.remove(train); maPoints.remove(train); liveGrants.remove(train); acknowledgedGrants.remove(train);
        dispatcherRetainedPoints.remove(train);
    }
    private static CompletableFuture<String> onboardHold(net.skyworld.sta.api.v6.DispatcherBrakeService brake,
            UUID train, UUID operation, boolean stoppedOnly) {
        try { return brake.hold(train,operation,stoppedOnly).toCompletableFuture(); }
        catch(RuntimeException|LinkageError ex) { return CompletableFuture.completedFuture("UNAVAILABLE"); }
    }
    private boolean heldStopped(UUID train, UUID operation) {
        var brake=brakeSource.get();
        return brake!=null && brake.stoppedHeld(train,operation) && stoppedForDispatch(train);
    }
    public synchronized void revokeForChannelChange(UUID trainId) {
        if (trainId == null) return;
        var c=inputSource.get().roster().stream().filter(v->v.train().equals(trainId)).findFirst().orElse(null);
        boolean clear=c!=null && c.integrity().permitsClearance(c.expectedMembers(),System.currentTimeMillis());
        intents.remove(trainId);
        automaticPaths.remove(trainId);nextAutomaticPoint.remove(trainId);
        if(clear) {reserved.remove(trainId);maPoints.remove(trainId);}
        liveGrants.remove(trainId); acknowledgedGrants.remove(trainId);
        warnedLostGrants.remove(trainId); reversed.remove(trainId);
        soundTracker.reset(trainId); reasons.put(trainId,"CHANNEL_CHANGED");
        var before=operational;
        operational=new net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot(6,session,++sequence,
                System.currentTimeMillis(),before.graphRevision(),before.status(),
                before.grants().stream().filter(g -> !g.trainId().equals(trainId)).toList(),
                before.pendingSr().stream().filter(p -> !p.trainId().equals(trainId)).toList());
    }
    public net.skyworld.sta.api.v11.TrafficCompetitionService.Snapshot competitionSnapshot(){
        var s=trafficSnapshot;return closed||failed?new net.skyworld.sta.api.v11.TrafficCompetitionService.Snapshot(s.session(),s.sequence(),System.currentTimeMillis(),"UNAVAILABLE",s.groups()):s;
    }
    private boolean competitionReleased(UUID id){return !intents.containsKey(id)&&!automaticPaths.containsKey(id)&&!liveGrants.containsKey(id)
        &&reserved.getOrDefault(id,Set.of()).isEmpty()&&automaticPointLeases.values().stream().noneMatch(p->p.train().equals(id));}
    public synchronized String acknowledgeRelease(net.skyworld.sta.api.v8.AtoProtocol.Header header,UUID group,long generation,UUID train,UUID lease){
        header.require(net.skyworld.sta.api.v8.AtoProtocol.Packet.COMPETITION_RELEASE_ACK);
        if(closed||failed)return "UNAVAILABLE";
        var input=inputSource.get();
        boolean owner=input.desks().stream().anyMatch(d->d.trainId().equals(train)&&d.leaseId().equals(lease)&&d.atpMode().equals("ACTIVE"));
        return competition.acknowledge(group,generation,train,lease,owner&&stoppedForDispatch(train)&&competitionReleased(train));
    }
    synchronized String cancelCompetition(UUID group){
        var b=competition.groups.get(group);if(b==null)return "UNKNOWN_GROUP";
        if(b.leases.keySet().stream().filter(id->!b.cleared.contains(id)).anyMatch(id->!stoppedForDispatch(id)||!competitionReleased(id)))return "STOP_AND_RELEASE_ALL_FIRST";
        b.phase="COMPLETE";b.reason="管理员核查后取消；车身占用保留";return "CANCELLED";
    }
    private Set<String> competitionDemand(AutoPath path,StaMessage report){
        if(report==null||report.tracking().quality()!=StaMessage.Quality.VALID)return Set.of();
        var p=report.tracking().position();int start=path.edges().indexOf(p.edgeId());if(start<0)return Set.of();
        var cells=new HashSet<String>();for(int i=start;i<path.edges().size();i++){
            var e=model.edges.get(path.edges().get(i));if(e==null)return Set.of();
            var resources=model.intervalResources(e,i==start?p.edgeOffsetMeters():0,e.distanceMeters());
            var geometry=model.obstacleCells(resources);if(geometry==null)return Set.of();cells.addAll(geometry);
        }return Set.copyOf(cells);
    }
    private boolean competitionExit(AutoPath path,StaMessage report){
        if(report==null||report.tracking().quality()!=StaMessage.Quality.VALID)return false;
        var region=new HashSet<String>();for(var b:competition.groups.values())if(!b.phase.equals("COMPLETE"))region.addAll(b.region);
        if(region.isEmpty())return true;
        var p=report.tracking().position();int start=path.edges().indexOf(p.edgeId());if(start<0)return false;
        double total=0,last=-1;
        for(int i=start;i<path.edges().size();i++){
            var edge=model.edges.get(path.edges().get(i));if(edge==null||model.unresolvedAt(edge.from(),edge.sourcePort())||model.unresolvedAt(edge.to(),edge.targetPort()))return false;
            double from=i==start?p.edgeOffsetMeters():0,step=Math.max(.1,.5/model.graph.blocksPerMeter);
            for(double offset=from;offset<=edge.distanceMeters();offset+=step)if(region.contains(model.cellAt(edge,offset)))last=total+offset-from;
            total+=edge.distanceMeters()-from;
        }
        return last<0||total-last>=report.physical().state().lengthMeters()+settings.marginMeters()+1/model.graph.blocksPerMeter;
    }
    private void updateCompetition(Inputs input,Map<UUID,DriverDeskService.Desk> drivers,Map<UUID,StaMessage> reports,
            Map<UUID,ConsistObservation> observed,boolean available,long now){
        var views=new HashMap<UUID,net.skyworld.sta.api.v8.AutomaticTrainService.View>();
        try{for(var v:competitionVehicles.get())views.put(v.train(),v);}catch(RuntimeException ex){available=false;}
        // Providers publish concurrently; evaluate freshness after collecting every source.
        now=System.currentTimeMillis();
        var bodies=new HashMap<UUID,Set<String>>();var reservations=new HashMap<UUID,Set<String>>();
        for(var e:occupied.entrySet()){var c=model.obstacleCells(e.getValue());if(c==null)available=false;else bodies.put(e.getKey(),c);}
        for(var e:reserved.entrySet()){var c=model.obstacleCells(e.getValue());if(c==null)available=false;else reservations.put(e.getKey(),c);}
        competitionPaths.keySet().removeIf(id->!competition.member(id));
        var paths=new HashMap<>(competitionPaths);paths.putAll(automaticPaths);var fleet=new ArrayList<TrafficCompetition.Train>();
        for(var entry:paths.entrySet()){
            var id=entry.getKey();var path=entry.getValue();var v=views.get(id);var report=reports.get(id);var desk=drivers.get(id);var consist=observed.get(id);
            var demand=competitionDemand(path,report);
            boolean healthy=v!=null&&report!=null&&desk!=null&&consist!=null&&path.lease().equals(desk.leaseId())&&path.lease().equals(v.owner())
                &&desk.atpMode().equals("ACTIVE")&&!Set.of("TR","PT").contains(v.mode())&&!v.integrityHeld()&&v.bodyKnown()
                &&now>=v.observedAt()&&now-v.observedAt()<=1000&&report.header().sessionId().equals(input.driverSession())
                &&report.tracking().telemetrySessionId().equals(input.driverSession())&&fresh(report.header().emittedAtMillis(),now)
                &&fresh(report.physical().state().observedAtMillis(),now)&&reportGraphValid(report)
                &&report.physical().state().mode()==net.skyworld.sta.api.v1.TrainMode.AUTOMATIC
                &&path.revision()==model.graph.revision&&!uncertain.contains(id)&&!dispatcherSuspended.containsKey(id)
                &&consist.integrity().permitsClearance(consist.expectedMembers(),now)&&!demand.isEmpty();
            boolean stopped=healthy&&v.speedBlocksPerTick()<=.001&&Math.abs(report.physical().state().speedMetersPerSecond())<=.02;
            fleet.add(new TrafficCompetition.Train(id,path.lease(),v==null?id.toString():v.name(),demand,bodies.getOrDefault(id,Set.of()),
                reservations.getOrDefault(id,Set.of()),healthy,stopped,competitionReleased(id),healthy&&competitionExit(path,report)));
        }
        competition.tick(now,model.graph.revision,available,fleet,bodies,reservations);
        for(var e:paths.entrySet())if(competition.member(e.getKey()))competitionPaths.put(e.getKey(),e.getValue());
        trafficSnapshot=new net.skyworld.sta.api.v11.TrafficCompetitionService.Snapshot(session,sequence,now,available?"AVAILABLE":"SOURCE_UNAVAILABLE",competition.views(now));
    }
    private static Set<String> regionEdges(ShadowGraph graph,Set<String> cells){
        var result=new HashSet<String>();
        graph.resource.forEach((edge,resource)->{if(!Collections.disjoint(cells,graph.footprints.getOrDefault(resource,Set.of())))result.add(edge);});
        return result;
    }
    private List<String> pathDependencies(UUID id,AutoPath path){
        var grant=liveGrants.get(id);
        return path!=null&&!path.edges().isEmpty()?path.edges():grant==null?List.of():grant.path().stream().map(p->p.edgeId()).toList();
    }
    private boolean reportGraphValid(StaMessage report){
        if(report==null||model==null)return false;
        if(report.tracking().graphRevision()==model.graph.revision)return true;
        var position=report.tracking().position();
        return report.tracking().quality()==StaMessage.Quality.VALID&&position!=null
                &&position.graphRevision()==report.tracking().graphRevision()
                &&continuity.unchanged(report.tracking().graphRevision(),List.of(position.edgeId()));
    }
    synchronized void tick() {
        if(closed||failed)return;
        long now=System.currentTimeMillis();
        try {
            var input=inputSource.get();
            // Producers can publish while the immutable inputs are being gathered.
            now=System.currentTimeMillis();
            RailGraph graph=input.graph();
            if(model==null||model.graph!=graph) {
                var previous=model;
                continuity.update(graph);
                model=new ShadowGraph(graph);
                for(var id:List.copyOf(intents.keySet())){
                    List<String> dependencies=pathDependencies(id,automaticPaths.get(id));
                    if(previous!=null&&continuity.unchanged(previous.graph.revision,dependencies))continue;
                    var points=maPoints.remove(id);
                    if(points!=null){var keep=new HashSet<>(dispatcherRetainedPoints.getOrDefault(id,Set.of()));keep.addAll(points);dispatcherRetainedPoints.put(id,Set.copyOf(keep));}
                    intents.remove(id);reversed.remove(id);acknowledgedGrants.remove(id);
                    uncertain.add(id);reasons.put(id,"GRAPH_CHANGED");
                }
                automaticPaths.replaceAll((id,path)->continuity.unchanged(path.revision(),pathDependencies(id,path))
                        ?new AutoPath(path.lease(),graph.revision,path.edges(),path.at(),path.generation()):path);
                competitionPaths.replaceAll((id,path)->continuity.unchanged(path.revision(),path.edges())
                        ?new AutoPath(path.lease(),graph.revision,path.edges(),path.at(),path.generation()):path);
                if(previous!=null)for(var batch:competition.groups.values()){
                    // Preserve generation/receipts only for a completely unchanged competition cell region.
                    var before=regionEdges(previous,batch.region);var after=regionEdges(model,batch.region);
                    if(before.equals(after)&&continuity.unchanged(batch.revision,before))batch.revision=graph.revision;
                }
                // A previously uncovered parked train can become covered after a graph expansion.
                // Re-map saved bodies conservatively, without loading chunks or clearing old resources.
                retained.forEach((id,record)->{
                    Set<String> cells=new HashSet<>(occupied.getOrDefault(id,Set.of()));
                    cells.addAll(savedBodyResources(record.positions()));
                    occupied.put(id,Set.copyOf(cells));
                });
            }
            boolean available=input.available();
            if (integrityFailure==null) try {
                integrity.update(model,available && Objects.equals(input.driverSession(),input.rosterSession()),
                        input.rosterSession(),input.roster(),input.switchStates(),now);
            } catch (RuntimeException ex) {
                integrityFailure=ex.getClass().getSimpleName();
                if (plugin!=null) plugin.getLogger().log(java.util.logging.Level.WARNING,
                        "Read-only integrity monitor stopped; existing occupancy/MA logic unchanged",ex);
            }
            Map<UUID,StaMessage> reports=new HashMap<>(); Map<UUID,DriverDeskService.Desk> drivers=new HashMap<>();
            if(available) {
                for(var m:input.reports()) if(m.header().kind()==StaMessage.Kind.TRACK_REPORT) reports.put(m.header().trainId(),m);
                for(var d:input.desks()) drivers.put(d.trainId(),d);
            }
            uncertain.addAll(occupied.keySet());
            unbounded=!available;
            Map<UUID,UUID> owners=new HashMap<>();Set<UUID> identityConflicts=new HashSet<>();
            for(var c:input.roster())if(!c.removed())for(UUID member:c.expectedMembers()) {
                UUID other=owners.putIfAbsent(member,c.train());
                if(other!=null && !other.equals(c.train())) {identityConflicts.add(other);identityConflicts.add(c.train());}
            }
            if(available) for(var train:input.roster()) {
                if (train.session().equals(input.rosterSession()) && train.session().equals(input.driverSession())
                        && fresh(train.sampledAtMillis(), now) && train.confirmedDestruction()
                        && retained.getOrDefault(train.train(), ShadowOccupancyStore.TrainRecord.legacy(Set.of()))
                                .positions().stream().allMatch(p -> train.expectedMembers().contains(p.id()))
                        && input.roster().stream().noneMatch(other -> other.train().equals(train.train()) && !other.removed())
                        && !drivers.containsKey(train.train()) && !reports.containsKey(train.train())) {
                    clearRetained(train.train());
                    continue;
                }
                Set<String> cells=new HashSet<>();
                boolean trusted=train.session().equals(input.rosterSession()) && train.session().equals(input.driverSession())
                        && !train.removed() && fresh(train.sampledAtMillis(),now);
                var old=retained.getOrDefault(train.train(),ShadowOccupancyStore.TrainRecord.legacy(Set.of()));
                if(!trusted) {
                    occupied.putIfAbsent(train.train(),Set.of());continue;
                }
                boolean physicalComplete=!train.expectedMembers().isEmpty()
                        && train.expectedMembers().size()==train.members().size() && fresh(train.sampledAtMillis(),now);
                boolean timsClear=!identityConflicts.contains(train.train()) && train.integrity().permitsClearance(train.expectedMembers(),now);
                physicalComplete &= timsClear;
                boolean complete=physicalComplete;
                Map<UUID,ConsistObservation.Member> byId=new HashMap<>();
                long earliest=Long.MAX_VALUE, last=0;
                for(var member:train.members()) {
                    byId.put(member.id(),member);
                    var near=model.near(member.world(),member.x(),member.y(),member.z());cells.addAll(near);
                    physicalComplete &= member.state()==ConsistObservation.State.OBSERVED && fresh(member.observedAtMillis(),now);
                    complete &= !near.isEmpty() && member.state()==ConsistObservation.State.OBSERVED && fresh(member.observedAtMillis(),now);
                    earliest=Math.min(earliest,member.observedAtMillis());last=Math.max(last,member.observedAtMillis());
                }
                complete &= last-earliest<=250;
                physicalComplete &= last-earliest<=250;
                // Conservative interpolation between adjacent observed centres; not a certified swept envelope.
                ConsistObservation.Member previous=null;
                for(UUID id:train.expectedMembers()) {
                    var member=byId.get(id);
                    if(member==null) {complete=false;physicalComplete=false;continue;}
                    if(previous!=null) {
                        double d=Math.sqrt(Math.pow(member.x()-previous.x(),2)+Math.pow(member.y()-previous.y(),2)+Math.pow(member.z()-previous.z(),2));
                        if(!member.world().equals(previous.world())||d>12) {complete=false;physicalComplete=false;}
                        else for(int i=0,n=Math.max(1,(int)Math.ceil(d*4));i<=n;i++) {
                            var near=model.near(member.world(),previous.x()+(member.x()-previous.x())*i/n,
                                    previous.y()+(member.y()-previous.y())*i/n,previous.z()+(member.z()-previous.z())*i/n);
                            if(near.isEmpty())complete=false;cells.addAll(near);
                        }
                    }
                    previous=member;
                }
                Set<String> previousResources=occupied.getOrDefault(train.train(),Set.of());
                // Only a complete fresh body outside an unchanged coverage model proves a shadow exit.
                // A missing/changed graph, missing member or an unload must not erase covered occupancy.
                boolean outside=physicalComplete && cells.isEmpty() && (previousResources.isEmpty()
                        || (old.graphRevision()==graph.revision && model.footprints.keySet().containsAll(previousResources)));
                if(complete) {
                    occupied.put(train.train(),Set.copyOf(cells));uncertain.remove(train.train());
                    Set<String> blocked=new HashSet<>();
                    for(var node:model.nodes.values()) if("switch".equals(node.type())&&node.rail()!=null) {
                        var p=node.rail(); ConsistObservation.Member a=null;
                        for(UUID memberId:train.expectedMembers()) {
                            var b=byId.get(memberId);
                            if(pointNear(p,a==null?b:a,b))blocked.add(node.id());
                            a=b;
                        }
                    }
                    occupiedPoints.put(train.train(),Set.copyOf(blocked));
                }
                else if(outside) {
                    occupied.put(train.train(),Set.of());uncertain.add(train.train());occupiedPoints.remove(train.train());
                    if (!liveGrants.containsKey(train.train()) || !liveGrants.get(train.train()).executable())
                        reserved.remove(train.train());
                    maPoints.remove(train.train());
                } else {cells.addAll(previousResources);occupied.put(train.train(),Set.copyOf(cells));uncertain.add(train.train());}
                Map<UUID,ConsistObservation.Member> positions=new LinkedHashMap<>();
                if(!physicalComplete) old.positions().forEach(p->positions.put(p.id(),p));
                for(UUID memberId:train.expectedMembers()) {
                    var member=byId.get(memberId);
                    if(member==null)continue;
                    if(member.state()==ConsistObservation.State.OBSERVED && fresh(member.observedAtMillis(),now))
                        positions.put(member.id(),member);
                }
                boolean keepOutside=occupied.get(train.train()).isEmpty() && (outside || old.outsideConfirmed());
                retained.put(train.train(),new ShadowOccupancyStore.TrainRecord(train.name(),occupied.get(train.train()),
                        complete || outside?graph.revision:old.graphRevision(),physicalComplete?train.session():null,
                        List.copyOf(positions.values()),keepOutside));
            }
            Map<UUID,ConsistObservation> observed=new HashMap<>();
            Map<UUID,String> names=new HashMap<>();
            retained.forEach((id,record)->names.put(id,record.name()));
            for(var train:input.roster()) {observed.put(train.train(),train);names.put(train.train(),train.name());}
            List<Blocker> blockers=new ArrayList<>();
            // Empty records are outside this model's admitted occupancy, not obstacles everywhere.
            // Non-empty evidence whose resources disappeared is still unsafe to discard.
            for(var entry:occupied.entrySet()) if(!entry.getValue().isEmpty()&&!model.footprints.keySet().containsAll(entry.getValue())) {
                unbounded=true;
                blockers.add(new Blocker(entry.getKey(),names.getOrDefault(entry.getKey(),"--"),"RESOURCES_NOT_IN_GRAPH",entry.getValue().size()));
            }
            List<Coverage> coverage=new ArrayList<>();
            for(var entry:occupied.entrySet()) {
                UUID id=entry.getKey();var record=retained.getOrDefault(id,ShadowOccupancyStore.TrainRecord.legacy(entry.getValue()));
                String state=!entry.getValue().isEmpty() ? !model.footprints.keySet().containsAll(entry.getValue()) ? "GRAPH_MISMATCH"
                        : uncertain.contains(id) ? "FROZEN_IN_COVERAGE" : "LIVE_IN_COVERAGE"
                        : record.outsideConfirmed() ? "OUTSIDE_COVERAGE" : observed.containsKey(id) ? "AWAITING_COVERAGE" : "ARCHIVED_UNLOCATED";
                coverage.add(new Coverage(id,names.getOrDefault(id,"--"),state,entry.getValue().size(),record.positions()));
            }
            List<Authority> authorities=new ArrayList<>();
            for(UUID train:dispatcherTripped) if(heldStopped(train,dispatcherSuspended.get(train))) clearForward(train);
            List<net.skyworld.sta.api.v6.OperationalAuthorityService.Grant> grants=new ArrayList<>();
            Map<String,String> switchStates=new HashMap<>(input.switchStates());
            pendingPoints.keySet().forEach(id->switchStates.put(id.toString(),"pending"));
            Set<String> pendingCrossings=new HashSet<>();
            for(UUID id:pendingPoints.keySet()) {
                var node=model.nodes.get(id.toString());if(node==null||node.rail()==null)continue;
                var p=node.rail();var cells=model.cellResources.getOrDefault(ShadowGraph.cell(p.world(),p.x(),p.y(),p.z()),Set.of());
                for(var edge:model.edges.values()) if(!edge.from().equals(node.id())&&!edge.to().equals(node.id())
                        && cells.contains(model.resource.get(edge.id()))) pendingCrossings.add(model.resource.get(edge.id()));
            }
            Set<UUID> trainIds=new LinkedHashSet<>(intents.keySet());trainIds.addAll(occupied.keySet());
            trainIds.addAll(driverReleases);
            updateCompetition(input,drivers,reports,observed,available&&!unbounded,now);
            for(UUID id:trainIds) {
                var m=reports.get(id);var desk=drivers.get(id);var intent=intents.get(id);
                String reason=reasons.getOrDefault(id,"IDLE");
                boolean eligible=intent!=null;
                var consist=observed.get(id);
                var previousGrant=liveGrants.get(id);
                boolean driverLost=intent!=null && (desk==null || !intent.lease().equals(desk.leaseId())
                        || !intent.driver().equals(desk.driverId()) || !intent.provider().equals(input.driverSession()));
                driverLost |= previousGrant!=null && (desk==null || !previousGrant.driverLeaseId().equals(desk.leaseId()));
                if(available && driverLost) {
                    intents.remove(id); liveGrants.remove(id); acknowledgedGrants.remove(id);
                    warnedLostGrants.remove(id); reversed.remove(id); soundTracker.reset(id);
                    driverReleases.add(id); eligible=false; reason="NO_DRIVER";
                }
                // Revoke permission immediately; retain the forward protection until a fresh stop is confirmed.
                if(driverReleases.contains(id) && consist!=null
                        && consist.integrity().permitsClearance(consist.expectedMembers(),now)
                        && stoppedForDispatch(id)) {
                    reserved.remove(id); maPoints.remove(id); driverReleases.remove(id);
                }
                if(consist==null || !consist.integrity().permitsClearance(consist.expectedMembers(),now)) {
                    eligible=false;
                    reason=consist==null?"TIMS_UNAVAILABLE":consist.integrity().state()==TrainIntegrity.State.COMPLETE
                            && !fresh(consist.integrity().confirmedAtMillis(),now)?"TIMS_STALE"
                            :consist.integrity().state()==TrainIntegrity.State.COMPLETE
                                    && consist.integrity().brakeHeld()?"TIMS_BRAKE_HELD"
                                    :"TIMS_"+consist.integrity().reason();
                    intents.remove(id);
                }
                if(dispatcherSuspended.containsKey(id)) {eligible=false;reason="DISPATCHER_HOLD";}
                if(intent!=null && (desk==null||!intent.lease().equals(desk.leaseId())||!intent.driver().equals(desk.driverId())
                        || !intent.provider().equals(input.driverSession())
                        || !intent.channel().equals(desk.atpMode()))) {
                    reason=desk!=null && !intent.channel().equals(desk.atpMode())
                            ? "CHANNEL_CHANGED" : "NO_DRIVER";
                    intents.remove(id);eligible=false;
                }
                if(desk!=null&&Set.of("ISOLATED","RECOVERING").contains(desk.atpMode())) {
                    reason=desk.atpMode();intents.remove(id);eligible=false;
                }
                var automaticPath=automaticPaths.get(id);
                boolean automaticTrain=m!=null && m.physical().state().mode()==net.skyworld.sta.api.v1.TrainMode.AUTOMATIC;
                if (eligible && automaticTrain && (automaticPath==null || !automaticPath.lease().equals(desk.leaseId())
                        || automaticPath.revision()!=graph.revision || !intent.mode().equals("SR")&&now-automaticPath.at()>1500)) {
                    reason="AUTOMATIC_ROUTE_UNAVAILABLE";intents.remove(id);eligible=false;
                }
                boolean provenance=reportGraphValid(m)
                        && fresh(m.physical().state().observedAtMillis(),now)&&fresh(m.header().emittedAtMillis(),now)
                        && m.tracking().telemetrySessionId().equals(input.driverSession())
                        && Math.abs(m.physical().blocksPerMeter()-graph.blocksPerMeter)<1e-6;
                ShadowGraph.Start position=null;
                if(provenance) {
                    if(m.tracking().quality()==StaMessage.Quality.VALID) {
                        var pos=m.tracking().position();
                        position=new ShadowGraph.Start(pos.edgeId(),pos.edgeOffsetMeters());
                    } else if(m.tracking().quality()==StaMessage.Quality.UNLOCATED) {
                        var p=m.physical().state();
                        position=model.derivedStart(p.world(),p.railX(),p.railY(),p.railZ(),p.motionX(),p.motionY(),p.motionZ());
                    }
                }
                boolean located=position!=null;
                boolean directionChanged=false;
                if(eligible&&located) {
                    boolean reverse=m.physical().state().reversed();
                    directionChanged=reversed.containsKey(id)&&reversed.get(id)!=reverse;
                    // SH keeps the driver's demand, not the previous direction's MA.
                    // Replan against current occupancy/points and retain old reservations until receipt.
                    if(directionChanged && (!intent.mode().equals("SH")
                            || m.physical().state().speedMetersPerSecond()>.05)) {
                        reason="DIRECTION_CHANGED";intents.remove(id);eligible=false;
                    }
                    reversed.put(id,reverse);
                }
                if(eligible&&occupied.getOrDefault(id,Set.of()).isEmpty()) {
                    reason=retained.containsKey(id)&&retained.get(id).outsideConfirmed()?"OUTSIDE_COVERAGE":"AWAITING_COVERAGE";eligible=false;
                }
                if(eligible&&(!located||uncertain.contains(id)||unbounded)) {reason=unbounded?"FLEET_UNCERTAIN":"POSITION_UNCERTAIN";eligible=false;}
                if(eligible && intent.mode().equals("SR") && intent.target()==null) {
                    reason="SR_PENDING";eligible=false;
                }
                if(eligible) {
                    Set<String> obstacles=new HashSet<>();
                    obstacles.addAll(competition.gates(id).stream().filter(model.cellResources::containsKey).map(c->"cell@"+c).toList());
                    obstacles.addAll(pendingCrossings);
                    occupied.forEach((other,rs)->{if(!other.equals(id))obstacles.addAll(rs);});
                    reserved.forEach((other,rs)->{if(!other.equals(id))obstacles.addAll(rs);});
                    MaSettings routeSettings=dynamicLock.forSpeed(settings,m.physical().state().speedMetersPerSecond());
                    if(!intent.mode().equals("FS")) {
                        double distance=setting(intent.mode().equals("SH")
                                ? "ma.sh.look-ahead-meters" : "ma.sr.max-distance-meters",120,10,10000);
                        routeSettings=MaSettings.legacy(distance,intent.mode().equals("SR")?0:settings.marginMeters(),
                                settings.checkExitCapacity());
                    }
                    List<String> required=List.of();
                    if(automaticTrain && automaticPath!=null && !intent.mode().equals("SR")) {
                        int cursor=automaticPath.edges().indexOf(position.edge());
                        required=cursor<0?List.of("INVALID"):automaticPath.edges().subList(cursor,automaticPath.edges().size());
                    }
                    var result=!required.isEmpty() && !required.getFirst().equals(position.edge())
                            ?new ShadowPlanner.Result(List.of(),Set.of(),null,null,null,"ROUTE_MISMATCH")
                            :ShadowPlanner.plan(model,position.edge(),position.offset(),m.physical().state().lengthMeters()+1/graph.blocksPerMeter,
                            routeSettings,switchStates,obstacles,required);
                    if(intent.mode().equals("SR")) result=clipSr(result,intent.target(),position);
                    reason=result.reason();
                    var old=liveGrants.get(id);
                    boolean granted = result.remaining()!=null && result.remaining()>0 && !result.path().isEmpty();
                    UUID grantId=null;
                    if(granted) grantId=!directionChanged && old!=null && old.mode().equals(intent.mode())
                            && old.driverLeaseId().equals(desk.leaseId())
                            && (old.graphRevision()==graph.revision||continuity.unchanged(old.graphRevision(),old.path().stream().map(p->p.edgeId()).toList()))
                            && old.eoaEdgeId().equals(result.edge())
                            && old.eoaOffsetMeters()==result.offset()
                            && old.path().stream().map(net.skyworld.sta.api.v6.OperationalAuthorityService.Segment::edgeId).toList()
                                    .equals(result.path().stream().map(ShadowAuthorityService.PathPart::edgeId).toList())
                            ? old.id():UUID.randomUUID();
                    Set<String> held=new HashSet<>(result.reserved());
                    if(old!=null && old.executable() && (!granted || !grantId.equals(acknowledgedGrants.get(id))))
                        held.addAll(reserved.getOrDefault(id,Set.of()));
                    reserved.put(id,Set.copyOf(held));
                    maPoints.put(id,pointsInPath(model,result.path()));
                    if(granted) {
                        boolean executable=desk.atpMode().equals("ACTIVE");
                        var grant=new net.skyworld.sta.api.v6.OperationalAuthorityService.Grant(grantId,id,
                                desk.leaseId(),m.tracking().telemetrySessionId(),m.physical().state().sequence(),
                                intent.mode(),executable,graph.revision,result.edge(),result.offset(),result.remaining(),
                                intent.mode().equals("SH") ? setting("ma.sh.speed-kmh",40,1,120)
                                    : intent.mode().equals("SR") ? setting("ma.sr.speed-kmh",40,1,120)
                                    : 576.0,
                                result.path().stream().map(p -> new net.skyworld.sta.api.v6.OperationalAuthorityService.Segment(
                                        p.edgeId(),p.fromMeters(),p.toMeters())).toList(),
                                net.skyworld.sta.api.v6.OperationalAuthorityService.MA_MESSAGE,
                                net.skyworld.sta.api.v6.OperationalAuthorityService.MA_PACKET);
                        liveGrants.put(id,grant);grants.add(grant);
                    }
                    authorities.add(new Authority(id,desk.leaseId(),m.tracking().telemetrySessionId(),m.physical().state().sequence(),
                            granted ? "ALLOCATED_SHADOW" : "WAITING", reason,
                            granted ? result.path() : List.of(), granted ? result.edge() : null,
                            granted ? result.offset() : null, granted ? result.remaining() : null));
                } else authorities.add(new Authority(id,desk==null?null:desk.leaseId(),m==null?null:m.tracking().telemetrySessionId(),
                        m==null?0:m.physical().state().sequence(),intents.containsKey(id)?"WAITING":"INACTIVE",reason,List.of(),null,null,null));
                reasons.put(id,reason);
            }
            List<Section> sections=ShadowSections.build(model,occupied,reserved,uncertain);
            persist(false);
            latest=new ShadowAuthorityService.Snapshot(5,true,false,session,++sequence,now,graph.revision,available?"SHADOW":"SOURCE_UNAVAILABLE",authorities,sections);
            var pendingSr=intents.entrySet().stream().filter(e -> e.getValue().mode().equals("SR")
                    && e.getValue().target()==null && drivers.containsKey(e.getKey()))
                    .map(e -> new net.skyworld.sta.api.v6.OperationalAuthorityService.PendingSr(e.getKey(),
                            names.getOrDefault(e.getKey(),e.getKey().toString()),e.getValue().driver(),
                            e.getValue().lease(),e.getValue().requestedAt())).toList();
            operational=new net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot(6,session,sequence,
                    now,graph.revision,available?"AVAILABLE":"SOURCE_UNAVAILABLE",grants,pendingSr);
            Set<UUID> executableNow=new HashSet<>();
            for(var grant:grants) if(grant.executable()) executableNow.add(grant.trainId());
            warnedLostGrants.removeAll(executableNow);
            for(var entry:liveGrants.entrySet()) if(entry.getValue().executable()
                    && !executableNow.contains(entry.getKey()) && warnedLostGrants.add(entry.getKey())) {
                UUID id=entry.getKey();
                try {
                    eventSink.accept(new MaAction(id,names.getOrDefault(id,id.toString()),
                            intents.containsKey(id)?intents.get(id).driver():null,"",
                            "unavailable","WAITING",reasons.getOrDefault(id,"SOURCE_UNAVAILABLE"),
                            entry.getValue().mode(),false));
                } catch(RuntimeException ex) {
                    if(plugin!=null)plugin.getLogger().warning("MA loss event delivery failed: "+ex.getClass().getSimpleName());
                }
            }
            Map<UUID,UUID> driven=new HashMap<>();drivers.values().forEach(d->driven.put(d.driverId(),d.trainId()));
            diagnostics=new Diagnostics(latest,available,blockers,driven,names,coverage);
            soundTracker.retain(intents.keySet());
            for (var authority : authorities) {
                var intent = intents.get(authority.trainId());
                if (intent == null) continue;
                String cue = soundTracker.update(authority, now, soundJumpMeters, soundCooldownMillis, soundLowMeters);
                if (!cue.isEmpty()) sound(new SoundNotice(intent.driver(), intent.lease(), cue));
            }
            if(plugin!=null)plugin.notifyPccUpdate();
            alignAutomaticRoutes(input,now);
        } catch(Exception|LinkageError ex) {
            failed=true;
            restartable=ex instanceof java.io.IOException;
            latest=new ShadowAuthorityService.Snapshot(5,true,false,session,++sequence,now,model==null?0:model.graph.revision,"FAILED",List.of(),latest.sections());
            operational=new net.skyworld.sta.api.v6.OperationalAuthorityService.Snapshot(6,session,sequence,now,
                    model==null?0:model.graph.revision,"FAILED",List.of(),List.of());
            diagnostics=new Diagnostics(latest,false,diagnostics.blockers(),Map.of(),diagnostics.trainNames(),diagnostics.coverage());
            if(plugin!=null)plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "MA service stopped; new shadow and operational authorities withheld. Retained occupancy not cleared. "
                    + "Enforced trains retain onboard EoA supervision or brake hold. "
                    + "For a ledger write failure, check file access and preserve both the ledger and its .tmp snapshot before restarting.",ex);
            else throw new IllegalStateException("Shadow runtime failed",ex);
        }
    }
    private static boolean fresh(long at,long now) {return at<=now&&now-at<=1500;}
    private double setting(String key,double fallback,double min,double max) {
        double value=plugin==null?fallback:plugin.getConfig().getDouble(key,fallback);
        if(!Double.isFinite(value)||value<min||value>max) throw new IllegalArgumentException(key);
        return value;
    }
    private ShadowPlanner.Result clipSr(ShadowPlanner.Result candidate, UUID target, ShadowGraph.Start position) {
        if(target==null) return new ShadowPlanner.Result(List.of(),Set.of(),null,null,null,"SR_PENDING");
        List<String> prefix=new ArrayList<>();
        for(var part:candidate.path()) {
            prefix.add(part.edgeId());
            var edge=model.edges.get(part.edgeId());
            if(edge!=null && edge.to().equals(target.toString()) && part.toMeters()>=edge.distanceMeters()-1e-6)
                break;
        }
        var route=SrRoute.find(model,position,target.toString(),
                setting("ma.sr.max-target-distance-meters",5000,10,10000),prefix);
        if(!route.reachable()) return new ShadowPlanner.Result(List.of(),Set.of(),null,null,null,route.reason());
        List<ShadowAuthorityService.PathPart> path=new ArrayList<>();
        Set<String> resources=new HashSet<>();
        double distance=0;
        for(var part:candidate.path()) {
            var edge=model.edges.get(part.edgeId());
            if(edge==null) break;
            if(path.size()>=route.edges().size() || !route.edges().get(path.size()).equals(edge.id()))
                return new ShadowPlanner.Result(List.of(),Set.of(),null,null,null,"ROUTE_MISMATCH");
            path.add(part);
            resources.addAll(model.intervalResources(edge,part.fromMeters(),part.toMeters()));
            distance+=part.toMeters()-part.fromMeters();
            if(edge.to().equals(target.toString()) && part.toMeters()>=edge.distanceMeters()-1e-6)
                return new ShadowPlanner.Result(List.copyOf(path),Set.copyOf(resources),edge.id(),
                        edge.distanceMeters(),distance,"SR_AUTHORIZED");
        }
        return candidate;
    }
    private void sound(SoundNotice notice) {
        try { soundSink.accept(notice); } catch (RuntimeException | LinkageError ignored) { /* Audio is not control. */ }
    }
    static Set<String> pointsInPath(ShadowGraph graph,List<PathPart> path) {
        Set<String> points=new HashSet<>();
        Map<String,Set<String>> pointCells=new HashMap<>();
        for(var node:graph.nodes.values()) if("switch".equals(node.type()) && node.rail()!=null) {
            var p=node.rail();pointCells.computeIfAbsent(ShadowGraph.cell(p.world(),p.x(),p.y(),p.z()),k->new HashSet<>()).add(node.id());
        }
        for(var part:path) {
            var edge=graph.edges.get(part.edgeId());if(edge==null)continue;
            if("switch".equals(graph.nodes.get(edge.to()).type()) && part.toMeters()>=edge.distanceMeters()-1e-6)
                points.add(edge.to());
            if("switch".equals(graph.nodes.get(edge.from()).type()) && part.fromMeters()<=1e-6 && part.toMeters()>0)
                points.add(edge.from());
            // Clip to the actual MA, not the entire reserved edge. Also catch geometric crossings.
            for(int i=1;i<edge.path().size();i++) {
                var a=edge.path().get(i-1);var b=edge.path().get(i);
                double from=Math.max(part.fromMeters(),a.distanceMeters()),to=Math.min(part.toMeters(),b.distanceMeters());
                if(to<from)continue;
                double span=b.distanceMeters()-a.distanceMeters();
                int steps=Math.max(1,(int)Math.ceil(ShadowGraph.distance(a,b)*(to-from)/span*2));
                for(int j=0;j<=steps;j++) {
                    double t=(from+(to-from)*j/steps-a.distanceMeters())/span;
                    String cell=ShadowGraph.cell(a.world(),(long)Math.rint(a.x()+(b.x()-a.x())*t),
                            (long)Math.rint(a.y()+(b.y()-a.y())*t),(long)Math.rint(a.z()+(b.z()-a.z())*t));
                    points.addAll(pointCells.getOrDefault(cell,Set.of()));
                }
            }
        }
        return Set.copyOf(points);
    }
    private Set<String> savedBodyResources(List<ConsistObservation.Member> positions) {
        Set<String> resources=new HashSet<>();
        for(int i=0;i<positions.size();i++) {
            var a=positions.get(i);resources.addAll(model.near(a.world(),a.x(),a.y(),a.z()));
            // Partial samples may have different timestamps/order. Nearby pairs deliberately over-cover.
            for(int j=0;j<i;j++) {
                var b=positions.get(j);
                double d=Math.sqrt(Math.pow(a.x()-b.x(),2)+Math.pow(a.y()-b.y(),2)+Math.pow(a.z()-b.z(),2));
                if(!a.world().equals(b.world())||d>12)continue;
                for(int k=0,n=Math.max(1,(int)Math.ceil(d*4));k<=n;k++)
                    resources.addAll(model.near(a.world(),b.x()+(a.x()-b.x())*k/n,
                            b.y()+(a.y()-b.y())*k/n,b.z()+(a.z()-b.z())*k/n));
            }
        }
        return resources;
    }
    static boolean pointNear(RailGraph.Position point,ConsistObservation.Member a,ConsistObservation.Member b) {
        if(!point.world().equals(a.world())||!a.world().equals(b.world()))return false;
        double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z(),length2=dx*dx+dy*dy+dz*dz;
        double px=point.x()+.5-a.x(),py=point.y()-a.y(),pz=point.z()+.5-a.z();
        double t=length2==0?0:Math.max(0,Math.min(1,(px*dx+py*dy+pz*dz)/length2));
        return Math.pow(px-t*dx,2)+Math.pow(py-t*dy,2)+Math.pow(pz-t*dz,2)<=1.5625;
    }
    private void persist(boolean force) throws java.io.IOException {
        Map<UUID,ShadowOccupancyStore.TrainRecord> records=new LinkedHashMap<>();
        occupied.forEach((id,resources)->records.put(id,retained.getOrDefault(id,ShadowOccupancyStore.TrainRecord.legacy(resources)).withResources(resources)));
        Set<UUID> outside=new HashSet<>();
        records.forEach((id,record)->{if(record.outsideConfirmed())outside.add(id);});
        long now=System.currentTimeMillis();
        if(!force && occupied.equals(persistedResources) && outside.equals(persistedOutside) && now-lastPersistedAt<1000) return;
        String json=ShadowOccupancyStore.encode(records);
        if(!force && json.equals(persisted))return;
        ShadowOccupancyStore.save(file,json);
        persisted=json;lastPersistedAt=now;persistedResources=Map.copyOf(occupied);persistedOutside=Set.copyOf(outside);
    }

    synchronized String restartMa(String actor) {
        if (closed) return "CLOSED";
        if (!failed) return "ALREADY_RUNNING";
        if (!restartable) return "SERVER_RESTART_REQUIRED";
        try {
            var input=inputSource.get();
            if (!input.available() || input.graph()==null || input.driverSession()==null
                    || !input.driverSession().equals(input.rosterSession())) return "SOURCE_UNAVAILABLE";
            // An old executable authority can still be supervised onboard. Never discard it while moving or unobserved.
            long now=System.currentTimeMillis();
            for (var grant:liveGrants.values()) if (grant.executable()) {
                var report=input.reports().stream().filter(m -> m.header().trainId().equals(grant.trainId())
                        && m.header().kind()==StaMessage.Kind.TRACK_REPORT).findFirst().orElse(null);
                if (report==null || !fresh(report.header().emittedAtMillis(),now)
                        || !fresh(report.physical().state().observedAtMillis(),now)
                        || !Double.isFinite(report.physical().state().speedMetersPerSecond())
                        || Math.abs(report.physical().state().speedMetersPerSecond())>.05) return "STOP_TRAINS_FIRST";
            }
            String suffix=".restart-"+UUID.randomUUID()+".bak";
            if (Files.exists(file)) {
                ShadowOccupancyStore.load(file);
                Files.copy(file,file.resolveSibling(file.getFileName()+suffix));
            }
            Path tmp=file.resolveSibling(file.getFileName()+".tmp");
            if (Files.exists(tmp)) Files.copy(tmp,tmp.resolveSibling(tmp.getFileName()+suffix));
            persist(true);
            Files.writeString(file.resolveSibling("ma-restart-audit.log"),java.time.Instant.now()+" actor="
                    +actor.replace('\n',' ').replace('\r',' ')+" ledger verified; demands reset\n",
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            intents.keySet().forEach(soundTracker::reset);
            var previousIntents=Map.copyOf(intents);
            intents.clear();reserved.clear();maPoints.clear();liveGrants.clear();
            acknowledgedGrants.clear();warnedLostGrants.clear();reversed.clear();driverReleases.clear();
            pendingPoints.clear();
            switchResults.forEach((id,result) -> result.complete(new Reply(id,"REJECTED","SERVICE_RESTARTED")));
            uncertain.addAll(occupied.keySet());
            restartable=false;
            failed=false;
            tick();
            previousIntents.forEach((train,intent) -> {
                try {
                    eventSink.accept(new MaAction(train,diagnostics.trainNames().getOrDefault(train,train.toString()),
                            intent.driver(),actor,"unavailable",failed?"FAILED":"INACTIVE",
                            failed?"MA_RESTART_FAILED":"MA_RESTARTED_DEMAND_REQUIRED",intent.mode(),false));
                } catch(RuntimeException ex) {
                    if(plugin!=null) plugin.getLogger().warning("MA restart event delivery failed: "+ex.getClass().getSimpleName());
                }
            });
            return failed?"FAILED":"RESTARTED";
        } catch (java.io.IOException | RuntimeException ex) {
            failed=true;
            if (plugin!=null) plugin.getLogger().log(java.util.logging.Level.SEVERE,"MA restart rejected; occupancy retained",ex);
            return "FAILED";
        }
    }

    private void clearRetained(UUID id) {
        competition.clearedRecord(id);competitionPaths.remove(id);
        occupied.remove(id); retained.remove(id); reserved.remove(id); intents.remove(id);
        maPoints.remove(id); occupiedPoints.remove(id); uncertain.remove(id);
        dispatcherSuspended.remove(id);dispatcherTripped.remove(id);dispatcherRetainedPoints.remove(id);
        reversed.remove(id); reasons.remove(id); soundTracker.reset(id);
        driverReleases.remove(id);
        liveGrants.remove(id);acknowledgedGrants.remove(id);warnedLostGrants.remove(id);
        automaticPaths.remove(id);nextAutomaticPoint.remove(id);
        lastAutomaticPointResult.remove(id);
    }

    synchronized String clearArchived(UUID id, String actor) {
        tick();
        var input = inputSource.get();
        if (closed || failed || !input.available() || input.rosterSession()==null
                || !input.rosterSession().equals(input.driverSession())) return "SOURCE_UNAVAILABLE";
        if (input.roster().stream().anyMatch(t -> t.train().equals(id) && !t.removed())
                || input.desks().stream().anyMatch(d -> d.trainId().equals(id))
                || input.reports().stream().anyMatch(m -> m.header().trainId().equals(id)
                        && m.header().kind()==StaMessage.Kind.TRACK_REPORT)) return "TRAIN_STILL_REPORTED";
        if (!occupied.containsKey(id)) return "NOT_FOUND";
        try {
            persist(true);
            // Backup and append-only operator audit must succeed before discarding evidence.
            var backup = file.resolveSibling(file.getFileName()+".clear-"+UUID.randomUUID()+".bak");
            Files.copy(file, backup);
            Files.writeString(file.resolveSibling("shadow-clearance-audit.log"),
                    java.time.Instant.now()+" actor="+actor+" train="+id+" backup="+backup.getFileName()+"\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            clearRetained(id);
            persist(true);
            tick();
            return "CLEARED_SHADOW_ONLY";
        } catch (java.io.IOException ex) {
            failed=true;
            if (plugin!=null) plugin.getLogger().log(java.util.logging.Level.SEVERE,"Shadow clearance failed; MA disabled",ex);
            return "FAILED_MA_DISABLED";
        }
    }
    public synchronized CompletionStage<Reply> change(Request request) {
        if(switchResults.containsKey(request.requestId())) return request.equals(switchRequests.get(request.requestId()))
                ? switchResults.get(request.requestId()) : CompletableFuture.completedFuture(new Reply(request.requestId(),"REJECTED","ID_CONFLICT"));
        CompletableFuture<Reply> answer=new CompletableFuture<>();
        if(switchResults.size()>=256) {
            UUID old=switchResults.entrySet().stream().filter(e->e.getValue().isDone()).map(Map.Entry::getKey).findFirst().orElse(null);
            if(old==null)return CompletableFuture.completedFuture(new Reply(request.requestId(),"REJECTED","BUSY"));
            switchResults.remove(old);switchRequests.remove(old);switchProgress.remove(old);
        }
        switchResults.put(request.requestId(),answer);
        switchRequests.put(request.requestId(),request);
        tick();
        String rejection=pointRejection(request);
        if("MA_CONFLICT".equals(rejection)) {
            var holders=java.util.stream.Stream.concat(maPoints.entrySet().stream(),dispatcherRetainedPoints.entrySet().stream()).filter(e->e.getValue().contains(request.switchId().toString()))
                    .map(Map.Entry::getKey).distinct().toList();
            var brake=brakeSource.get();
            var automatic=automaticPointLeases.get(request.requestId());
            // Automatic alignment must queue behind another train's MA. Only an
            // explicit dispatcher operation may withdraw a different train's route.
            if(holders.size()==1 && (automatic==null||automatic.train().equals(holders.getFirst()))
                    && brake!=null && stoppedForDispatch(holders.getFirst())
                    && !dispatcherSuspended.containsKey(holders.getFirst()) && pointRejection(request,true)==null) {
                UUID train=holders.getFirst();
                pendingPoints.put(request.switchId(),request);
                dispatcherSuspended.put(train,request.requestId()); rerouteTrains.put(request.requestId(),train);
                switchProgress.put(request.requestId(),"WITHDRAWING_MA");
                onboardHold(brake,train,request.requestId(),true).orTimeout(6,TimeUnit.SECONDS)
                        .whenComplete((status,error)->{
                    synchronized(ShadowRuntime.this) {
                        if(error!=null || !"HELD".equals(status)) {
                            finishPoint(request,answer,"REJECTED_"+(error!=null?"UNCONFIRMED":status)); return;
                        }
                        clearForward(train); tick();
                        String blocked=pointRejection(request);
                        if(blocked!=null || !heldStopped(train,request.requestId())) {
                            finishPoint(request,answer,"REJECTED_"+(blocked==null?"STOP_FIRST":blocked)); return;
                        }
                        executePoint(request,answer);
                    }
                });
                return answer;
            }
        }
        if(rejection!=null) {answer.complete(new Reply(request.requestId(),"REJECTED",rejection));return answer;}
        pendingPoints.put(request.switchId(),request);switchProgress.put(request.requestId(),"QUEUED");
        executePoint(request,answer);
        return answer;
    }
    private void executePoint(Request request, CompletableFuture<Reply> answer) {
        try {
            var future=pointControl.change(request,()->pointGuard(request),stage->progress(request,stage));
            future.whenComplete((status,error)->finishPoint(request,answer,error==null?status:"FAILED_STF_ERROR"));
        } catch(RuntimeException ex) {finishPoint(request,answer,"FAILED_INCOMPATIBLE_STF");}
    }
    private synchronized void progress(Request request,String stage) {
        if(request.equals(pendingPoints.get(request.switchId()))) switchProgress.put(request.requestId(),stage);
    }
    public synchronized Reply status(UUID id) {
        var result=switchResults.get(id);
        return result==null?null:result.isDone()?result.getNow(null):new Reply(id,"PENDING",switchProgress.getOrDefault(id,"QUEUED"));
    }
    private synchronized boolean pointGuard(Request request) {
        String rejection=pointRejection(request);
        var automatic=automaticPointLeases.get(request.requestId());
        if(automatic!=null) {
            var path=automaticPaths.get(automatic.train());
            if(path==null||!path.lease().equals(automatic.lease())||path.revision()!=automatic.revision()
                ||path.generation()!=automatic.generation()||System.currentTimeMillis()-path.at()>1500
                ||!intents.containsKey(automatic.train()))rejection="AUTOMATIC_ROUTE_CHANGED";
        }
        UUID train=rerouteTrains.get(request.requestId());
        if(train!=null && !heldStopped(train,request.requestId())) rejection="STOP_FIRST";
        if(rejection!=null) switchProgress.put(request.requestId(),rejection);
        return request.equals(pendingPoints.get(request.switchId())) && rejection==null;
    }
    private synchronized void finishPoint(Request request,CompletableFuture<Reply> result,String status) {
        pendingPoints.remove(request.switchId(),request);
        UUID train=rerouteTrains.remove(request.requestId());
        if(train!=null) {
            if(!"COMPLETED".equals(status)) intents.remove(train);
            dispatcherSuspended.remove(train,request.requestId());
            tick();
            var brake=brakeSource.get();
            if(brake!=null) brake.resume(train,request.requestId());
        }
        String reason=Objects.requireNonNullElse(status,"FAILED_STF_ERROR");
        if(reason.equals("REJECTED_REVALIDATION")) reason=switchProgress.getOrDefault(request.requestId(),reason);
        String category=reason.equals("COMPLETED")?"COMPLETED":Objects.requireNonNullElse(status,"").startsWith("REJECTED")?"REJECTED"
                :reason.equals("EXPIRED")?"EXPIRED":reason.equals("UNCONFIRMED")?"UNCONFIRMED":"FAILED";
        result.complete(new Reply(request.requestId(),category,reason));
    }
    private String pointRejection(Request request) {
        return pointRejection(request,false);
    }
    private String pointRejection(Request request, boolean ignoreMa) {
        if(closed||failed||model==null||!diagnostics.sourceAvailable()||System.currentTimeMillis()-latest.emittedAtMillis()>1500
                ||request.graphRevision()!=model.graph.revision) return "UNAVAILABLE_OR_GRAPH_CHANGED";
        var pending=pendingPoints.get(request.switchId());
        if(pending!=null&&!pending.equals(request)) return "POINT_BUSY";
        if(pending==null&&pendingPoints.size()>=8) return "BUSY";
        var node=model.nodes.get(request.switchId().toString());
        if(node==null||!"switch".equals(node.type())||node.rail()==null) return "NOT_SWITCH";
        var p=node.rail();var position=request.position();
        if(position==null) return "POSITION_REQUIRED";
        if(!position.world().equals(p.world())||position.x()!=p.x()||position.y()!=p.y()||position.z()!=p.z()) return "POSITION_MISMATCH";
        if(!ignoreMa&&dispatcherRetainedPoints.values().stream().anyMatch(points->points.contains(node.id()))) return "MA_CONFLICT";
        if(!ignoreMa && maPoints.values().stream().anyMatch(points->points.contains(node.id()))) return "MA_CONFLICT";
        Set<String> local=model.near(p.world(),p.x()+.5,p.y(),p.z()+.5);
        for(var entry:occupied.entrySet()) {
            UUID id=entry.getKey();
            if(!uncertain.contains(id)) {
                if(occupiedPoints.getOrDefault(id,Set.of()).contains(node.id())) return "OCCUPIED_OR_UNCERTAIN";
                continue;
            }
            if(entry.getValue().stream().anyMatch(r->local.contains(r)||Arrays.stream(r.split("\\|")).anyMatch(end->end.startsWith(node.id()+":"))))
                return "OCCUPIED_OR_UNCERTAIN";
            var saved=retained.get(id);
            if(saved!=null) for(var a:saved.positions()) for(var b:saved.positions())
                if(a.world().equals(b.world()) && Math.pow(a.x()-b.x(),2)+Math.pow(a.y()-b.y(),2)+Math.pow(a.z()-b.z(),2)<=144
                        && pointNear(p,a,b)) return "OCCUPIED_OR_UNCERTAIN";
        }
        return null;
    }
    public synchronized void close() {
        closed=true;if(task!=null)task.cancel();
        pendingPoints.clear();
        switchResults.forEach((id,result)->result.complete(new Reply(id,"REJECTED","SERVICE_STOPPED")));
        if(!failed) try {persist(true);} catch(java.io.IOException ex) {
            if(plugin!=null)plugin.getLogger().log(java.util.logging.Level.SEVERE,"Could not save final shadow occupancy",ex);
        }
        if(plugin!=null) {
            plugin.getServer().getServicesManager().unregister(ShadowAuthorityService.class,this);
            plugin.getServer().getServicesManager().unregister(SwitchControlService.class,this);
        }
    }
}
