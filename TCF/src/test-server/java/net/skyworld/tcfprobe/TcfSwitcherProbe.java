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

/** Independent real-entity fixtures for TC priority, local point actuation and destroy transparency. */
public final class TcfSwitcherProbe extends JavaPlugin {
    private static final class Case {int row,base,phase;UUID id;volatile double x=6.5,z;volatile boolean secondChanged,passed;}
    private final List<Case> cases=new CopyOnWriteArrayList<>();private GameplayEngine engine;private Plugin tcf,stf;private World world;private volatile boolean done;private int polls;private boolean graphProved;
    public void onEnable(){engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},40);}
    private void rail(int x,int z,Rail.Shape shape){world.getBlockAt(x,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(x,-60,z);b.setType(Material.RAIL,false);var data=(Rail)b.getBlockData();data.setShape(shape);b.setBlockData(data,false);}
    private void sign(int x,int z,BlockFace face,String type,String third,String fourth){var b=world.getBlockAt(x,-61,z);b.setType(Material.OAK_WALL_SIGN,false);var wall=(WallSign)b.getBlockData();wall.setFacing(face);b.setBlockData(wall,false);var s=(Sign)b.getState();s.setLine(0,"[+train]");s.setLine(1,type);s.setLine(2,third);s.setLine(3,fourth);s.update(true,false);}
    private void prepare(){var ready=new ArrayList<CompletableFuture<Void>>();
        for(int row=0;row<4;row++)for(int cx=0;cx<6;cx++)for(int rz=0;rz<3;rz++){
            int r=row,x=cx,z=row*3+16+rz,base=264+48*row;var future=new CompletableFuture<Void>();ready.add(future);
            world.getChunkAtAsync(x,z).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,z,task->{try{
                chunk.addPluginChunkTicket(this);
                if(z==r*3+16)for(int rx=Math.max(1,x*16);rx<=Math.min(90,x*16+15);rx++)rail(rx,base,Rail.Shape.EAST_WEST);
                if(x==1||x==3)for(int az=Math.max(base+1,z*16);az<=Math.min(base+24,z*16+15);az++)rail(x==1?24:48,az,Rail.Shape.NORTH_SOUTH);
                if(x==1&&z==r*3+16)sign(24,base-1,BlockFace.NORTH,"switcher","south: default","south: express");
                if(x==3&&z==r*3+16)sign(48,base-1,BlockFace.NORTH,"switcher","","");
                if(x==1&&z==r*3+16+2){sign(25,base+24,BlockFace.EAST,"destination","Tag"+r,"");sign(23,base+24,BlockFace.WEST,"station","0","");}
                if(x==3&&z==r*3+16+2){sign(49,base+24,BlockFace.EAST,"destination","Branch"+r,"");sign(47,base+24,BlockFace.WEST,"station","0","");}
                if(r==1&&x==2&&z==r*3+16)sign(40,base-1,BlockFace.NORTH,"destroy","","");
                future.complete(null);
            }catch(Throwable ex){future.completeExceptionally(ex);}}));
        }
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,error)->{
            if(error!=null){fail(error);return;}
            Bukkit.getGlobalRegionScheduler().run(this,t->{Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train reroute");Bukkit.getGlobalRegionScheduler().runDelayed(this,g->spawn(),100);});
        });
    }
    private void spawn(){var spawns=new ArrayList<CompletableFuture<Void>>();for(int row=0;row<4;row++){
        int r=row,base=264+48*row;var ready=new CompletableFuture<Void>();spawns.add(ready);
        Bukkit.getRegionScheduler().run(this,new Location(world,6,-60,base),task->{try{var test=new Case();test.row=r;test.base=base;test.z=base+.5;test.id=engine.spawn(tcf,"switcher-proof-"+r+"-"+UUID.randomUUID().toString().substring(0,5),new Location(world,6.5,-59.9375,base+.5),new Vector(1,0,0),1);cases.add(test);
            Bukkit.getRegionScheduler().runAtFixedRate(this,new Location(world,48,-60,base),t->{if(done||test.passed){t.cancel();return;}var shape=((Rail)world.getBlockAt(48,-60,base).getBlockData()).getShape();if(shape!=Rail.Shape.EAST_WEST){if(test.row!=2||test.x<46.5){fail(new AssertionError("Distant second switch changed for case "+r+" at leader x="+test.x));t.cancel();return;}test.secondChanged=true;}},1,1);ready.complete(null);
        }catch(Throwable ex){ready.completeExceptionally(ex);}});
    }CompletableFuture.allOf(spawns.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{if(e!=null)fail(e);else poll();});}
    private void seed(UUID id)throws Exception{var f=stf.getClass().getDeclaredField("manager");f.setAccessible(true);var manager=f.get(stf);var m=manager.getClass().getDeclaredMethod("train",UUID.class);m.setAccessible(true);var train=m.invoke(manager,id);m=train.getClass().getDeclaredMethod("seedCurrentSpeed",double.class);m.setAccessible(true);m.invoke(train,.35);}
    private void proveDestroyGraph()throws Exception{
        var f=tcf.getClass().getDeclaredField("scanner");f.setAccessible(true);var scanner=f.get(tcf);var m=scanner.getClass().getDeclaredMethod("current");m.setAccessible(true);var graph=m.invoke(scanner);if(graph==null)return;
        var loader=tcf.getClass().getClassLoader();var posType=Class.forName("net.skyworld.tcf.RailGraphLite$Pos",true,loader);var ctor=posType.getDeclaredConstructor(String.class,int.class,int.class,int.class);ctor.setAccessible(true);var pos=ctor.newInstance(world.getName(),24,-60,312);
        m=graph.getClass().getDeclaredMethod("plan",posType,BlockFace.class,String.class,int.class);m.setAccessible(true);var plan=m.invoke(graph,pos,BlockFace.WEST,"Branch1",100000);m=plan.getClass().getDeclaredMethod("found");m.setAccessible(true);require((boolean)m.invoke(plan),"Destroy incorrectly blocked graph discovery to a destination beyond it");graphProved=true;getLogger().info("TCF_SWITCHER PASS graph: destination beyond an active destroy remains connected");
    }
    private static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{
        if(done){task.cancel();return;}if(++polls>600){fail(new AssertionError("Switcher timeout: "+cases.stream().map(c->c.row+":"+c.x+","+c.z).toList()));task.cancel();return;}
        try{if(!graphProved)proveDestroyGraph();}catch(Throwable ex){fail(ex);return;}
        for(var test:cases)if(!test.passed){
            if(test.row==1&&test.phase>0&&engine.trains().stream().noneMatch(t->t.id().equals(test.id))){require(test.x>39,"Destroy removed a train before reaching its rail: "+test.x);pass(test,"destination route ignored destroy during discovery; destroy executes on actual entry without throwing the second switch");continue;}
            engine.submit(tcf,test.id,c->{try{
                test.x=c.position().getX();test.z=c.position().getZ();
                if(test.phase==0){c.destination(test.row==3?"":"Branch"+test.row);if(test.row==0)c.tag("express",true);c.coast();seed(c.id());test.phase=1;return;}
                if(polls%50==0)getLogger().info("TCF_SWITCHER progress "+test.row+" "+test.x+","+test.z+" speed="+c.speed());
                if(test.row==1){if(test.x>38)require(c.speed()>.05,"Destroy caused a premature route/braking hold");return;}
                int terminal=test.row==2?48:24;
                if(Math.abs(test.x-(terminal+.5))<.15&&Math.abs(test.z-(test.base+24.5))<.15&&c.stopped()){
                    if(test.row==2)require(test.secondChanged,"Second switch never selected its own destination exit");else require(!test.secondChanged,"Tag/default branch changed an unrelated downstream switch");
                    pass(test,test.row==0?"matching bare tag beats destination and an earlier default":test.row==2?"destination beats default; each switch changes only on local approach":"default applies when no destination or matching tag exists");
                }
            }catch(Throwable ex){fail(ex);}});
        }
        if(graphProved&&cases.size()==4&&cases.stream().allMatch(c->c.passed)){done=true;getLogger().info("TCF_SWITCHER ALL PASS");task.cancel();}
    },10,2);}
    private void pass(Case c,String detail){c.passed=true;getLogger().info("TCF_SWITCHER PASS "+c.row+": "+detail);}
    private void fail(Throwable error){if(done)return;done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_SWITCHER FAIL",error);}
}
