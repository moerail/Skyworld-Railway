package net.skyworld.tcf;

import java.util.*;
import java.util.concurrent.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rail;
import net.skyworld.skytrain.GameplayRails;
import net.skyworld.skytrain.api.GameplayEngine;

/** Per-train state is changed only in STF leader callbacks. UI reads immutable Dash records. */
final class Operations implements GameplayEngine.Controller {
    record Dash(String name,double speed,String destination,List<String> tags,String status){Dash{tags=List.copyOf(tags);}}
    private static final class Stop {
        final String key;final GameplayRails.SignView sign;final StationSpec spec;org.bukkit.Location target;final CompletableFuture<GameplayRails.StationTarget> geometry;GameplayRails.StationTarget frame;final org.bukkit.util.Vector incoming;final boolean station;final LaunchSpec pending;
        String forced;double remaining;long until=-1;int mask;boolean centeredReverse;
        String routeDestination="";long routeRevision=-1;CompletableFuture<List<RailGraphLite.Connection>> routePending;
        Stop(GameplayRails.SignView sign,StationSpec spec,CompletableFuture<GameplayRails.StationTarget> geometry,org.bukkit.util.Vector incoming,String forced){this.key=sign.key();this.sign=sign;this.spec=spec;this.geometry=geometry;this.target=null;this.incoming=incoming.clone();this.forced=forced;this.station=true;this.pending=null;this.mask=SignInputs.mask(sign);}
        Stop(GameplayRails.SignView sign,LaunchSpec pending,org.bukkit.util.Vector incoming){this.key="launch:"+(sign==null?UUID.randomUUID():sign.key());this.sign=sign;this.spec=new StationSpec(pending.direction(),pending.speed(),0,0,false,pending.config());this.target=null;this.geometry=null;this.incoming=incoming.clone();this.forced="";this.station=false;this.pending=pending;}
    }    static final class State {
        double cruise=.4,resumeSpeed;boolean running,deleted,stopping;Stop stop;LaunchAction launch;String fault="";String occupiedRail="";
        final Map<String,org.bukkit.Location> departedStations=new HashMap<>();
        final Map<String,Integer> inputs=new HashMap<>();final Map<String,String> propertyValues=new HashMap<>();final Map<String,Boolean> powers=new HashMap<>();final Set<String> inside=new HashSet<>();
        RailGraphLite.Pos decisionNode;BlockFace decisionEntry;String plannedDestination="";RailGraphLite.Connection connection;CompletableFuture<RailGraphLite.Connection> pending;long planRevision=-1;
        volatile Dash dash=new Dash("",0,"",List.of(),"STOPPED");
    }
    private final TcfPlugin plugin;private final NetworkScanner network;private final ExecutorService compute;
    private final ConcurrentMap<UUID,State> states=new ConcurrentHashMap<>();
    Operations(TcfPlugin plugin,NetworkScanner network,ExecutorService compute){this.plugin=plugin;this.network=network;this.compute=compute;}
    State state(UUID id){return states.computeIfAbsent(id,k->new State());}
    public boolean adoptUnclaimed(){return true;}
    public boolean permitsPlayerPush(UUID train){var s=states.get(train);return s==null||Set.of("STOPPED","COASTING").contains(s.dash.status)||RoutePolicy.advisory(s.dash.status);}
    public void blocked(UUID train,String reason){var s=state(train);var old=s.dash;s.dash=new Dash(old.name,0,old.destination,old.tags,reason);}
    void start(GameplayEngine.Context c,double speed){var s=state(c.id());s.cruise=Values.finite(speed,0,8);s.resumeSpeed=0;s.running=true;s.stopping=false;clearStop(s);s.launch=null;s.fault="";}
    void stop(GameplayEngine.Context c){var s=state(c.id());s.running=false;s.resumeSpeed=0;s.stopping=true;clearStop(s);s.launch=null;c.hold();}
    String status(UUID id){var s=states.get(id);return s==null?"STOPPED":s.dash.status;}
    public void tick(GameplayEngine.Context c){
        var s=state(c.id());String status="STOPPED";
        try{status=operate(c,s);}catch(IllegalArgumentException ex){s.fault=ex.getMessage();s.running=false;c.hold();c.limit(0);status="SIGN_ERROR";plugin.getLogger().warning("Sign action rejected for "+c.name()+" at "+c.position()+": "+s.fault);}
        s.dash=new Dash(c.name(),c.speed(),c.destination(),c.tags(),status);
    }
    private String operate(GameplayEngine.Context c,State s){
        var groupCenter=c.center();double passageRange=Math.max(4,c.length()*2);
        s.departedStations.values().removeIf(at->!at.getWorld().equals(groupCenter.getWorld())||at.distanceSquared(groupCenter)>passageRange*passageRange);
        if(s.stopping){if(!c.stopped()){c.hold();return "WAIT_STOP";}s.stopping=false;}
        var location=c.position();var rail=GameplayRails.railAt(location);
        if(rail==null){c.hold();c.limit(0);return "TRACK_UNKNOWN";}
        var pos=position(rail);
        double range=Math.min(256,Math.max(Math.max(16,s.stop==null?0:s.stop.remaining+3),c.speed()*c.speed()/(2*Math.max(.0001,c.deceleration()))+c.speed()*4+4));
        var trace=GameplayRails.trace(location,c.direction(),range);
        var contacts=new ArrayList<>(c.signContacts());
        if(contacts.isEmpty())for(var sign:GameplayRails.signs(rail))contacts.add(new GameplayEngine.SignContact(sign,new GameplayEngine.RailContact(rail.getWorld().getName(),rail.getX(),rail.getY(),rail.getZ(),c.direction().getX(),c.direction().getZ())));
        var live=new HashSet<String>();
        for(var contact:contacts){var sign=contact.sign();var h=SignHeader.parse(sign.lines().get(0));if(h==null||h.cart())continue;if(h.always()||h.never()||sign.powerKnown())live.add(sign.key());
            boolean entering=!s.inside.contains(sign.key());Boolean previous=s.powers.get(sign.key());boolean redstone=previous!=null&&sign.powerKnown()&&previous!=sign.powered();
            boolean trigger=h.triggered(sign.powerKnown(),sign.powered(),previous,entering)&&h.allows(contact.rail().dx(),contact.rail().dz(),sign.facingX(),sign.facingZ());
            if(sign.powerKnown())s.powers.put(sign.key(),sign.powered());
            if(type(sign).equals("station")){int mask=SignInputs.mask(sign);Integer old=s.inputs.put(sign.key(),mask);if(old!=null&&old!=mask&&h.active(sign.powerKnown(),sign.powered())){trigger=true;redstone=true;}}
            if(type(sign).equals("property")&&conditionalProperty(sign)&&h.active(sign.powerKnown(),sign.powered()))trigger=true;
            if(trigger){try{action(c,s,sign,entering,redstone,new org.bukkit.util.Vector(contact.rail().dx(),0,contact.rail().dz()));}catch(IllegalArgumentException ex){if(Set.of("property","announce","eject","destination").contains(type(sign)))plugin.getLogger().warning("Rejected "+type(sign)+" sign "+sign.key()+": "+ex.getMessage());else throw ex;}}
        }
        if(s.stop!=null&&s.stop.station&&s.stop.until>=0&&s.inside.contains(s.stop.key)&&!live.contains(s.stop.key)){clearStop(s);s.running=false;c.coast();}
        s.inside.retainAll(live);s.inside.addAll(live);s.powers.keySet().retainAll(live);s.inputs.keySet().retainAll(live);s.propertyValues.keySet().retainAll(live);
        if(s.stop!=null&&s.stop.station){
            var stop=s.stop;var current=contacts.stream().map(GameplayEngine.SignContact::sign).filter(sign->sign.key().equals(stop.key)).findFirst().orElseGet(()->GameplayRails.live(stop.sign));
            if(current==null||!type(current).equals("station")){clearStop(s);s.running=false;c.coast();}
            else{
                var h=SignHeader.parse(current.lines().get(0));
                if(h==null||h.never()||current.powerKnown()&&!h.active(true,current.powered())){clearStop(s);s.running=false;c.coast();}
                else if(!h.always()&&!current.powerKnown()){c.hold();c.limit(0);return "PHYSICAL_NOT_READY";}
                else{int mask=SignInputs.mask(current);String instruction=SignInputs.stationInstruction(current,stop.incoming);
                    if(mask!=stop.mask){stop.mask=mask;if(instruction!=null&&!instruction.isBlank()){stop.forced=instruction;stop.until=-1;}}
                    if(stop.frame==null){if(!stop.geometry.isDone()){c.hold();c.limit(0);return "PHYSICAL_NOT_READY";}stop.frame=stop.geometry.join();if(stop.frame==null){c.hold();c.limit(0);return "STATION_DIRECTION_UNAVAILABLE";}stop.target=stop.frame.center();}
                    stop.remaining=c.centerDistance(stop.target);
                    if(!Double.isFinite(stop.remaining)){c.hold();c.limit(0);return "TRACK_UNKNOWN";}
                    if(stop.remaining<-.075){c.hold();c.limit(0);if(c.stopped()&&plugin.turnouts.canReverse(c.id())&&c.reverse()){stop.centeredReverse=!stop.centeredReverse;stop.remaining=-stop.remaining;}return "WAIT_STOP";}
                }
            }
        }        if(s.deleted)return "STOPPED";
        if(!s.fault.isBlank()){c.hold();c.limit(0);return "SIGN_ERROR";}
        var navigation=navigate(c,s,trace);String routing=navigation.status();
        if(RoutePolicy.blocksMotion(routing,navigation.decisionRequired())){if(s.resumeSpeed==0&&!s.running)s.resumeSpeed=c.speed();c.hold();c.limit(0);return routing;}
        if(s.resumeSpeed>0){s.cruise=s.resumeSpeed;s.running=true;s.resumeSpeed=0;}
        // Trace again after a turnout change, so station discovery uses the selected branch.
        trace=GameplayRails.trace(location,c.direction(),range);
        double horizon=navigationHorizon(c,trace),trackBoundary=trace.complete()?Double.POSITIVE_INFINITY:Math.max(0,trace.distance()-.5);
        double boundary=horizon;boolean stationVisible=false;
        for(var probe:trace.probes()){
            if(probe.distance()>=horizon-.00001)break;
            for(var sign:GameplayRails.signs(probe.rail())){
                var h=SignHeader.parse(sign.lines().get(0));if(h==null||h.cart()||!h.allows(probe.direction().getX(),probe.direction().getZ(),sign.facingX(),sign.facingZ()))continue;
                String type=type(sign);
                if(!Set.of("station","launch","launcher").contains(type))continue; // Metadata/passenger actions do not impose braking boundaries.
                if(s.stop!=null&&s.stop.key.equals(sign.key()))stationVisible=true;
                // Stop before passing an unknown redstone input instead of assuming it is off.
                if(!h.always()&&!h.never()&&!sign.powerKnown()){boundary=Math.min(boundary,Math.max(0,probe.distance()-.5));continue;}
                boolean active=h.active(sign.powerKnown(),sign.powered())&&!h.rising()&&!h.falling();
                if(active&&type.equals("station")&&(c.speed()>.001||s.running)&&probe.centreDistance()>=-.05&&(s.stop==null)&&!s.inside.contains(sign.key())){
                    if(s.departedStations.containsKey(sign.key()))continue;
                    var created=station(c,s,sign,probe.direction(),false);
                    if(created!=null){s.stop=created;s.launch=null;s.running=false;stationVisible=true;}break;                }
                if(active&&probe.distance()>.01&&!type.equals("station")&&!type.equals("switcher"))boundary=Math.min(boundary,probe.distance()+.01);
            }
        }
        // A visible rail centre is a known safe docking target, even on the final rail.
        if(stationVisible&&s.stop!=null&&s.stop.remaining<=trace.distance()+.001)trackBoundary=Math.max(trackBoundary,s.stop.remaining);
        boundary=Math.min(boundary,trackBoundary);
        double target=s.cruise;
        if(s.stop!=null){var stop=s.stop;
            target=Math.min(target,Math.sqrt(2*Math.max(.0001,c.deceleration())*Math.max(0,stop.remaining-.01)));
            boundary=Math.min(boundary,Math.max(0,stop.remaining));
            if(stop.remaining<=.075&&c.stopped()){
                stop.remaining=0;c.hold();c.limit(0);
                if(stop.until<0)stop.until=System.nanoTime()+(long)(stop.spec.delay()*1_000_000_000L);
                if(stop.station)GameplayRails.stationOutput(stop.sign,true);
                if(System.nanoTime()<stop.until)return "DWELL";
                String departure=stop.forced.isBlank()?stop.spec.direction():stop.forced;
                if(stop.station&&stop.spec.route()&&stop.forced.isBlank()){
                    var route=stationRoute(c,stop);if(route==null)return "STATION_ROUTE_WAIT";
                    if(route.equals("AT_DESTINATION"))return "STATION_AT_DESTINATION";departure=route;
                }
                if(departure.isBlank())return "STATION_HOLD";
                var sign=stop.sign;var stationRail=sign==null?GameplayRails.railAt(c.position()):signRail(sign);
                Rail.Shape shape=stop.frame!=null?stop.frame.shape():stationRail!=null&&stationRail.getBlockData() instanceof Rail data?data.getShape():null;
                var decision=StationDirection.resolve(departure,shape,sign==null?0:sign.facingX(),sign==null?0:sign.facingZ(),stop.incoming.getX(),stop.incoming.getZ());
                if(decision==StationDirection.Decision.UNAVAILABLE)return "STATION_DIRECTION_UNAVAILABLE";
                boolean reverse=(decision==StationDirection.Decision.REVERSE)!=stop.centeredReverse;
                if(reverse){if(!plugin.turnouts.canReverse(c.id())||!c.reverse())return "WAIT_STOP";s.connection=null;s.pending=null;}
                var launch=stop.pending==null?new LaunchSpec("continue",stop.spec.speed(),null,stop.spec.config()):stop.pending;
                if(stop.station)s.departedStations.put(stop.key,c.center().clone());
                clearStop(s);beginLaunch(c,s,launch);c.limit(Double.POSITIVE_INFINITY);return "RUNNING";
            }
        }
        if(s.launch!=null&&s.stop==null){c.limit(boundary);if(s.launch.tick(c))s.launch=null;return "RUNNING";}        if(s.stop==null){
            if(s.running&&Math.abs(c.speed()-Math.min(s.cruise,c.speedLimit()))<=.005)s.running=false;
            if(!s.running){c.limit(boundary);c.coast();return RoutePolicy.advisory(routing)?routing:c.speed()>.001?"COASTING":"STOPPED";}
        }
        target=Math.min(target,Math.sqrt(2*Math.max(.0001,c.deceleration())*Math.max(0,boundary-.05)));
        c.limit(boundary);c.cruise(target);
        return s.stop!=null?"APPROACH":boundary<1?"TRACK_BOUNDARY":"RUNNING";
    }
    private double launchForce(){return Values.finite(plugin.getConfig().getDouble("launch-force",10),0,100);}
    private void clearStop(State state){if(state.stop!=null&&state.stop.station)GameplayRails.stationOutput(state.stop.sign,false);state.stop=null;}
    private void beginLaunch(GameplayEngine.Context c,State s,LaunchSpec spec){clearStop(s);s.launch=new LaunchAction(spec);s.running=false;s.stopping=false;s.resumeSpeed=0;s.fault="";}
    void spawnLaunch(GameplayEngine.Context c,double speed,boolean reverse){var s=state(c.id());if(s.stop!=null&&s.stop.station)return;directionalLaunch(c,s,new LaunchSpec(reverse?"reverse":"continue",speed,null,LaunchConfig.distance(2)),null,c.direction());}
    private org.bukkit.block.Block signRail(GameplayRails.SignView sign){var world=org.bukkit.Bukkit.getWorld(sign.world());if(world==null)return null;var b=world.getBlockAt(sign.x(),sign.y(),sign.z());return GameplayRails.readable(b)?GameplayRails.railFor(b):null;}
    private void directionalLaunch(GameplayEngine.Context c,State s,LaunchSpec spec,GameplayRails.SignView sign,org.bukkit.util.Vector incoming){
        var rail=sign==null?GameplayRails.railAt(c.position()):signRail(sign);Rail.Shape shape=rail!=null&&rail.getBlockData() instanceof Rail data?data.getShape():null;
        var decision=StationDirection.resolve(spec.direction(),shape,sign==null?0:sign.facingX(),sign==null?0:sign.facingZ(),incoming.getX(),incoming.getZ());
        if(decision==StationDirection.Decision.UNAVAILABLE)throw new IllegalArgumentException("STATION_DIRECTION_UNAVAILABLE");
        if(decision==StationDirection.Decision.REVERSE){clearStop(s);s.stop=new Stop(sign,spec,incoming);s.launch=null;s.running=false;s.stopping=false;}
        else beginLaunch(c,s,spec);
    }
    private Stop station(GameplayEngine.Context c,State s,GameplayRails.SignView sign,org.bukkit.util.Vector incoming,boolean activate){
        var spec=StationSpec.parse(sign.lines(),launchForce(),c.speedLimit());String instruction=SignInputs.stationInstruction(sign,incoming);if(instruction==null)return null;
        String direction=instruction.isBlank()?spec.direction():instruction;
        var rail=signRail(sign);var shape=rail!=null&&rail.getBlockData() instanceof Rail data?data.getShape():null;
        var decision=direction.isBlank()?StationDirection.Decision.UNAVAILABLE:StationDirection.resolve(direction,shape,sign.facingX(),sign.facingZ(),incoming.getX(),incoming.getZ());
        boolean center=spec.delay()>0||spec.route()&&instruction.isBlank()||direction.isBlank()||decision!=StationDirection.Decision.CONTINUE;
        if(!center){if(activate)directionalLaunch(c,s,new LaunchSpec(direction,spec.speed(),null,spec.config()),sign,incoming);return null;}
        double offset=SignInputs.centerShift(1,spec.offset(),incoming,sign.facingX(),sign.facingZ());
        var stop=new Stop(sign,spec,GameplayRails.stationTarget(sign,incoming,offset),incoming,instruction);
        if(stop.geometry.isDone()){stop.frame=stop.geometry.join();if(stop.frame!=null){stop.target=stop.frame.center();stop.remaining=c.centerDistance(stop.target);}}
        if(!Double.isFinite(stop.remaining))stop.remaining=0;return stop;
    }
    private String stationRoute(GameplayEngine.Context c,Stop stop){
        if(c.destination().isBlank())return stop.spec.direction().isBlank()?null:stop.spec.direction();
        var graph=network.current();if(graph==null)return null;var frame=stop.frame;if(frame==null)return null;
        var pos=new RailGraphLite.Pos(frame.world(),frame.x(),frame.y(),frame.z());var node=graph.nodes.get(pos);
        if(node==null){var world=org.bukkit.Bukkit.getWorld(frame.world());if(world!=null)plugin.refreshRoutingRail(world.getBlockAt(frame.x(),frame.y(),frame.z()));return null;}
        if(node.destinations().contains(c.destination()))return "AT_DESTINATION";
        if(stop.routePending==null||stop.routeRevision!=graph.revision||!stop.routeDestination.equals(c.destination())){
            stop.routeRevision=graph.revision;stop.routeDestination=c.destination();var destination=c.destination();var ports=RailGraphLite.ports(frame.shape());
            stop.routePending=CompletableFuture.supplyAsync(()->List.of(graph.connection(pos,ports.a(),destination,100000),graph.connection(pos,ports.b(),destination,100000)),compute);
        }
        if(!stop.routePending.isDone())return null;
        var connection=stop.routePending.join().stream().filter(RailGraphLite.Connection::found).filter(r->r.exit()!=null).min(java.util.Comparator.comparingDouble(RailGraphLite.Connection::distance)).orElse(null);
        return connection==null?(stop.spec.direction().isBlank()?null:stop.spec.direction()):connection.exit().name().toLowerCase(Locale.ROOT);
    }
    private static boolean conditionalProperty(GameplayRails.SignView sign){return Set.of("playersenter","playersexit","sound","invincible","pushable").contains(sign.lines().get(2).toLowerCase(Locale.ROOT))&&!Set.of("true","false","yes","no","on","off","1","0").contains(sign.lines().get(3).toLowerCase(Locale.ROOT));}
    private record Junction(GameplayRails.Probe probe,GameplayRails.SignView sign) {}
    private record Navigation(String status,boolean decisionRequired) {}
    private List<Junction> junctions(GameplayEngine.Context c,GameplayRails.Trace trace){
        var out=new ArrayList<Junction>();
        for(var probe:trace.probes())for(var sign:GameplayRails.signs(probe.rail())){
            var h=SignHeader.parse(sign.lines().get(0));
            if(h!=null&&!h.cart()&&Set.of("switcher","tag").contains(type(sign))&&h.active(sign.powerKnown(),sign.powered())
                    &&h.allows(probe.direction().getX(),probe.direction().getZ(),sign.facingX(),sign.facingZ()))out.add(new Junction(probe,sign));
        }return out;
    }
    private double navigationHorizon(GameplayEngine.Context c,GameplayRails.Trace trace){
        for(var j:junctions(c,trace))if(plugin.turnouts.heldShape(c.id(),position(j.probe.rail()))==null)return j.probe.distance();
        return Double.POSITIVE_INFINITY;
    }
    private Navigation navigate(GameplayEngine.Context c,State s,GameplayRails.Trace trace){
        Junction next=null;
        for(var j:junctions(c,trace)){
            var held=plugin.turnouts.heldShape(c.id(),position(j.probe.rail()));
            if(held!=null){if(((Rail)j.probe.rail().getBlockData()).getShape()!=held)return new Navigation("TRACK_CHANGED",true);continue;}
            next=j;break;
        }
        if(next==null)return new Navigation("OK",false);
        var probe=next.probe;var sign=next.sign;var node=position(probe.rail());boolean near=probe.distance()<=1.0;
        plugin.encounterRoutingSign(sign,probe.rail()); // Discover edited/new switchers before the train reaches them.
        var motion=probe.direction();var entry=SwitchRules.exit("continue",0,0,motion.getX(),motion.getZ()).getOppositeFace();
        var rows=SwitchRules.rows(sign);String direction=SwitchRules.matched(rows,c.destination(),c.tags());
        Rail.Shape shape=null;String status="OK";
        if(!direction.isBlank()){
            // Non-default TC statements override destination routing, at this switcher only.
            shape=RailGraphLite.flatShape(entry,SwitchRules.exit(direction,sign.facingX(),sign.facingZ(),motion.getX(),motion.getZ()));
        }else if(!c.destination().isBlank()){
            var graph=network.current();if(graph==null)return new Navigation("SCANNING",near);
            var graphNode=graph.nodes.get(node);
            if(graphNode==null){plugin.refreshRoutingRail(probe.rail());return new Navigation("SCANNING",near);}
            if(graphNode.destinations().contains(c.destination()))direction=SwitchRules.fallback(rows);
            else{
                if(!node.equals(s.decisionNode)||entry!=s.decisionEntry||!s.plannedDestination.equals(c.destination())||s.planRevision!=graph.revision){
                    s.connection=null;s.pending=null;s.decisionNode=node;s.decisionEntry=entry;s.plannedDestination=c.destination();s.planRevision=graph.revision;
                }
                if(s.connection==null){
                    if(s.pending==null){var destination=c.destination();s.pending=CompletableFuture.supplyAsync(()->graph.connection(node,entry,destination,100000),compute);}
                    if(!s.pending.isDone())return new Navigation("PLANNING",near);
                    s.connection=s.pending.join();s.pending=null;
                }
                if(!s.connection.found())status=s.connection.reason();
                else{
                    var connection=s.connection;
                    if(!connection.node().equals(node)||connection.entry()!=entry)return new Navigation("TRACK_CHANGED",near);
                    shape=connection.exit()==null?null:connection.shape();
                }
                // As in TC, a failed destination lookup does not fall through to a default statement.
            }
        }else direction=SwitchRules.fallback(rows);
        if(shape==null&&!direction.isBlank())shape=RailGraphLite.flatShape(entry,SwitchRules.exit(direction,sign.facingX(),sign.facingZ(),motion.getX(),motion.getZ()));
        if(!near)return new Navigation(status,false); // Warm the connection cache; never throw distant points.
        if(shape==null)shape=((Rail)probe.rail().getBlockData()).getShape();
        if(probe.distance()<.01&&((Rail)probe.rail().getBlockData()).getShape()!=shape)return new Navigation("SWITCH_UNDER_TRAIN",true);
        if(!plugin.turnouts.select(c.id(),node,shape,probe.distance()+c.length()))return new Navigation("SWITCH_BUSY",true);
        return new Navigation(status,true);
    }
    private void action(GameplayEngine.Context c,State s,GameplayRails.SignView sign,boolean entering,boolean redstone,org.bukkit.util.Vector inputDirection){
        var lines=sign.lines();String type=type(sign);
        switch(type){
            case "destination"->{plugin.encounterRoutingSign(sign,signRail(sign));String next=DestinationSpec.next(lines.get(2),lines.get(3),c.destination(),c.route(),c.routeIndex(),redstone);if(next!=null)c.destination(next);}
            case "property"->{String key=lines.get(2).toLowerCase(Locale.ROOT),value=lines.get(3);
                if(conditionalProperty(sign)){value=Boolean.toString(SwitchRules.matches(value,c.destination(),c.tags()));if(value.equals(s.propertyValues.get(sign.key())))return;}
                property(c,key,value);s.propertyValues.put(sign.key(),value);
            }
            case "launch","launcher"->{var spec=LaunchSpec.parse(lines,launchForce(),c.modelSpeed(),c.speedLimit());directionalLaunch(c,s,spec,sign,inputDirection);}
            case "station"->{if(!redstone&&s.departedStations.containsKey(sign.key()))return;String instruction=SignInputs.stationInstruction(sign,inputDirection);if(redstone&&instruction!=null&&instruction.isBlank()&&(s.stop!=null||s.launch!=null||!c.stopped()))return;
                if(s.stop==null||!s.stop.key.equals(sign.key())||redstone){var stop=station(c,s,sign,inputDirection,true);if(stop!=null){clearStop(s);s.stop=stop;s.launch=null;s.running=false;s.stopping=false;}}}
            case "announce"->c.announce(GameplayRails.announcement(sign));
            case "eject"->{var eject=EjectSpec.parse(lines,sign.facingX(),sign.facingZ());if(eject.configured())c.eject(eject.offset(),eject.yaw(),eject.pitch(),eject.absolute());else c.eject();}
            case "destroy"->{s.deleted=true;c.destroy();}
            case "spawn"->{ /* Independent redstone/timer action, not a passing-train action. */ }
            case "switcher","tag"->{ /* Destination routing is applied before entering the turnout. */ }
            default->throw new IllegalArgumentException("UNSUPPORTED_SIGN: "+type);
        }
    }
    record Departure(String direction,double speed) {}
    static Departure departure(String line,double fallback){String direction="";double speed=fallback;for(var token:line.trim().toLowerCase(Locale.ROOT).split(" +")){
        if(token.isBlank())continue;String normalized=StationDirection.normalize(token);if(normalized!=null)direction=normalized;else speed=Values.speed(token);
    }return new Departure(direction,speed);}
    private static StationDirection.Decision departureDirection(GameplayEngine.Context c,String direction,double facingX,double facingZ){
        var rail=GameplayRails.railAt(c.position());if(rail==null||!(rail.getBlockData() instanceof Rail data))return StationDirection.Decision.UNAVAILABLE;
        var motion=c.direction();return StationDirection.resolve(direction,data.getShape(),facingX,facingZ,motion.getX(),motion.getZ());
    }
    static String type(GameplayRails.SignView sign){return sign.lines().get(1).toLowerCase(Locale.ROOT).split(" ")[0];}
    void property(GameplayEngine.Context c,String key,String value){var s=state(c.id());switch(key.toLowerCase(Locale.ROOT)){
        case "speed"->beginLaunch(c,s,new LaunchSpec("continue",Values.speed(value),null,LaunchConfig.automatic()));
        case "speedlimit","maxspeed"->c.property("maxspeed",Double.toString(Values.speed(value)));
        case "destination","dest"->c.destination(value.equals("-")?"":value);
        case "tag"->c.tag(value.startsWith("-")?value.substring(1):value,!value.startsWith("-"));
        case "addtag","tags add"->{if(!value.isBlank())c.tag(value,true);}
        case "settag","tags set"->{for(var tag:c.tags())c.tag(tag,false);if(!value.isBlank())c.tag(value,true);}
        case "remtag","removetag","tags remove"->c.tag(value,false);
        case "route"->c.route(Arrays.stream(value.split("[,;]")).filter(v->!v.isBlank()).toList());
        case "clearroute","route clear"->c.route(List.of());
        case "setroute","route set"->c.route(value.isBlank()?List.of():List.of(value));
        case "addroute","route add"->{var route=new ArrayList<>(c.route());if(!value.isBlank())route.add(value);c.route(route);}
        case "remroute","removeroute","route remove","route rem"->c.route(c.route().stream().filter(v->!v.equals(value)).toList());
        default->c.property(key.toLowerCase(Locale.ROOT),value);
    }}
    static RailGraphLite.Pos position(Block b){return new RailGraphLite.Pos(b.getWorld().getName(),b.getX(),b.getY(),b.getZ());}
    public void moved(UUID train,double distance){var s=states.get(train);if(s!=null&&s.stop!=null)s.stop.remaining=Math.max(0,s.stop.remaining-distance);plugin.turnouts.moved(train,distance);}
    public void retired(UUID train){states.remove(train);plugin.turnouts.retired(train);}
    public List<String> sidebar(GameplayEngine.Sidebar train,UUID player,String locale){var s=states.get(train.id());var d=new Dash(train.name(),train.speed(),train.destination(),train.tags(),s==null?"STOPPED":s.dash.status);String lang=plugin.messages.playerLanguage(player,locale);
        return List.of(plugin.messages.text(lang,"sidebar.train",d.name),plugin.messages.text(lang,"sidebar.driver","BergerKiller"),plugin.messages.text(lang,"sidebar.speed",String.format(Locale.ROOT,"%.1f",d.speed*72)),plugin.messages.text(lang,"sidebar.destination",d.destination.isBlank()?"—":d.destination),plugin.messages.text(lang,"sidebar.tags",d.tags.isEmpty()?"—":String.join(", ",d.tags)),plugin.messages.text(lang,"sidebar.state",plugin.messages.text(lang,"state."+d.status)));
    }
}
