package net.skyworld.tcf;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.bukkit.*;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rail;
import net.skyworld.skytrain.GameplayRails;

/** Live blocks are read only on their chunk region. Rail extraction/search uses immutable snapshots. */
final class NetworkScanner {
    private record ChunkKey(String world,int x,int z) {}
    private final TcfPlugin plugin;
    private final ExecutorService compute;
    private final Map<ChunkKey,Map<RailGraphLite.Pos,RailGraphLite.Node>> chunks=new HashMap<>();
    private final ConcurrentMap<ChunkKey,Long> epochs=new ConcurrentHashMap<>();
    private final AtomicLong sequence=new AtomicLong();
    private final AtomicInteger jobs=new AtomicInteger();
    private volatile RailGraphLite graph=new RailGraphLite(0,Map.of());
    NetworkScanner(TcfPlugin plugin,ExecutorService compute){this.plugin=plugin;this.compute=compute;}
    RailGraphLite current(){return jobs.get()==0?graph:null;}
    CompletableFuture<Integer> scan(World world,int cx,int cz){
        var result=new CompletableFuture<Integer>();var key=new ChunkKey(world.getName(),cx,cz);
        long epoch=sequence.incrementAndGet();epochs.put(key,epoch);jobs.incrementAndGet();
        try{Bukkit.getRegionScheduler().run(plugin,world,cx,cz,task->{
            if(!world.isChunkLoaded(cx,cz)){publish(key,epoch,Map.of(),result);return;}
            try{
                var chunk=world.getChunkAt(cx,cz);var snapshot=chunk.getChunkSnapshot(false,false,false);
                var destinations=new HashMap<RailGraphLite.Pos,List<String>>();var junctions=new HashSet<RailGraphLite.Pos>();
                var rules=new HashMap<RailGraphLite.Pos,List<RailGraphLite.Rule>>();
                for(var tile:chunk.getTileEntities())if(tile instanceof Sign sign){
                    var rail=GameplayRails.railFor(sign.getBlock());if(rail==null)continue;
                    var pos=new RailGraphLite.Pos(world.getName(),rail.getX(),rail.getY(),rail.getZ());
                    for(var s:GameplayRails.signs(rail)){
                        var h=SignHeader.parse(s.lines().get(0));if(h==null||h.cart())continue;
                        plugin.observeSign(s,rail);
                        var type=s.lines().get(1).toLowerCase(Locale.ROOT).split(" ")[0];
                        if(type.equals("station")&&Arrays.asList(s.lines().get(3).toLowerCase(Locale.ROOT).split(" +")).contains("route")&&!h.never())junctions.add(pos);
                        if((type.equals("switcher")||type.equals("tag"))&&!h.never()){
                            junctions.add(pos);var direction=SwitchRules.constantDirection(SwitchRules.rows(s));
                            if(h.always()&&!direction.isBlank())rules.computeIfAbsent(pos,k->new ArrayList<>()).add(new RailGraphLite.Rule(direction,s.facingX(),s.facingZ(),h));
                        }
                        if(type.equals("destination")&&!s.lines().get(2).isBlank()){
                            var list=destinations.computeIfAbsent(pos,k->new ArrayList<>());if(!list.contains(s.lines().get(2)))list.add(s.lines().get(2));
                        }
                    }
                }
                int min=world.getMinHeight(),max=world.getMaxHeight();
                compute.execute(()->{
                    try{var nodes=new HashMap<RailGraphLite.Pos,RailGraphLite.Node>();
                        for(int x=0;x<16;x++)for(int z=0;z<16;z++)for(int y=min;y<max;y++)if(snapshot.getBlockType(x,y,z).name().endsWith("RAIL")&&snapshot.getBlockData(x,y,z) instanceof Rail rail){
                            var pos=new RailGraphLite.Pos(key.world,(cx<<4)+x,y,(cz<<4)+z);nodes.put(pos,new RailGraphLite.Node(rail.getShape(),junctions.contains(pos),destinations.getOrDefault(pos,List.of()),rules.getOrDefault(pos,List.of())));
                        }publish(key,epoch,nodes,result);
                    }catch(RuntimeException ex){fail(result,ex);}
                });
            }catch(RuntimeException ex){fail(result,ex);}
        });}catch(RuntimeException ex){fail(result,ex);}return result;
    }
    private synchronized void fail(CompletableFuture<Integer> result,Throwable ex){graph=new RailGraphLite(sequence.get(),Map.of());jobs.decrementAndGet();result.completeExceptionally(ex);plugin.getLogger().warning("RailGraphLite scan rejected: "+ex.getMessage());}
    private synchronized void publish(ChunkKey key,long epoch,Map<RailGraphLite.Pos,RailGraphLite.Node> nodes,CompletableFuture<Integer> result){
        if(Objects.equals(epochs.get(key),epoch)){
            chunks.put(key,Map.copyOf(nodes));var all=new HashMap<RailGraphLite.Pos,RailGraphLite.Node>();chunks.values().forEach(all::putAll);
            graph=new RailGraphLite(sequence.get(),all);
        }
        jobs.decrementAndGet();result.complete(nodes.size());
    }
    void unload(World world,int x,int z){
        var key=new ChunkKey(world.getName(),x,z);long epoch=sequence.incrementAndGet();epochs.put(key,epoch);jobs.incrementAndGet();
        try{compute.execute(()->publish(key,epoch,Map.of(),new CompletableFuture<>()));}catch(RejectedExecutionException ignored){jobs.decrementAndGet();}
    }
}
