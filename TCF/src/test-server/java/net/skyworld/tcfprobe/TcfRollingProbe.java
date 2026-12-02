package net.skyworld.tcfprobe;

import java.util.*;
import java.util.concurrent.*;
import java.lang.reflect.*;
import org.bukkit.*;
import org.bukkit.block.data.Rail;
import org.bukkit.block.data.Powerable;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.api.GameplayEngine;

/** Test-only handler invocation and instrumentation; all cart/world work stays on owning regions. */
public final class TcfRollingProbe extends JavaPlugin {
    private static final List<String> NAMES=List.of("coast-push","boost","brake","rest","bumper-east","bumper-west","mixed");
    private static final class Case {UUID id;String name;long started;int stage;double speed,x;List<UUID> members;boolean passed;}
    private final List<Case> cases=new CopyOnWriteArrayList<>();
    private GameplayEngine engine;private Plugin tcf,stf;private World world;private volatile boolean done;private int polls;
    public void onEnable(){engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},40);}
    private void prepare(){var ready=new ArrayList<CompletableFuture<Void>>();
        for(int row=0;row<NAMES.size();row++)for(int cx=0;cx<6;cx++){
            int r=row,x=cx,z=8+16*row;var future=new CompletableFuture<Void>();ready.add(future);
            world.getChunkAtAsync(x,row).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,r,task->{try{
                chunk.addPluginChunkTicket(this);
                for(int rx=Math.max(1,x*16);rx<=Math.min(94,x*16+15);rx++){
                    world.getBlockAt(rx,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,z);
                    boolean power=r>=1&&r<=5||r==6&&rx==48;
                    b.setType(power?Material.POWERED_RAIL:Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);
                    if(rail instanceof Powerable p)p.setPowered(r!=2);b.setBlockData(rail,false);
                }
                future.complete(null);
            }catch(Throwable ex){future.completeExceptionally(ex);}}));
        }
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,error)->{
            if(error!=null){fail(error);return;}var spawns=new ArrayList<CompletableFuture<Void>>();
            for(int row=0;row<NAMES.size();row++){int r=row,z=8+16*row;var spawned=new CompletableFuture<Void>();spawns.add(spawned);
                double start=r==4||r==5?16.5:48.5;
                Bukkit.getRegionScheduler().run(this,new Location(world,start,-60,z),task->{try{
                    var c=new Case();c.name=NAMES.get(r);c.id=engine.spawn(tcf,"rolling-"+c.name+"-"+UUID.randomUUID().toString().substring(0,5),new Location(world,start,-59.9375,z+.5),new Vector(1,0,0),r==0||r==6?3:1);cases.add(c);spawned.complete(null);
                }catch(Throwable ex){spawned.completeExceptionally(ex);}});
            }
            CompletableFuture.allOf(spawns.toArray(CompletableFuture[]::new)).whenComplete((ignored,ex)->{if(ex!=null)fail(ex);else poll();});
        });
    }
    private Object managed(UUID id)throws Exception{var field=stf.getClass().getDeclaredField("manager");field.setAccessible(true);var manager=field.get(stf);var method=manager.getClass().getDeclaredMethod("train",UUID.class);method.setAccessible(true);return method.invoke(manager,id);}
    private double speed(UUID id)throws Exception{var train=managed(id);var method=train.getClass().getDeclaredMethod("currentSpeed");method.setAccessible(true);return (double)method.invoke(train);}
    private void seed(UUID id,double value)throws Exception{var train=managed(id);var method=train.getClass().getDeclaredMethod("seedCurrentSpeed",double.class);method.setAccessible(true);method.invoke(train,value);}
    @SuppressWarnings("unchecked") private List<UUID> members(UUID id)throws Exception{var train=managed(id);var method=train.getClass().getDeclaredMethod("members");method.setAccessible(true);return List.copyOf((List<UUID>)method.invoke(train));}
    private void push(GameplayEngine.Context c,Vector direction)throws Exception{
        var field=stf.getClass().getDeclaredField("manager");field.setAccessible(true);var manager=field.get(stf);var target=managed(c.id());
        var player=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class<?>[]{Player.class},(p,m,a)->switch(m.getName()){case "getVelocity"->direction.clone().multiply(.2);case "getLocation"->c.leader().getLocation().subtract(direction);case "getUniqueId"->UUID.randomUUID();default->null;});
        var method=manager.getClass().getDeclaredMethod("applyPlayerPush",target.getClass(),Minecart.class,Player.class);method.setAccessible(true);method.invoke(manager,target,c.leader(),player);
    }
    private static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{
        if(done){task.cancel();return;}if(++polls>600){fail(new AssertionError("Rolling timeout"));task.cancel();return;}
        if(polls<30)return;
        for(var test:cases)if(!test.passed)engine.submit(tcf,test.id,c->{try{
            long tick=Bukkit.getCurrentTick();
            if(test.stage==0){c.coast();test.members=members(c.id());
                if(test.name.equals("bumper-east"))world.getBlockAt(15,-60,c.position().getBlockZ()).setType(Material.STONE,false);
                if(test.name.equals("bumper-west"))world.getBlockAt(17,-60,c.position().getBlockZ()).setType(Material.STONE,false);
                if(test.name.equals("coast-push"))push(c,new Vector(1,0,0));
                else if(Set.of("boost","brake","mixed").contains(test.name))seed(c.id(),test.name.equals("brake")?.2:.1);
                test.speed=speed(c.id());test.x=c.position().getX();test.started=tick;test.stage=1;return;
            }
            require(test.members.equals(members(c.id())),"Member order changed: "+test.name);
            double v=speed(c.id());long dt=tick-test.started;
            if(test.name.equals("coast-push")){
                if(test.stage==1&&dt>=10){require(v>0&&v<test.speed-.001,"Push became cruise instead of coasting: "+v+" initial="+test.speed);require(c.position().getX()>test.x+.5,"Pushed consist did not move");push(c,new Vector(1,0,0));require(speed(c.id())>v+.001,"Push while already moving was ignored");test.stage=2;test.started=tick;}
                else if(test.stage==2&&dt>=5){push(c,new Vector(-1,0,0));require(speed(c.id())<v-.001,"Opposing push did not reduce momentum");require(c.direction().getX()>.9,"Opposing push flipped moving consist");test.stage=3;test.started=tick;test.speed=speed(c.id());}
                else if(test.stage==3&&dt>=140){require(c.position().getX()>64.5&&v>test.speed*.6,"Cross-chunk coasting lost momentum: x="+c.position().getX()+" speed="+v+" initial="+test.speed);pass(test,"three-cart free coast across chunk boundary, repeat moving push, opposing push reduces momentum; stable member order");}
            }else if(test.name.equals("mixed")&&dt>=3){require(v>.14&&v<.18,"Powered rail applied to whole train instead of one of three carts: "+v);pass(test,"one powered cart contributes one third of the train boost: "+v);}
            else if(dt>=10)switch(test.name){
                case "boost"->{require(v>.3,"Powered rails did not incrementally boost: "+v);pass(test,"powered incremental acceleration "+v);}
                case "brake"->{require(v<.001,"Unpowered rail failed to brake to rest: "+v);pass(test,"unpowered rail braking to rest");}
                case "rest"->{require(v<.001&&Math.abs(c.position().getX()-test.x)<.01,"Open powered rail launched a resting cart");pass(test,"open powered rail remains at rest");}
                case "bumper-east"->{require(c.position().getX()>test.x+.3&&c.direction().getX()>.9,"Rear bumper failed to launch east: x="+c.position().getX()+" start="+test.x+" speed="+v);pass(test,"rear-block rest launch east");}
                case "bumper-west"->{require(c.position().getX()<test.x-.3&&c.direction().getX()<-.9,"Front bumper failed to launch west: x="+c.position().getX()+" start="+test.x+" speed="+v);pass(test,"front-block rest launch west");}
            }
        }catch(Throwable ex){fail(ex);}});
        if(cases.size()==NAMES.size()&&cases.stream().allMatch(c->c.passed)){done=true;getLogger().info("TCF_ROLLING ALL PASS");task.cancel();}
    },10,1);}
    private void pass(Case c,String detail){c.passed=true;getLogger().info("TCF_ROLLING PASS "+c.name+": "+detail);}
    private void fail(Throwable error){if(done)return;done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_ROLLING FAIL",error);}
}
