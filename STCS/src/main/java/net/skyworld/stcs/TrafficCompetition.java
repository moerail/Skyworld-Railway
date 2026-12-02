package net.skyworld.stcs;

import java.util.*;
import net.skyworld.sta.api.v11.TrafficCompetitionService.*;

/** Deterministic arbitration over physical cells. Body evidence is never cleared here. */
final class TrafficCompetition {
    record Train(UUID id,UUID lease,String name,Set<String> demand,Set<String> body,Set<String> reserved,
            boolean healthy,boolean stopped,boolean released,boolean exitSafe){
        Train{demand=Set.copyOf(demand);body=Set.copyOf(body);reserved=Set.copyOf(reserved);}
    }
    static final class Batch {
        final UUID id=UUID.randomUUID();final long generation;long revision;List<UUID> order;
        final Map<UUID,UUID> leases=new LinkedHashMap<>();final Map<UUID,String> names=new HashMap<>();
        final Map<UUID,Set<String>> demands=new HashMap<>();final Set<String> region;
        final Set<UUID> released=new HashSet<>(),cleared=new HashSet<>(),late=new LinkedHashSet<>();
        long since=-1;UUID active;boolean entered,proof;String phase="STOPPING",reason="等待整组连续停稳";
        Batch(long generation,long revision,List<Train> trains,Set<String> region){this.generation=generation;this.revision=revision;this.region=Set.copyOf(region);
            order=trains.stream().map(Train::id).toList();trains.forEach(this::remember);}
        void remember(Train t){leases.put(t.id,t.lease);names.put(t.id,t.name);demands.put(t.id,t.demand);}
    }
    final Map<UUID,Batch> groups=new LinkedHashMap<>();
    private final Map<UUID,Long> stoppedSince=new HashMap<>();
    private long generation;
    final long stopMillis;
    TrafficCompetition(long stopMillis){if(stopMillis<1000||stopMillis>60000)throw new IllegalArgumentException("competition stop seconds must be 1..60");this.stopMillis=stopMillis;}
    static long configuredStop(org.bukkit.configuration.ConfigurationSection config){
        Object value=config.get("ma.competition.stop-seconds",5);if(!(value instanceof Number n)||!Double.isFinite(n.doubleValue())||n.doubleValue()<1||n.doubleValue()>60)
            throw new IllegalArgumentException("ma.competition.stop-seconds must be a number in 1..60");return Math.round(n.doubleValue()*1000);
    }
    static boolean intersects(Set<String> a,Set<String> b){return !Collections.disjoint(a,b);}
    void tick(long now,long revision,boolean available,Collection<Train> vehicles,Map<UUID,Set<String>> allBodies,Map<UUID,Set<String>> allReservations){
        var fleet=new LinkedHashMap<UUID,Train>();for(var t:vehicles){fleet.put(t.id,t);if(t.healthy&&t.stopped)stoppedSince.putIfAbsent(t.id,now);else stoppedSince.remove(t.id);}
        stoppedSince.keySet().retainAll(fleet.keySet());
        for(var b:groups.values()){
            if(b.phase.equals("COMPLETE"))continue;
            // Join only the waiting gate, never the immutable current batch.
            for(var t:fleet.values())if(!b.leases.containsKey(t.id)&&intersects(t.demand,b.region)){
                b.late.add(t.id);b.remember(t);
            }
            if(b.revision!=revision){b.phase="BLOCKED";b.reason="GRAPH_CHANGED：需管理员停车核查后取消本组";continue;}
            b.proof=available&&b.leases.entrySet().stream().filter(e->!b.cleared.contains(e.getKey())).allMatch(e->{var t=fleet.get(e.getKey());return t!=null&&t.healthy&&e.getValue().equals(t.lease);});
            if(!b.proof){b.since=-1;b.reason="等待新鲜完整观测、原控制权与保护状态";continue;}
            if(b.phase.equals("BLOCKED"))continue;
            if(b.phase.equals("STOPPING")){
                if(b.order.stream().filter(id->!b.cleared.contains(id)).anyMatch(id->!fleet.get(id).stopped)){b.since=-1;b.reason="等待整组连续停稳";continue;}
                if(b.since<0)b.since=now;
                if(now-b.since<stopMillis)continue;
                if(allBodies.values().stream().anyMatch(c->intersects(c,b.region))){b.phase="BLOCKED";b.reason="BODY_IN_ZONE：车身已进入竞争区域，不能仅靠撤销预约解消";continue;}
                b.order=b.order.stream().sorted(Comparator.comparingLong((UUID id)->stoppedSince.getOrDefault(id,Long.MAX_VALUE)).thenComparing(UUID::toString)).toList();
                b.phase="RELEASING";b.reason="等待本批与迟到列车撤回旧MA并确认";
            }
            if(b.phase.equals("RELEASING")&&b.leases.keySet().stream().filter(id->!b.cleared.contains(id)).allMatch(id->b.released.contains(id)&&fleet.get(id).released)){
                b.phase="RUNNING";b.reason="按最早停车顺序逐车放行";
            }
            if(!b.phase.equals("RUNNING"))continue;
            if(b.active!=null){
                var t=fleet.get(b.active);
                if(intersects(t.body,b.region))b.entered=true;
                if(b.entered&&!intersects(t.body,b.region)&&!intersects(t.reserved,b.region)){
                    b.cleared.add(b.active);b.active=null;b.entered=false;b.reason="前车整列及预约出清，检查下一辆";
                }
            }
            if(b.active==null){
                if(b.order.stream().allMatch(b.cleared::contains)){b.phase="COMPLETE";b.reason="本批全部出清，解除迟到列车准入限制";continue;}
                if(b.late.stream().filter(id->!b.cleared.contains(id)).anyMatch(id->!b.released.contains(id)||!fleet.get(id).released)){b.reason="等待迟到列车停稳并撤回冲突预约";continue;}
                // Stable FIFO; a physically obstructed head is reported, never silently overtaken.
                UUID head=b.order.stream().filter(id->!b.cleared.contains(id)).findFirst().orElseThrow();var t=fleet.get(head);
                boolean blocked=allBodies.entrySet().stream().anyMatch(e->!e.getKey().equals(head)&&intersects(t.demand,e.getValue()))
                    ||allReservations.entrySet().stream().anyMatch(e->!e.getKey().equals(head)&&intersects(t.demand,e.getValue()));
                if(!t.stopped||!t.exitSafe||blocked){b.reason="队首等待：出口空间／完整通路／其他列车占用或预约未确认";continue;}
                b.active=head;b.reason="队首已获区域准入，仍须重新申请正式MA";
            }
        }
        if(!available)return;
        // A wait-for cycle is required; ordinary queues and normal station dwell are not deadlocks.
        var candidates=fleet.values().stream().filter(t->t.healthy&&!member(t.id)&&!t.released).limit(64).toList();
        Map<UUID,Set<UUID>> waits=new LinkedHashMap<>();
        for(var a:candidates){var edges=new LinkedHashSet<UUID>();for(var b:candidates)if(!a.id.equals(b.id)&&intersects(a.demand,b.reserved))edges.add(b.id);waits.put(a.id,edges);}
        Set<UUID> visited=new HashSet<>();
        for(var t:candidates){if(visited.contains(t.id))continue;var component=new LinkedHashSet<UUID>();
            if(groups.values().stream().filter(b->!b.phase.equals("COMPLETE")).count()>=32)break;
            for(var other:candidates)if(reaches(waits,t.id,other.id,new HashSet<>())&&reaches(waits,other.id,t.id,new HashSet<>()))component.add(other.id);
            if(component.size()<2)continue;visited.addAll(component);
            var region=new HashSet<String>();for(UUID a:component)for(UUID b:component)if(!a.equals(b)){var shared=new HashSet<>(fleet.get(a).demand);shared.retainAll(fleet.get(b).demand);region.addAll(shared);}
            if(region.isEmpty()||groups.values().stream().anyMatch(b->!b.phase.equals("COMPLETE")&&(intersects(region,b.region)||b.demands.values().stream().anyMatch(d->intersects(region,d)))))continue;
            var order=component.stream().map(fleet::get).sorted(Comparator.comparingLong((Train a)->stoppedSince.getOrDefault(a.id,Long.MAX_VALUE)).thenComparing(a->a.id.toString())).toList();
            var batch=new Batch(++generation,revision,order,region);groups.put(batch.id,batch);
        }
        // Bounded history, retaining every active safety gate.
        if(groups.size()>32)groups.entrySet().removeIf(e->groups.size()>32&&e.getValue().phase.equals("COMPLETE"));
    }
    private static boolean reaches(Map<UUID,Set<UUID>> graph,UUID from,UUID to,Set<UUID> seen){if(from.equals(to))return true;if(!seen.add(from))return false;return graph.getOrDefault(from,Set.of()).stream().anyMatch(n->reaches(graph,n,to,seen));}
    boolean member(UUID train){return groups.values().stream().anyMatch(b->!b.phase.equals("COMPLETE")&&b.leases.containsKey(train));}
    /** Only call after the normal STCS confirmed-destruction/explicit-clearance proof. */
    void clearedRecord(UUID train){for(var b:groups.values())if(b.leases.containsKey(train)){
        b.cleared.add(train);b.released.add(train);if(train.equals(b.active)){b.active=null;b.entered=false;}
    }}
    String action(Batch b,UUID train){
        if(b.phase.equals("COMPLETE")||b.cleared.contains(train))return "CLEAR";
        if(b.phase.equals("BLOCKED")||!b.proof)return "HOLD";
        if(b.phase.equals("STOPPING"))return "STOP";
        if(!b.released.contains(train))return "RELEASE";
        return b.phase.equals("RUNNING")&&train.equals(b.active)?"RUN":"WAIT";
    }
    boolean mayRun(UUID train){return groups.values().stream().filter(b->!b.phase.equals("COMPLETE")&&b.leases.containsKey(train)).allMatch(b->action(b,train).equals("RUN")||action(b,train).equals("CLEAR"));}
    Set<String> gates(UUID train){var cells=new HashSet<String>();for(var b:groups.values())if(!b.phase.equals("COMPLETE")&&!Objects.equals(b.active,train)){
        cells.addAll(b.region);if(b.active!=null)cells.addAll(b.demands.get(b.active));
    }return cells;}
    String acknowledge(UUID id,long generation,UUID train,UUID lease,boolean stoppedAndReleased){
        var b=groups.get(id);if(b==null||b.generation!=generation||!Objects.equals(b.leases.get(train),lease))return "STALE_GROUP";
        if(!action(b,train).equals("RELEASE")&&!b.released.contains(train))return "NOT_RELEASING";
        if(!stoppedAndReleased)return "WAITING_RELEASE_PROOF";b.released.add(train);return "ACKNOWLEDGED";
    }
    List<Group> views(long now){return groups.values().stream().map(b->{var members=new ArrayList<Member>();
        for(UUID id:b.leases.keySet())members.add(new Member(id,b.leases.get(id),b.names.get(id),b.order.indexOf(id)+1,action(b,id),b.released.contains(id),b.cleared.contains(id),b.late.contains(id)));
        return new Group(b.id,b.generation,b.revision,b.phase,b.reason,b.since<0?0:Math.max(0,now-b.since),stopMillis,b.active,(int)b.order.stream().filter(b.cleared::contains).count(),b.order.size(),members);
    }).toList();}
}
