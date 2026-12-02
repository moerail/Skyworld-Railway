package net.skyworld.tcfprobe;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import net.skyworld.skytrain.api.GameplayEngine;

/** Real spawn placement and reverse/timer regression, only in a disposable world. */
public final class TcfSpawnMatrixProbe extends JavaPlugin {
    private GameplayEngine engine;private Plugin tcf;private World world;private int polls;private boolean done;
    private final Set<Integer> passed=ConcurrentHashMap.newKeySet();private final Set<UUID> removed=ConcurrentHashMap.newKeySet();private long firstRemoval;
    public void onEnable(){engine=Bukkit.getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},60);}
    private void prepare(){var ready=new ArrayList<CompletableFuture<Void>>();for(int row=0;row<5;row++)for(int cx=0;cx<6;cx++){int r=row,x=cx,z=808+16*r;var f=new CompletableFuture<Void>();ready.add(f);world.getChunkAtAsync(cx,z>>4).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,z>>4,t->{try{chunk.addPluginChunkTicket(this);for(int rx=Math.max(1,x*16);rx<=Math.min(94,x*16+15);rx++){world.getBlockAt(rx,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,z);b.setType(Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);b.setBlockData(rail,false);}if(x==2){var b=world.getBlockAt(40,-61,z+1);b.setType(Material.OAK_WALL_SIGN,false);var wall=(WallSign)b.getBlockData();wall.setFacing(BlockFace.SOUTH);b.setBlockData(wall,false);var s=(Sign)b.getState();s.setLine(0,"[+train]");s.setLine(1,r==3?"spawn -0.2":r==4?"spawn 00:00.5 0":"spawn");s.setLine(2,switch(r){case 0->"[mmm]";case 1->"[mmm";case 2->"mmm]";default->"mmm";});s.setLine(3,"");s.update(true,false);}f.complete(null);}catch(Throwable ex){f.completeExceptionally(ex);}}));}CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{if(e!=null){fail(e);return;}Bukkit.getGlobalRegionScheduler().run(this,t->{Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train reroute");poll();});});}
    private void pass(int row,String message){if(passed.add(row))getLogger().info("TCF_SPAWN_MATRIX PASS "+row+": "+message);}
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{if(done){task.cancel();return;}if(++polls>120){fail(new AssertionError("Timeout; passed="+passed));return;}for(var train:engine.trains())if(train.controlled()&&train.name().startsWith("tcf-")&&!removed.contains(train.id()))engine.submit(tcf,train.id(),c->{try{int row=(int)Math.round((c.center().getZ()-808.5)/16);if(row<0||row>4||passed.contains(row))return;double x=c.center().getX();if(row<3){double expected=40.5+(row==1?engine.spawnSpacing():row==2?-engine.spawnSpacing():0);if(!c.stopped()||Math.abs(x-expected)>.05)throw new AssertionError("Wrong placement row="+row+" center="+x+" expected="+expected);pass(row,"native bracket placement; three carts initially stationary");}else if(row==3&&x<36&&c.direction().getX()<0&&c.speed()>.1)pass(row,"negative spawn velocity reverses after placement and launches");else if(row==4){if(removed.isEmpty()){removed.add(c.id());firstRemoval=System.nanoTime();c.destroy();}else{if(System.nanoTime()-firstRemoval>1_500_000_000L)throw new AssertionError("Subsecond spawner retry was too slow");pass(row,"time-before-speed syntax and half-second occupied-track retry");}}}catch(Throwable ex){fail(ex);}});if(passed.size()==5){done=true;getLogger().info("TCF_SPAWN_MATRIX ALL PASS");task.cancel();}},10,2);}
    private void fail(Throwable error){done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_SPAWN_MATRIX FAIL",error);}
}
