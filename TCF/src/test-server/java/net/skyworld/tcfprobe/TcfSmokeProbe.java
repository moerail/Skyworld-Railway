package net.skyworld.tcfprobe;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.bukkit.*;
import org.bukkit.block.Sign;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import net.skyworld.skytrain.api.GameplayEngine;

/** Only packaged for the isolated test world. Never included in the distributable plugin. */
public final class TcfSmokeProbe extends JavaPlugin {
    private GameplayEngine engine;private Plugin tcf;private World world;private UUID train;
    private final AtomicBoolean claimed=new AtomicBoolean(),claiming=new AtomicBoolean(),started=new AtomicBoolean();
    private final AtomicBoolean stationStopped=new AtomicBoolean(),stationLeft=new AtomicBoolean(),tagged=new AtomicBoolean();
    private int polls;private final AtomicBoolean sampled=new AtomicBoolean();private volatile boolean complete;
    private UUID branch;private final AtomicBoolean branchClaimed=new AtomicBoolean(),branchStarting=new AtomicBoolean(),branchDone=new AtomicBoolean(),straightDone=new AtomicBoolean();
    public void onEnable(){
        engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=getServer().getPluginManager().getPlugin("TrainCartFolia");
        if(engine==null||tcf==null||!tcf.isEnabled())throw new IllegalStateException("Missing STF/TCF");
        Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},80);
    }
    private void prepare(){
        // Only this probe's own two named fixture trains, in the isolated test installation.
        for(String name:List.of("TCF-Demo","TCF-Branch"))if(engine.trains().stream().anyMatch(v->v.name().equals(name)))Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"st remove "+name);
        var ready=new ArrayList<CompletableFuture<Void>>();
        for(int cx=0;cx<=6;cx++){int x=cx;var done=new CompletableFuture<Void>();ready.add(done);
            world.getChunkAtAsync(cx,0).whenComplete((chunk,error)->{
                if(error!=null){done.completeExceptionally(error);return;}
                Bukkit.getRegionScheduler().run(this,world,x,0,task->{
                    try{chunk.addPluginChunkTicket(this);clearFixtureCarts(chunk);
                        for(int rx=Math.max(1,x*16);rx<=Math.min(100,x*16+15);rx++){
                            world.getBlockAt(rx,-61,8).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,8);b.setType(Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);b.setBlockData(rail,false);
                        }
                        if(x==0)sign(10,9,BlockFace.SOUTH,"property","tag","smoke-tested");
                        if(x==1)sign(30,9,BlockFace.SOUTH,"station","1","continue 0.4");
                        if(x==5){sign(80,9,BlockFace.SOUTH,"destination","terminal","");sign(80,7,BlockFace.NORTH,"station","0","");}
                        done.complete(null);
                    }catch(Throwable e){done.completeExceptionally(e);}
                });
            });
        }
        for(int cx=0;cx<=4;cx++)for(int cz=1;cz<=2;cz++){
            int x=cx,z=cz;var done=new CompletableFuture<Void>();ready.add(done);
            world.getChunkAtAsync(x,z).whenComplete((chunk,error)->{if(error!=null){done.completeExceptionally(error);return;}
                Bukkit.getRegionScheduler().run(this,world,x,z,task->{try{chunk.addPluginChunkTicket(this);clearFixtureCarts(chunk);
                    if(z==1)for(int rx=Math.max(1,x*16);rx<=Math.min(64,x*16+15);rx++)rail(rx,24,Rail.Shape.EAST_WEST);
                    if(x==2)for(int rz=Math.max(25,z*16);rz<=Math.min(44,z*16+15);rz++)rail(32,rz,Rail.Shape.NORTH_SOUTH);
                    if(x==2&&z==1)sign(32,23,BlockFace.NORTH,"switcher","","");
                    if(x==2&&z==2){sign(33,40,BlockFace.EAST,"destination","branch","");sign(31,40,BlockFace.WEST,"station","0","");}
                    done.complete(null);
                }catch(Throwable e){done.completeExceptionally(e);}});
            });
        }
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{
            if(e!=null){fail(e);return;}
            Bukkit.getGlobalRegionScheduler().run(this,t->Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train reroute"));
            Bukkit.getRegionScheduler().runDelayed(this,new Location(world,6,-60,8),t->{
                try{train=engine.spawn(tcf,"TCF-Demo",new Location(world,6.5,-59.9375,8.5),new org.bukkit.util.Vector(1,0,0),3);
                    Bukkit.getRegionScheduler().run(this,new Location(world,6,-60,24),bt->{try{branch=engine.spawn(tcf,"TCF-Branch",new Location(world,6.5,-59.9375,24.5),new org.bukkit.util.Vector(1,0,0),3);poll();}catch(Throwable error){fail(error);}});
                }catch(Throwable error){fail(error);}
            },100);
        });
    }
    private void clearFixtureCarts(Chunk chunk){int removed=0;for(var e:chunk.getEntities())if(e instanceof org.bukkit.entity.Minecart){var l=e.getLocation();if(Math.abs(l.getZ()-8.5)<1||Math.abs(l.getZ()-24.5)<1||Math.abs(l.getX()-32.5)<1&&l.getZ()>=24&&l.getZ()<=42){e.remove();removed++;}}if(removed>0)getLogger().info("TCF_SMOKE cleared "+removed+" old fixture carts in chunk "+chunk.getX()+","+chunk.getZ());}
    private void rail(int x,int z,Rail.Shape shape){world.getBlockAt(x,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(x,-60,z);b.setType(Material.RAIL,false);var data=(Rail)b.getBlockData();data.setShape(shape);b.setBlockData(data,false);}
    private void sign(int x,int z,BlockFace facing,String action,String third,String fourth){
        var block=world.getBlockAt(x,-61,z);block.setType(Material.OAK_WALL_SIGN,false);var data=(WallSign)block.getBlockData();data.setFacing(facing);block.setBlockData(data,false);
        var sign=(Sign)block.getState();sign.setLine(0,"[+train]");sign.setLine(1,action);sign.setLine(2,third);sign.setLine(3,fourth);sign.update(true,false);
    }
    private void poll(){
        Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{
            if(complete){task.cancel();return;}
            if(++polls>180){task.cancel();fail(new AssertionError("Timed out: stationStopped="+stationStopped+", left="+stationLeft+", tag="+tagged));return;}
            if(!branchClaimed.get()){engine.claim(tcf,branch).thenAccept(r->{if(r.equals("CLAIMED"))branchClaimed.set(true);});}
            else if(branchStarting.compareAndSet(false,true)){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"tcf destination TCF-Branch branch");Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"tcf start TCF-Branch 0.4");}
            else if(!branchDone.get())engine.submit(tcf,branch,c->{var l=c.center();if(polls%10==0)getLogger().info("TCF_SMOKE branch="+l.getX()+","+l.getZ()+" speed="+c.speed());if(Math.abs(l.getX()-32.5)<.3&&Math.abs(l.getZ()-40.5)<.3&&c.stopped()){branchDone.set(true);getLogger().info("TCF_SMOKE branch PASS: destination search selected vanilla switcher, consist traversed curve and held at branch terminal");}});
            if(branchDone.get()&&straightDone.get()){complete=true;getLogger().info("TCF_SMOKE ALL PASS");task.cancel();return;}
            if(!claimed.get()){
                if(claiming.compareAndSet(false,true))engine.claim(tcf,train).whenComplete((r,e)->{claiming.set(false);if(e!=null){fail(e);return;}if("CLAIMED".equals(r))claimed.set(true);else getLogger().info("TCF_SMOKE claim="+r);});return;
            }
            if(started.compareAndSet(false,true)){
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"tcf destination TCF-Demo terminal");Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"tcf start TCF-Demo 0.4");
            }
            if(!sampled.compareAndSet(false,true))return;
            engine.submit(tcf,train,c->{
                double x=c.center().getX();double speed=c.speed();tagged.set(c.tags().contains("smoke-tested"));
                if(Math.abs(x-30.5)<.3&&c.stopped())stationStopped.set(true);
                if(stationStopped.get()&&x>34)stationLeft.set(true);
                if(polls%10==0)getLogger().info("TCF_SMOKE position="+x+" frame="+c.position().getX()+" speed="+speed+" destination="+c.destination()+" tags="+c.tags());
                if(Math.abs(x-80.5)<.3&&c.stopped()){
                    if(!stationStopped.get()||!stationLeft.get()||!tagged.get()){fail(new AssertionError("Missing station/dwell/tag evidence"));return;}
                    if(straightDone.compareAndSet(false,true))getLogger().info("TCF_SMOKE straight PASS: 3-car consist, property tag, asynchronous destination route, station braking/dwell/relaunch, terminal hold");
                }
            }).whenComplete((r,e)->{sampled.set(false);if(e!=null)fail(e);});
        },10,10);
    }
    private void fail(Throwable e){complete=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_SMOKE FAIL",e);}
}
