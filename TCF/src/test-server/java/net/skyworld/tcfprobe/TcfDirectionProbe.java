package net.skyworld.tcfprobe;

import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.block.Sign;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.api.GameplayEngine;

/** Five real-entity cases: four station words plus native launcher line layout. */
public final class TcfDirectionProbe extends JavaPlugin {
    private static final List<String> WORDS=List.of("left","right","forward","backward","launch-backward");
    private final Map<UUID,String> cases=new ConcurrentHashMap<>();
    private final Set<UUID> passed=ConcurrentHashMap.newKeySet();
    private GameplayEngine engine;private Plugin tcf;private World world;private volatile boolean done;private int polls;
    public void onEnable(){engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},40);}
    private void prepare(){
        var ready=new ArrayList<CompletableFuture<Void>>();
        for(int row=0;row<WORDS.size();row++)for(int cx=0;cx<8;cx++){
            int r=row,x=cx,z=8+16*row;var future=new CompletableFuture<Void>();ready.add(future);
            world.getChunkAtAsync(x,row).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,r,task->{
                try{chunk.addPluginChunkTicket(this);
                    for(int rx=Math.max(1,x*16);rx<=Math.min(120,x*16+15);rx++){world.getBlockAt(rx,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,z);b.setType(Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);b.setBlockData(rail,false);}
                    if(x==4){boolean north=r<2;var b=world.getBlockAt(64,-61,z+(north?-1:1));b.setType(Material.OAK_WALL_SIGN,false);var wall=(WallSign)b.getBlockData();wall.setFacing(north?BlockFace.NORTH:BlockFace.SOUTH);b.setBlockData(wall,false);var sign=(Sign)b.getState();sign.setLine(0,"[+train]");sign.setLine(1,r==4?"launch":"station");sign.setLine(2,r==4?"0.2":"1s");sign.setLine(3,r==4?"backward":WORDS.get(r));sign.update(true,false);}
                    future.complete(null);
                }catch(Throwable ex){future.completeExceptionally(ex);}
            }));
        }
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,error)->{
            if(error!=null){fail(error);return;}var spawns=new ArrayList<CompletableFuture<Void>>();
            for(int row=0;row<WORDS.size();row++){int r=row,z=8+16*row;var spawned=new CompletableFuture<Void>();spawns.add(spawned);Bukkit.getRegionScheduler().run(this,new Location(world,64,-60,z),task->{try{var id=engine.spawn(tcf,"dir-"+WORDS.get(r)+"-"+UUID.randomUUID().toString().substring(0,5),new Location(world,64.5,-59.9375,z+.5),new Vector(1,0,0),1);cases.put(id,WORDS.get(r));spawned.complete(null);}catch(Throwable ex){spawned.completeExceptionally(ex);}});}
            CompletableFuture.allOf(spawns.toArray(CompletableFuture[]::new)).whenComplete((ignored,ex)->{if(ex!=null)fail(ex);else poll();});
        });
    }
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{
        if(done){task.cancel();return;}if(++polls>100){fail(new AssertionError("Direction timeout; passed="+passed.size()+" of "+cases.size()));task.cancel();return;}
        for(var entry:cases.entrySet())if(!passed.contains(entry.getKey())){
            engine.submit(tcf,entry.getKey(),c->{String word=entry.getValue();boolean east=word.equals("left")||word.equals("forward");double x=c.position().getX(),dx=c.direction().getX();
                if(polls%10==0)getLogger().info("TCF_DIRECTION progress "+word+" x="+x+" speed="+c.speed()+" cap="+c.speedLimit()+" free="+freeRolling(c.id()));
                if(c.speed()>.01&&(east?x>64.8:x<64.2)&&freeRolling(c.id())){
                    if(east?dx<.9:dx>-.9){fail(new AssertionError(word+" departed the wrong way: "+dx));return;}
                    if(passed.add(c.id()))getLogger().info("TCF_DIRECTION PASS "+word+" -> "+(east?"EAST":"WEST")+" x="+x);
                }
            });
        }
        if(passed.size()==WORDS.size()){done=true;getLogger().info("TCF_DIRECTION ALL PASS: sign-relative station left/right, incoming-travel forward/backward, native launcher layout, and every action releases back to free rolling");task.cancel();}
    },10,5);}
    private boolean freeRolling(UUID id){try{
        var stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");var field=stf.getClass().getDeclaredField("manager");field.setAccessible(true);var manager=field.get(stf);
        var method=manager.getClass().getDeclaredMethod("train",UUID.class);method.setAccessible(true);var train=method.invoke(manager,id);var free=train.getClass().getDeclaredField("tcFreeRolling");free.setAccessible(true);return free.getBoolean(train);
    }catch(Exception ex){fail(ex);return false;}}
    private void fail(Throwable error){done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_DIRECTION FAIL",error);}
}
