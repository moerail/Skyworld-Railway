package net.skyworld.skytrain;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.bukkit.entity.Minecart;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.api.GameplayEngine;

/** Composes the optional STA controller with the standalone gameplay provider. */
final class GameplayRuntime implements GameplayEngine, AutomationController {
    private record Work(Plugin owner, String kind, Consumer<Context> action, CompletableFuture<String> reply, long deadline) {}
    private static final class Session { double limit=Double.POSITIVE_INFINITY; }
    private final SkyTrainPlugin plugin;
    private final AutomationController railway;
    private final Map<UUID,Session> sessions=new ConcurrentHashMap<>();
    private final Set<UUID> released=ConcurrentHashMap.newKeySet();
    private final Map<UUID,ConcurrentLinkedQueue<Work>> pending=new ConcurrentHashMap<>();
    private volatile Plugin owner;
    private volatile Controller controller;
    boolean controls(Train t){return sessions.containsKey(t.id());}
    boolean permitsPush(Train t){var c=controller;return !controls(t)||c!=null&&c.permitsPlayerPush(t.id());}
    boolean activeProvider(){var p=owner;return p!=null&&p.isEnabled()&&controller!=null&&!railwayEnabled();}
    List<String> sidebarLines(Train t,UUID player,String locale){var c=controller;return c==null?List.of():List.copyOf(c.sidebar(new Sidebar(t.id(),t.name(),Math.max(t.currentSpeed(),t.maxMemberSpeed()),t.properties().destination,t.properties().tags(),controls(t)),player,locale));}
    GameplayRuntime(SkyTrainPlugin plugin,AutomationController railway){this.plugin=plugin;this.railway=railway;}
    public String baseline(){return plugin.getPluginMeta().getVersion();}
    public String language(UUID player){return plugin.gameplayLanguage(player);}
    public double spawnSpacing(){var settings=new TrainSettings(plugin);return settings.forceTightSpacing()?settings.tightSpacing():settings.defaultSpacing();}
    public Collection<View> trains(){return plugin.observedTrains().stream().map(t->new View(t.id(),t.name(),t.memberCount(),Math.max(t.currentSpeed(),t.maxMemberSpeed()),sessions.containsKey(t.id()))).toList();}
    private boolean railwayEnabled(){return plugin.getServer().getPluginManager().isPluginEnabled("STCS")||plugin.getServer().getPluginManager().isPluginEnabled("SkyATO-Lite");}
    public synchronized void attach(Plugin p,Controller c){
        Objects.requireNonNull(p);Objects.requireNonNull(c);
        if(!p.isEnabled())throw new IllegalStateException("Provider disabled");
        if(owner!=null&&owner!=p)throw new IllegalStateException("Gameplay provider already attached");
        if(railwayEnabled())throw new IllegalStateException("TCF mode requires STCS and SAL to be absent");
        owner=p;controller=c;
    }
    public synchronized void detach(Plugin p){if(owner!=p)return;controller=null;owner=null;}
    private CompletionStage<String> enqueue(Plugin p,UUID id,String kind,Consumer<Context> action){
        var result=new CompletableFuture<String>();
        if(owner!=p||!p.isEnabled()){result.complete("NOT_PROVIDER");return result;}
        if(plugin.observedTrains().stream().noneMatch(t->t.id().equals(id))){result.complete("UNKNOWN_TRAIN");return result;}
        var queue=pending.computeIfAbsent(id,k->new ConcurrentLinkedQueue<>());
        if(queue.size()>=64){result.complete("BUSY");return result;}
        queue.add(new Work(p,kind,action,result,System.nanoTime()+TimeUnit.SECONDS.toNanos(5)));
        result.completeOnTimeout("ENTITY_UNAVAILABLE",5,TimeUnit.SECONDS);return result;
    }
    public CompletionStage<String> claim(Plugin p,UUID id){return enqueue(p,id,"claim",null);}
    public CompletionStage<String> release(Plugin p,UUID id){return enqueue(p,id,"release",null);}
    public CompletionStage<String> submit(Plugin p,UUID id,Consumer<Context> action){return enqueue(p,id,"action",Objects.requireNonNull(action));}
    public UUID spawn(Plugin p,String name,org.bukkit.Location at,Vector direction,int members){
        if(p!=owner||!p.isEnabled()||railwayEnabled()||!plugin.isRailInfrastructureReady())throw new IllegalStateException("NOT_PROVIDER");
        if(members<1||members>32||!org.bukkit.Bukkit.isOwnedByCurrentRegion(at))throw new IllegalArgumentException("Spawn range");
        if(plugin.observedTrains().stream().anyMatch(t->t.name().equalsIgnoreCase(name)))throw new IllegalArgumentException("DUPLICATE_TRAIN");
        var forward=VanillaRailWalker.at(at,direction);if(forward==null)throw new IllegalArgumentException("TRACK_UNKNOWN");direction=forward.direction();
        var walker=VanillaRailWalker.at(at,direction.clone().multiply(-1));if(walker==null)throw new IllegalArgumentException("TRACK_UNKNOWN");
        var positions=new ArrayList<org.bukkit.Location>();
        double spacing=new TrainSettings(plugin).forceTightSpacing()?new TrainSettings(plugin).tightSpacing():new TrainSettings(plugin).defaultSpacing();
        for(int i=0;i<members;i++){if(i>0&&!walker.move(spacing))throw new IllegalArgumentException("SPAWN_TRACK_TOO_SHORT");positions.add(walker.position());}
        var carts=new ArrayList<Minecart>();
        try{for(var location:positions){if(!org.bukkit.Bukkit.isOwnedByCurrentRegion(location))throw new IllegalArgumentException("SPAWN_REGION_BOUNDARY");
                for(var e:location.getWorld().getNearbyEntities(location,.6,.8,.6))if(e instanceof Minecart)throw new IllegalArgumentException("SPAWN_OCCUPIED");}
            for(var location:positions)carts.add(location.getWorld().spawn(location,Minecart.class));
            var t=plugin.createGameplayTrain(name,carts);t.rememberDirection(direction);t.moving=false;t.targetSpeed=0;return t.id();
        }catch(RuntimeException ex){carts.forEach(Minecart::remove);throw ex;}
    }
    private static boolean stopped(Train t,long now){return t.currentSpeed()<=.001&&t.maxMemberSpeed()<=.001&&!t.members().isEmpty()&&t.members().stream().allMatch(id->{var m=t.snapshot(id);return m!=null&&now>=m.timeMillis&&now-m.timeMillis<=1000&&m.velocity.lengthSquared()<=.000001;});}
    public boolean owns(Train t){return sessions.containsKey(t.id())||(railway!=null&&railway.owns(t));}
    public List<DriverDeskSnapshot> desks(){return railway==null?List.of():railway.desks();}
    public void passenger(Train t,Minecart cart){if(railway!=null&&!sessions.containsKey(t.id()))railway.passenger(t,cart);}
    // Called by motion controller only on the leader entity thread.
    void tickLeader(Train t,Minecart cart,long now){
        var q=pending.get(t.id());
        if(q!=null){for(int i=0;i<64;i++){
            var w=q.poll();if(w==null)break;
            if(w.reply.isDone()||System.nanoTime()>w.deadline){w.reply.complete("EXPIRED");continue;}
            if(w.owner!=owner||!w.owner.isEnabled()||railwayEnabled()){w.reply.complete("NOT_PROVIDER");continue;}
            try{
                if(w.kind.equals("claim")){
                    if(sessions.containsKey(t.id())){w.reply.complete("CLAIMED");continue;}
                    if(railway!=null&&railway.owns(t)){w.reply.complete("RAILWAY_OWNED");continue;}
                    if(!stopped(t,now)){w.reply.complete("STOP_FIRST");continue;}
                    if(!adoptionReady(t,now)){w.reply.complete("PHYSICAL_NOT_READY");continue;}
                    boolean claimed=plugin.registerAutomation(t,()->{released.remove(t.id());sessions.put(t.id(),new Session());t.gameplayManaged=true;t.driveControlEnabled=false;t.manualTakeover=false;t.protectionMode=ProtectionMode.BYPASS;t.operatingMode=OperatingMode.SB;t.moving=false;t.targetSpeed=0;t.brakeNotch=7;});
                    w.reply.complete(claimed?"CLAIMED":"MANUAL_DRIVER");
                }else if(!sessions.containsKey(t.id()))w.reply.complete("NOT_CONTROLLED");
                else if(w.kind.equals("release")){
                    if(!stopped(t,now)){w.reply.complete("STOP_FIRST");continue;}
                    relinquish(t);w.reply.complete("RELEASED");
                }else{var ctx=new Frame(t,cart,now);try{w.action.accept(ctx);}finally{ctx.valid=false;}w.reply.complete("APPLIED");}
            }catch(RuntimeException ex){hold(t,"GAMEPLAY_COMMAND_FAILED");var active=sessions.get(t.id());if(active!=null)active.limit=0;w.reply.complete("REJECTED: "+ex.getMessage());}
        }}
        if(!sessions.containsKey(t.id())&&!released.contains(t.id())&&activeProvider()&&controller.adoptUnclaimed()
                &&(railway==null||!railway.owns(t))&&adoptionReady(t,now)){
            plugin.registerAutomation(t,()->{sessions.put(t.id(),new Session());t.gameplayManaged=true;t.driveControlEnabled=false;t.manualTakeover=false;t.protectionMode=ProtectionMode.BYPASS;t.operatingMode=OperatingMode.SB;t.powerNotch=0;});
        }
        var s=sessions.get(t.id());if(s==null)return;
        var c=controller;
        if(owner==null||!owner.isEnabled()||c==null||railwayEnabled()){
            hold(t,"GAMEPLAY_PROVIDER_UNAVAILABLE");s.limit=0;
            if(stopped(t,now))relinquish(t);return;
        }
        if(!adoptionReady(t,now)){hold(t,"PHYSICAL_MEMBERS_UNAVAILABLE");s.limit=0;c.blocked(t.id(),"PHYSICAL_NOT_READY");return;}
        s.limit=Double.POSITIVE_INFINITY;
        var ctx=new Frame(t,cart,now);
        try{c.tick(ctx);}catch(RuntimeException ex){hold(t,"GAMEPLAY_CALLBACK_FAILED");s.limit=0;plugin.getLogger().log(java.util.logging.Level.SEVERE,"Gameplay callback failed for "+t.name(),ex);detach(owner);}finally{ctx.valid=false;}
    }
    static void hold(Train t,String reason){t.tcActionVelocity=-1;t.tcEnergy=Double.NaN;t.tcFreeRolling=false;t.moving=false;t.targetSpeed=0;t.powerNotch=0;t.brakeNotch=7;MotionAdvance.hardStop(t,reason);}
    static boolean adoptionReady(Train t,long now){
        if(t.emergencyBrake||t.members().isEmpty())return false;
        MemberSnapshot previous=null;
        for(var id:t.members()){
            var m=t.snapshot(id);if(m==null||now<m.timeMillis||now-m.timeMillis>1000)return false;
            if(previous!=null&&(!previous.worldName.equals(m.worldName)||previous.toVector().distance(m.toVector())>Math.max(3,t.spacing*2.5)))return false;
            previous=m;
        }return true;
    }
    private void relinquish(Train t){hold(t,"GAMEPLAY_RELEASED");released.add(t.id());t.gameplayManaged=false;t.driveControlEnabled=false;t.protectionMode=ProtectionMode.ACTIVE;if(t.operatingMode!=OperatingMode.TR&&t.operatingMode!=OperatingMode.PT)t.operatingMode=OperatingMode.SB;sessions.remove(t.id());}
    public void tick(Train t,long now){if(railway!=null&&!sessions.containsKey(t.id()))railway.tick(t,now);}
    public void moved(Train t,double distance){var s=sessions.get(t.id());if(s!=null){s.limit=Math.max(0,s.limit-distance);var c=controller;if(c!=null)c.moved(t.id(),distance);}else if(railway!=null)railway.moved(t,distance);}
    public double movementLimit(Train t,double planned){var s=sessions.get(t.id());return s!=null?Math.min(planned,s.limit):railway==null?planned:railway.movementLimit(t,planned);}
    public String sidebar(Train t){return sessions.containsKey(t.id())?"TCF":railway==null?null:railway.sidebar(t);}
    public List<ChunkPosition> corridor(Train t){return railway==null||sessions.containsKey(t.id())?List.of():railway.corridor(t);}
    public boolean requestFs(Train t,UUID driver,UUID lease){return !sessions.containsKey(t.id())&&railway!=null&&railway.requestFs(t,driver,lease);}
    public void manualReleased(Train t,UUID driver,UUID lease,long at){if(railway!=null)railway.manualReleased(t,driver,lease,at);}
    public void retired(UUID id){sessions.remove(id);released.remove(id);var q=pending.remove(id);if(q!=null)q.forEach(w->w.reply.complete("RETIRED"));var c=controller;if(c!=null)c.retired(id);if(railway!=null)railway.retired(id);}
    public void close(){controller=null;owner=null;for(var t:plugin.observedTrains())if(sessions.containsKey(t.id()))relinquish(t);pending.values().forEach(q->q.forEach(w->w.reply.complete("DISABLED")));pending.clear();if(railway!=null)railway.close();}
    private final class Frame implements Context {
        private final Train t;private final Minecart cart;private final long now;private boolean valid=true;
        Frame(Train t,Minecart cart,long now){this.t=t;this.cart=cart;this.now=now;}
        private void check(){if(!valid||!org.bukkit.Bukkit.isOwnedByCurrentRegion(cart))throw new IllegalStateException("Context outside leader callback");}
        public UUID id(){check();return t.id();}public String name(){check();return t.name();}public Minecart leader(){check();return cart;}
        public org.bukkit.Location position(){check();var path=t.trackPath();var p=path==null?null:path.activeLeaderTrackPosition(t.reversed);return p==null?cart.getLocation():p.location(cart.getWorld());}
        public Vector direction(){check();var path=t.trackPath();var p=path==null?null:path.activeLeaderTrackPosition(t.reversed);if(p!=null)return p.motion();var v=t.rememberedDirection();return v.lengthSquared()>.001?v:RailMath.yawDirection(cart.getLocation().getYaw());}
        public double speed(){check();return Math.max(t.currentSpeed(),t.maxMemberSpeed());}public boolean stopped(){check();return GameplayRuntime.stopped(t,now);}
        public double length(){check();return Math.max(1,t.spacing*(t.memberCount()-1)+1);}
        public void coast(){check();t.tcActionVelocity=-1;t.tcFreeRolling=true;t.driveControlEnabled=false;t.moving=false;t.targetSpeed=0;t.brakeNotch=0;t.powerNotch=0;}
        public double speedLimit(){check();return plugin.trainSpeedLimit(t);}
        public void cruise(double speed){check();t.tcActionVelocity=-1;t.tcEnergy=Double.NaN;t.tcFreeRolling=false;if(!Double.isFinite(speed)||speed<0||speed>100)throw new IllegalArgumentException("Invalid speed");t.clearPlayerPush();t.driveControlEnabled=false;t.targetSpeed=speed;t.moving=speed>0;t.brakeNotch=speed>0?0:7;t.powerNotch=0;}
        public void velocity(double speed){check();if(!Double.isFinite(speed)||speed<0||speed>100)throw new IllegalArgumentException("Invalid action velocity");t.tcFreeRolling=false;t.tcActionVelocity=speed;t.tcEnergy=speed>speedLimit()?speed:Double.NaN;t.driveControlEnabled=false;t.clearPlayerPush();t.moving=true;t.targetSpeed=speed;t.powerNotch=0;t.brakeNotch=0;t.seedCurrentSpeed(Math.min(speed,speedLimit()));}
        public double modelSpeed(){check();return t.currentSpeed();}
        public boolean motionReady(){check();return now>=t.reverseSettleUntilMillis&&!t.reversePending&&now>=t.pauseUntilMillis;}
        public org.bukkit.Location center(){check();var path=t.trackPath();return path==null?position():path.centerLocation();}
        public Vector centerDirection(){check();var path=t.trackPath();return path==null?direction():path.centerDirection(t.reversed);}
        public double centerDistance(org.bukkit.Location target){check();var path=t.trackPath();double local=path==null?Double.NaN:path.centerDistance(target,t.reversed);return Double.isFinite(local)?local:GameplayRails.signedDistance(position(),target,direction(),512)+Math.max(0,length()-1)*.5;}
        public double spacing(){check();return t.spacing;}
        public List<SignContact> signContacts(){check();var path=t.trackPath();var rails=path==null?List.<RailContact>of():path.railContacts(t.reversed);var occupied=new HashSet<String>();rails.forEach(r->occupied.add(r.key()));
            for(var member:t.members()){var observation=t.tcMemberSigns.get(member);if(observation!=null)for(var sign:observation.signs())if(occupied.contains(sign.rail().key()))t.tcKnownSigns.put(sign.sign().key(),new Train.SignObservation(observation.at(),List.of(sign)));}
            t.tcMemberSigns.keySet().retainAll(t.members());
            for(var rail:rails){var world=org.bukkit.Bukkit.getWorld(rail.world());if(world==null)continue;var block=world.getBlockAt(rail.x(),rail.y(),rail.z());if(!GameplayRails.readable(block))continue;
                t.tcKnownSigns.entrySet().removeIf(e->e.getValue().signs().getFirst().rail().key().equals(rail.key()));
                for(var sign:GameplayRails.signs(block))t.tcKnownSigns.put(sign.key(),new Train.SignObservation(now,List.of(new SignContact(sign,rail))));
            }
            t.tcKnownSigns.entrySet().removeIf(e->!occupied.contains(e.getValue().signs().getFirst().rail().key()));
            var result=new ArrayList<SignContact>();for(var observation:t.tcKnownSigns.values()){var contact=observation.signs().getFirst();var s=contact.sign();
                if(now-observation.at()>1000)s=new GameplayRails.SignView(s.key(),s.world(),s.x(),s.y(),s.z(),s.side(),s.lines(),s.facingX(),s.facingZ(),false,false,-1,s.passengerMessage());
                result.add(new SignContact(s,contact.rail()));
            }return List.copyOf(result);
        }
        public void hold(){cruise(0);}
        public void limit(double remaining){check();if(Double.isNaN(remaining)||remaining<0)throw new IllegalArgumentException("Invalid distance");sessions.get(t.id()).limit=remaining;}
        public boolean reverse(){check();if(!stopped())return false;t.reversed=!t.reversed;t.reverseRememberedDirection();t.reverseMileageDirection();t.clearMemberTargets();t.reverseSettleUntilMillis=now+250;return true;}
        public String destination(){check();return t.properties().destination;}
        public void destination(String value){check();t.properties().setDestination(Objects.requireNonNull(value).trim());}
        public List<String> route(){check();return t.properties().route();}
        public int routeIndex(){check();return t.properties().routeIndex;}
        public List<String> tags(){check();return t.properties().tags();}
        public void tag(String value,boolean add){check();if(add)t.properties().addTag(value);else t.properties().removeTag(value);}
        public double deceleration(){check();return plugin.vehicleProfile().autoDeceleration();}
        public void route(List<String> values){check();t.properties().setRoute(values);}
        public void property(String key,String value){check();if(!Set.of("destination","displayname","playersenter","playersexit","sound","invincible","pushable","speed","maxspeed").contains(key.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Unsupported gameplay property");plugin.gameplayProperty(t.name(),key,value);}
        public void announce(String message){check();for(var id:t.members()){var e=org.bukkit.Bukkit.getEntity(id);if(e instanceof Minecart m)m.getScheduler().run(plugin,task->{for(var p:m.getPassengers())if(p instanceof org.bukkit.entity.Player player)player.sendMessage(message);},()->{});}}
        public void eject(){check();for(var id:t.members()){var e=org.bukkit.Bukkit.getEntity(id);if(e!=null)e.getScheduler().run(plugin,task->{var passengers=java.util.List.copyOf(e.getPassengers());passengers.forEach(p->t.tcForcedEject.add(p.getUniqueId()));try{e.eject();}finally{passengers.forEach(p->t.tcForcedEject.remove(p.getUniqueId()));}},()->{});}}
        public void eject(Vector offset,Float yaw,Float pitch,boolean absolute){check();var delta=offset.clone();for(var id:t.members()){var e=org.bukkit.Bukkit.getEntity(id);if(e instanceof Minecart m)m.getScheduler().run(plugin,task->{
            var base=m.getLocation();var at=absolute?new org.bukkit.Location(base.getWorld(),delta.getX(),delta.getY(),delta.getZ()):base.clone().add(delta);
            var passengers=java.util.List.copyOf(m.getPassengers());passengers.forEach(p->t.tcForcedEject.add(p.getUniqueId()));try{m.eject();}finally{passengers.forEach(p->t.tcForcedEject.remove(p.getUniqueId()));}for(var p:passengers){var to=at.clone();var old=p.getLocation();to.setYaw(yaw==null?old.getYaw():yaw);to.setPitch(pitch==null?old.getPitch():pitch);p.getScheduler().run(plugin,tick->p.teleportAsync(to),()->{});}
        },()->{});}}
        public void destroy(){check();plugin.destroyGameplayTrain(t.name());}
    }
}
