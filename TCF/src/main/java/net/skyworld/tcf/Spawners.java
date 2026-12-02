package net.skyworld.tcf;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.GameplayRails;

/** Independent, region-owned spawn timers. Redstone-off never spawns; occupied track is retried later. */
final class Spawners {
    private final TcfPlugin plugin;
    private final Set<String> active=ConcurrentHashMap.newKeySet();
    private final Map<String,String> statuses=new ConcurrentHashMap<>();
    private final Map<String,Long> notices=new ConcurrentHashMap<>();
    List<String> statuses(){return statuses.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e->e.getKey()+": "+e.getValue()).toList();}
    Spawners(TcfPlugin plugin){this.plugin=plugin;}
    void observe(GameplayRails.SignView initial,Block rail){
        if(!active.add(initial.key()))return;
        Boolean[] previous={null};long[] next={0};boolean[] pulseActive={false};SpawnSpec[] lastSpec={null};
        Bukkit.getRegionScheduler().runAtFixedRate(plugin,rail.getLocation(),task->{
            if(!rail.getWorld().isChunkLoaded(rail.getX()>>4,rail.getZ()>>4)){task.cancel();active.remove(initial.key());return;}
            var sign=GameplayRails.signs(rail).stream().filter(s->s.key().equals(initial.key())).findFirst().orElse(null);
            if(sign==null||!Operations.type(sign).equals("spawn")){task.cancel();active.remove(initial.key());return;}
            try{
                var h=SignHeader.parse(sign.lines().get(0));if(h==null){task.cancel();active.remove(initial.key());return;}
                var spec=SpawnSpec.parse(sign.lines());double interval=spec.interval();
                boolean edge=SpawnSpec.trigger(h,sign.powerKnown(),sign.powered(),previous[0]);
                if((h.rising()||h.falling())&&previous[0]!=null&&sign.powerKnown()&&previous[0]!=sign.powered())pulseActive[0]=edge;
                if(lastSpec[0]==null||lastSpec[0].interval()!=interval)next[0]=0;lastSpec[0]=spec;
                if(sign.powerKnown()||h.always())previous[0]=sign.powered();
                long now=System.nanoTime();boolean timer=interval>0&&(h.rising()||h.falling()?pulseActive[0]:h.active(sign.powerKnown(),sign.powered()))&&now>=next[0];
                if(!edge&&!timer){statuses.putIfAbsent(sign.key(),h.active(sign.powerKnown(),sign.powered())?"WAIT_TRIGGER":"WAIT_POWER");return;}
                next[0]=now+(long)(Math.max(interval,.05)*1_000_000_000L);
                var direction=GameplayRails.direction(rail,new Vector(sign.facingZ(),0,-sign.facingX()));
                boolean a=h.allows(direction.getX(),direction.getZ(),sign.facingX(),sign.facingZ()),b=h.allows(-direction.getX(),-direction.getZ(),sign.facingX(),sign.facingZ());boolean centered=true;
                if(a!=b){if(b)direction.multiply(-1);centered=false;}
                else{var face=Math.abs(direction.getX())>Math.abs(direction.getZ())?(direction.getX()>0?org.bukkit.block.BlockFace.EAST:org.bukkit.block.BlockFace.WEST):(direction.getZ()>0?org.bukkit.block.BlockFace.SOUTH:org.bukkit.block.BlockFace.NORTH);
                    boolean pa=SignInputs.powered(sign,face),pb=SignInputs.powered(sign,face.getOppositeFace());if(pa!=pb){if(pb)direction.multiply(-1);centered=false;}}
                var id=spawn(sign,rail,spec,direction,centered);
                statuses.put(sign.key(),"SPAWNED "+id+" ("+spec.members()+")");claimWhenReady(id,spec.speed(),spec.reverse(),rail,sign.key(),0);
            }catch(IllegalArgumentException|IllegalStateException ex){next[0]=System.nanoTime()+(long)(Math.max(lastSpec[0]==null?1:lastSpec[0].interval(),.05)*1_000_000_000L);report(initial.key(),rail,ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());}
        },1,1);
    }
    private UUID spawn(GameplayRails.SignView sign,Block rail,SpawnSpec spec,Vector direction,boolean centered){
        double span=plugin.engine.spawnSpacing()*(spec.members()-1);boolean middle=spec.center()==SpawnSpec.Center.MIDDLE||spec.center()==SpawnSpec.Center.AUTO&&centered;
        double shift=middle?span*.5:spec.center()==SpawnSpec.Center.LEFT?0:span;String name="tcf-"+UUID.randomUUID().toString().substring(0,8);IllegalArgumentException failure=null;
        for(double headShift:new java.util.LinkedHashSet<>(middle?List.of(shift,span):List.of(shift)))for(int flip:new int[]{1,-1}){
            var facing=direction.clone().multiply(flip);var head=GameplayRails.walk(rail.getLocation().add(.5,.0625,.5),facing,headShift);if(head==null)continue;
            try{return plugin.engine.spawn(plugin,name,head,facing,spec.members());}catch(IllegalArgumentException ex){if(!Set.of("SPAWN_TRACK_TOO_SHORT","SPAWN_REGION_BOUNDARY").contains(ex.getMessage()))throw ex;failure=ex;}
        }throw failure==null?new IllegalArgumentException("SPAWN_TRACK_TOO_SHORT"):failure;
    }
    void prepareSpawned(UUID id,Block rail){claimWhenReady(id,0,false,rail,"command:"+id,0);}
    private void claimWhenReady(UUID id,double speed,boolean reverse,Block rail,String key,int attempt){
        plugin.engine.claim(plugin,id).whenComplete((result,error)->{
            if(!plugin.isEnabled())return;
            if(error!=null){report(key,rail,error.getMessage());return;}
            if(result.equals("CLAIMED")){if(speed>0)plugin.engine.submit(plugin,id,c->plugin.operations.spawnLaunch(c,speed,reverse));return;}
            if(attempt<16&&Set.of("PROTECTION_HOLD","TIMS_HOLD","PHYSICAL_NOT_READY","STOP_FIRST").contains(result))Bukkit.getRegionScheduler().runDelayed(plugin,rail.getLocation(),t->claimWhenReady(id,speed,reverse,rail,key,attempt+1),10);
            else report(key,rail,"SPAWNED_BUT_"+result);
        });
    }
    private void report(String key,Block rail,String reason){
        statuses.put(key,reason);long now=System.nanoTime();Long last=notices.get(key+reason);if(last!=null&&now-last<10_000_000_000L)return;notices.put(key+reason,now);
        plugin.getLogger().warning("Spawner "+key+": "+reason);
        var location=rail.getLocation();for(var player:Bukkit.getOnlinePlayers())player.getScheduler().run(plugin,t->{if(player.getWorld().equals(location.getWorld())&&player.getLocation().distanceSquared(location)<=1024)plugin.messages.send(player,"spawn.failed",key,reason);},()->{});
    }
}
