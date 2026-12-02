package net.skyworld.tcfprobe;

import java.util.*;
import java.util.concurrent.*;
import java.lang.reflect.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.api.GameplayEngine;

/** Test-only reflection drives the actual player-push handler; production TCF uses only its API. */
public final class TcfPushProbe extends JavaPlugin {
    private GameplayEngine engine;private Plugin tcf,stf;private World world;private UUID train;private List<UUID> members;
    private Map<UUID,Location> initial;private long arrived;private int polls;private boolean done,pushed;
    public void onEnable(){engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},40);}
    private void prepare(){if(engine.trains().stream().anyMatch(t->t.name().equals("Push-Test")))Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"st remove Push-Test");var futures=new ArrayList<CompletableFuture<Void>>();for(int cx=0;cx<3;cx++)for(int cz=8;cz<10;cz++){int x=cx,z=cz;var ready=new CompletableFuture<Void>();futures.add(ready);world.getChunkAtAsync(x,z).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,z,t->{try{chunk.addPluginChunkTicket(this);int rz=z==8?136:152;for(int rx=Math.max(1,x*16);rx<=Math.min(40,x*16+15);rx++){world.getBlockAt(rx,-61,rz).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,rz);b.setType(Material.RAIL,false);var r=(Rail)b.getBlockData();r.setShape(Rail.Shape.EAST_WEST);b.setBlockData(r,false);}if(x==0&&z==8){var b=world.getBlockAt(8,-61,137);b.setType(Material.OAK_WALL_SIGN,false);var d=(WallSign)b.getBlockData();d.setFacing(BlockFace.SOUTH);b.setBlockData(d,false);var s=(Sign)b.getState();s.setLine(0,"[+train]");s.setLine(1,"station");s.setLine(2,"10s");s.setLine(3,"continue");s.update(true,false);}ready.complete(null);}catch(Throwable e){ready.completeExceptionally(e);}}));}
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{if(e!=null){fail(e);return;}Bukkit.getRegionScheduler().run(this,new Location(world,16,-60,136),t->{try{train=engine.spawn(tcf,"Push-Test",new Location(world,16.5,-59.9375,136.5),new Vector(1,0,0),3);Bukkit.getRegionScheduler().run(this,new Location(world,4,-60,152),s->world.spawn(new Location(world,4.5,-59.9375,152.5),Minecart.class));Bukkit.getGlobalRegionScheduler().runDelayed(this,p->poll(),40);}catch(Throwable error){fail(error);}});});
    }
    private Object managedTrain()throws Exception{var field=stf.getClass().getDeclaredField("manager");field.setAccessible(true);var manager=field.get(stf);var method=manager.getClass().getDeclaredMethod("train",UUID.class);method.setAccessible(true);return method.invoke(manager,train);}
    private void push(GameplayEngine.Context c,Vector direction)throws Exception{
        var field=stf.getClass().getDeclaredField("manager");field.setAccessible(true);var manager=field.get(stf);var target=managedTrain();
        var player=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class<?>[]{Player.class},(p,m,a)->switch(m.getName()){case "getVelocity"->direction.clone().multiply(.2);case "getLocation"->c.leader().getLocation().subtract(direction);case "getUniqueId"->UUID.randomUUID();default->null;});
        var method=manager.getClass().getDeclaredMethod("applyPlayerPush",target.getClass(),Minecart.class,Player.class);method.setAccessible(true);method.invoke(manager,target,c.leader(),player);
    }
    @SuppressWarnings("unchecked") private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{if(done){task.cancel();return;}if(++polls>200){fail(new AssertionError("Push/station timeout"));task.cancel();return;}
        var view=engine.trains().stream().filter(v->v.id().equals(train)).findFirst().orElse(null);if(view==null||!view.controlled())return;
        if(!pushed){if(engine.trains().stream().noneMatch(v->v.members()==1&&v.controlled())){fail(new AssertionError("Normal single minecart was not automatically registered/adopted"));return;}pushed=true;engine.submit(tcf,train,c->{try{var target=managedTrain();var method=target.getClass().getDeclaredMethod("members");method.setAccessible(true);members=List.copyOf((List<UUID>)method.invoke(target));initial=new HashMap<>();for(var id:members)initial.put(id,Bukkit.getEntity(id).getLocation());push(c,new Vector(-1,0,0));getLogger().info("TCF_PUSH applied reverse player push to three-cart consist without /train claim/start");}catch(Throwable e){fail(e);}});return;}
        engine.submit(tcf,train,c->{try{
            if(members==null)return;var target=managedTrain();var method=target.getClass().getDeclaredMethod("members");method.setAccessible(true);if(!members.equals(method.invoke(target)))throw new AssertionError("Member UUID order changed");
            double previous=Double.POSITIVE_INFINITY;for(var id:members){var location=Bukkit.getEntity(id).getLocation();if(location.getX()>=previous-.5)throw new AssertionError("Physical cart order inverted");previous=location.getX();if(polls<5&&location.distance(initial.get(id))>2)throw new AssertionError("Push caused a formation relocation");}
            double x=c.center().getX();if(polls%10==0)getLogger().info("TCF_PUSH x="+x+" speed="+c.speed()+" dwell="+(arrived==0?0:(System.nanoTime()-arrived)/1e9));
            if(Math.abs(x-8.5)<.15&&c.stopped()){
                if(arrived==0){arrived=System.nanoTime();var direction=c.direction();push(c,new Vector(1,0,0));if(direction.dot(c.direction())<.9)throw new AssertionError("A push reversed a waiting station train");getLogger().info("TCF_PUSH station stopped; verifying the full 10-second wait");}
            }else if(arrived!=0&&x<8.2){double waited=(System.nanoTime()-arrived)/1e9;if(waited<9.4)throw new AssertionError("Station departed early: "+waited);done=true;getLogger().info("TCF_PUSH PASS: free single-cart adoption; reverse player push preserves member UUIDs and physical order; [+train]/station/10s/continue stops a pushed consist, resists pushes during dwell, waits ten seconds and relaunches without railway authority");}
        }catch(Throwable e){fail(e);}});
    },5,5);}
    private void fail(Throwable e){done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_PUSH FAIL",e);}
}
