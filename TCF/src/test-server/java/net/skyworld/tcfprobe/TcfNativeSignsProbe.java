package net.skyworld.tcfprobe;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.api.GameplayEngine;

/** Disposable actual-consist tests for native station and launcher actions. */
public final class TcfNativeSignsProbe extends JavaPlugin {
    private GameplayEngine engine;private Plugin tcf;private World world;private int polls;private boolean done;
    private static final class Case {int row,phase;UUID id;long dock;boolean passed;double minimum=1;}
    private final List<Case> cases=new CopyOnWriteArrayList<>();
    public void onEnable(){engine=Bukkit.getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},60);}
    private void sign(int x,int z,String header,String action,String third,String fourth){var b=world.getBlockAt(x,-61,z);b.setType(Material.OAK_WALL_SIGN,false);var data=(WallSign)b.getBlockData();data.setFacing(BlockFace.SOUTH);b.setBlockData(data,false);var s=(Sign)b.getState();s.setLine(0,header);s.setLine(1,action);s.setLine(2,third);s.setLine(3,fourth);s.update(true,false);}
    private void prepare(){var ready=new ArrayList<CompletableFuture<Void>>();for(int row=0;row<5;row++)for(int cx=0;cx<8;cx++){int r=row,x=cx,z=520+16*r;var f=new CompletableFuture<Void>();ready.add(f);world.getChunkAtAsync(cx,z>>4).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,z>>4,t->{try{chunk.addPluginChunkTicket(this);for(int rx=Math.max(1,x*16);rx<=Math.min(120,x*16+15);rx++){world.getBlockAt(rx,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,z);b.setType(Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);b.setBlockData(rail,false);}if(x==2){switch(r){case 0->sign(40,z+1,"[+train]","station 2m 4l","1s","continue max");case 1->{sign(40,z+1,"[+train]","station 4l","0","route max");sign(36,z+1,"[+train]","destination","West","");}case 2->{sign(40,z+1,"[train]","station 4l","0","");world.getBlockAt(41,-61,z+1).setType(Material.REDSTONE_BLOCK,false);}case 3->{sign(40,z+1,"[train]","station","5s","continue max");world.getBlockAt(40,-62,z+1).setType(Material.REDSTONE_BLOCK,false);}case 4->sign(40,z+1,"[+train]","launch 20tl","0.2 +0.1","backward");}}f.complete(null);}catch(Throwable ex){f.completeExceptionally(ex);}}));}
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{if(e!=null){fail(e);return;}Bukkit.getGlobalRegionScheduler().run(this,t->{Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train reroute");for(int row=0;row<5;row++){int r=row,z=520+16*r;Bukkit.getRegionScheduler().runDelayed(this,new Location(world,34,-60,z),task->{try{var c=new Case();c.row=r;c.id=engine.spawn(tcf,"native-proof-"+r,new Location(world,34.5,-59.9375,z+.5),new Vector(1,0,0),3);cases.add(c);Bukkit.getGlobalRegionScheduler().runDelayed(this,a->Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train start native-proof-"+r+" 0.3"),20);}catch(Throwable ex){fail(ex);}},80);}poll();});});
    }
    private void pass(Case test,String message){test.passed=true;getLogger().info("TCF_NATIVE PASS "+test.row+": "+message);}
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{if(done){task.cancel();return;}if(++polls>220){fail(new AssertionError("Timeout "+cases.stream().map(c->c.row+":"+c.phase+":"+c.passed).toList()));return;}for(var test:cases)if(!test.passed)engine.submit(tcf,test.id,c->{try{double x=c.center().getX(),speed=c.speed();if(polls%20==0)getLogger().info("TCF_NATIVE row="+test.row+" center="+x+" speed="+speed+" phase="+test.phase);switch(test.row){
            case 0->{if(test.phase==0&&c.stopped()&&Math.abs(x-38.5)<.15){test.dock=System.nanoTime();test.phase=1;}if(test.phase==1&&x>42){if(System.nanoTime()-test.dock<700_000_000L)throw new AssertionError("Missing dwell");pass(test,"3-car centre, signed station offset, one-second dwell and 4-block linear launch");}}
            case 1->{if(test.phase==0&&c.stopped()&&Math.abs(x-40.5)<.15){test.dock=System.nanoTime();test.phase=1;}if(test.phase==1&&System.nanoTime()-test.dock>500_000_000L){if(!c.stopped())throw new AssertionError("Route station without destination must wait");c.destination("West");test.phase=2;}if(test.phase==2&&x<34&&c.direction().getX()<0)pass(test,"route station holds without destination then computes reverse departure");}
            case 2->{if(x>37&&x<43)test.minimum=Math.min(test.minimum,speed);if(x>46){if(test.minimum<.01)throw new AssertionError("Same-direction side-power station unexpectedly stopped");pass(test,"one-side redstone launches directly without centering or stop");}}
            case 3->{if(test.phase==0&&c.stopped()&&Math.abs(x-40.5)<.15){test.dock=System.nanoTime();test.phase=1;Bukkit.getRegionScheduler().run(this,new Location(world,40,-62,569),a->world.getBlockAt(40,-62,569).setType(Material.AIR,false));}if(test.phase==1&&System.nanoTime()-test.dock>500_000_000L){c.velocity(.2);c.coast();test.phase=2;}if(test.phase==2&&x>44){if(System.nanoTime()-test.dock>4_000_000_000L)throw new AssertionError("Power-off did not cancel dwell");pass(test,"power-off cancels five-second station action and restores free motion");}}
            case 4->{if(c.direction().getX()<0&&x<32&&Math.abs(c.speedLimit()-.2)<1e-8&&speed>.15)pass(test,"20-tick reverse launch, delayed lower speed limit and energy release");}
        }}catch(Throwable ex){fail(ex);}});if(cases.size()==5&&cases.stream().allMatch(c->c.passed)){done=true;getLogger().info("TCF_NATIVE ALL PASS");task.cancel();}},10,5);}
    private void fail(Throwable error){done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_NATIVE FAIL",error);}
}
