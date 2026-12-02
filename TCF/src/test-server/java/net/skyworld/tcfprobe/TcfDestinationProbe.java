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

/** Real-cart regression for destination metadata, advisory failures and live graph recovery. */
public final class TcfDestinationProbe extends JavaPlugin {
    private static final class Case {int row,phase;UUID id;boolean passed;double lastSpeed;}
    private final List<Case> cases=new CopyOnWriteArrayList<>();private GameplayEngine engine;private Plugin tcf,stf;private World world;private volatile boolean done;private int polls;
    public void onEnable(){engine=getServer().getServicesManager().load(GameplayEngine.class);tcf=Bukkit.getPluginManager().getPlugin("TrainCartFolia");stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");Bukkit.getGlobalRegionScheduler().runDelayed(this,t->{world=Bukkit.getWorlds().getFirst();prepare();},40);}
    private void sign(int x,int z,BlockFace face,String type,String third,String fourth){
        var b=world.getBlockAt(x,-61,z);b.setType(Material.OAK_WALL_SIGN,false);var wall=(WallSign)b.getBlockData();wall.setFacing(face);b.setBlockData(wall,false);var s=(Sign)b.getState();s.setLine(0,"[+train]");s.setLine(1,type);s.setLine(2,third);s.setLine(3,fourth);s.update(true,false);
    }
    private void prepare(){var ready=new ArrayList<CompletableFuture<Void>>();
        for(int row=0;row<4;row++)for(int cx=0;cx<6;cx++){
            int r=row,x=cx,z=136+16*row;var future=new CompletableFuture<Void>();ready.add(future);
            world.getChunkAtAsync(x,row+8).thenAccept(chunk->Bukkit.getRegionScheduler().run(this,world,x,r+8,task->{try{
                chunk.addPluginChunkTicket(this);
                for(int rx=Math.max(1,x*16);rx<=Math.min(94,x*16+15);rx++){world.getBlockAt(rx,-61,z).setType(Material.STONE,false);var b=world.getBlockAt(rx,-60,z);b.setType(Material.RAIL,false);var rail=(Rail)b.getBlockData();rail.setShape(Rail.Shape.EAST_WEST);b.setBlockData(rail,false);}
                if(x==1){sign(20,z+1,BlockFace.SOUTH,"destination",r==1?"Here":"Start",r==0||r==3?"Missing":"");if(r==3)sign(20,z-1,BlockFace.NORTH,"station","0","");if(r==2){sign(20,z-1,BlockFace.NORTH,"switcher","","");sign(28,z-1,BlockFace.NORTH,"switcher","","");}}
                future.complete(null);
            }catch(Throwable ex){future.completeExceptionally(ex);}}));
        }
        CompletableFuture.allOf(ready.toArray(CompletableFuture[]::new)).whenComplete((v,error)->{
            if(error!=null){fail(error);return;}var spawns=new ArrayList<CompletableFuture<Void>>();
            for(int row=0;row<4;row++){int r=row,z=136+16*row;var spawned=new CompletableFuture<Void>();spawns.add(spawned);double x=r==3?20.5:16.5;
                Bukkit.getRegionScheduler().run(this,new Location(world,x,-60,z),task->{try{var c=new Case();c.row=r;c.id=engine.spawn(tcf,"destination-proof-"+r+"-"+UUID.randomUUID().toString().substring(0,5),new Location(world,x,-59.9375,z+.5),new Vector(1,0,0),1);cases.add(c);spawned.complete(null);}catch(Throwable ex){spawned.completeExceptionally(ex);}});
            }
            CompletableFuture.allOf(spawns.toArray(CompletableFuture[]::new)).whenComplete((ignored,ex)->{if(ex!=null)fail(ex);else poll();});
        });
    }
    private Object managed(UUID id)throws Exception{var f=stf.getClass().getDeclaredField("manager");f.setAccessible(true);var manager=f.get(stf);var m=manager.getClass().getDeclaredMethod("train",UUID.class);m.setAccessible(true);return m.invoke(manager,id);}
    private void seed(UUID id,double speed)throws Exception{var train=managed(id);var m=train.getClass().getDeclaredMethod("seedCurrentSpeed",double.class);m.setAccessible(true);m.invoke(train,speed);}
    private Object operation(String method,UUID id)throws Exception{var f=tcf.getClass().getDeclaredField("operations");f.setAccessible(true);var operations=f.get(tcf);var m=operations.getClass().getDeclaredMethod(method,UUID.class);m.setAccessible(true);return m.invoke(operations,id);}
    private static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    private void poll(){Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,task->{
        if(done){task.cancel();return;}if(++polls>300){fail(new AssertionError("Destination timeout; phases="+cases.stream().map(c->c.row+":"+c.phase).toList()));task.cancel();return;}
        if(polls<10)return;
        for(var test:cases)if(!test.passed)engine.submit(tcf,test.id,c->{try{
            if(test.phase==0){
                if(test.row==3){test.phase=1;return;}
                c.destination(test.row==1?"Here":test.row==2?"Repair":"");c.coast();seed(c.id(),.2);test.phase=1;return;
            }
            double x=c.position().getX();String status=(String)operation("status",c.id());
            if(test.row==3){if(polls<30)return;require(c.stopped()&&Math.abs(x-20.5)<.1,"Unknown destination bypassed station hold");require(status.equals("STATION_HOLD")&&!(boolean)operation("permitsPlayerPush",c.id()),"Station hold must retain control");pass(test,"missing destination does not override station hold");return;}
            if(x<21.3)return;
            if(test.row==0){require(c.destination().equals("Missing"),"Fourth-line next destination was not applied");require(c.speed()>.12&&Set.of("COASTING","DESTINATION_UNKNOWN").contains(status),"Missing next destination braked the train: "+c.speed()+" "+status);require((boolean)operation("permitsPlayerPush",c.id()),"Warning locked manual pushes");pass(test,"unknown next destination preserves plain-track momentum and push permission");}
            else if(test.row==1){require(c.destination().equals("Here"),"Blank fourth line cleared the destination");require(c.speed()>.12,"Named marker braked the train");pass(test,"blank fourth line retains destination and motion");}
            else if(test.phase==1){if(c.speed()<=.12||!repairReason().equals("DESTINATION_UNKNOWN"))return;test.phase=2;test.lastSpeed=c.speed();
                Bukkit.getRegionScheduler().run(this,new Location(world,50,-61,168),t->{sign(50,169,BlockFace.SOUTH,"destination","Repair","");Bukkit.getGlobalRegionScheduler().run(this,g->Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"train reroute"));});
            }else if(test.phase==2&&x>25){
                if(status.equals("DESTINATION_UNKNOWN")||!repairReason().equals("OK"))return;
                require(!status.equals("NO_ROUTE")&&c.speed()>.1,"Failed plan did not recover after graph update: "+status+" speed="+c.speed());require(c.destination().equals("Repair"),"Recovery lost destination");pass(test,"new destination plus reroute invalidates failed plan and recovers while rolling");
            }
        }catch(Throwable ex){fail(ex);}});
        if(cases.size()==4&&cases.stream().allMatch(c->c.passed)){done=true;getLogger().info("TCF_DESTINATION ALL PASS");task.cancel();}
    },10,2);}
    private String repairReason()throws Exception{
        var f=tcf.getClass().getDeclaredField("scanner");f.setAccessible(true);var scanner=f.get(tcf);var m=scanner.getClass().getDeclaredMethod("current");m.setAccessible(true);var graph=m.invoke(scanner);if(graph==null)return "SCANNING";
        var posType=Class.forName("net.skyworld.tcf.RailGraphLite$Pos",true,tcf.getClass().getClassLoader());var ctor=posType.getDeclaredConstructor(String.class,int.class,int.class,int.class);ctor.setAccessible(true);var pos=ctor.newInstance(world.getName(),28,-60,168);
        m=graph.getClass().getDeclaredMethod("connection",posType,BlockFace.class,String.class,int.class);m.setAccessible(true);var connection=m.invoke(graph,pos,BlockFace.WEST,"Repair",100000);m=connection.getClass().getDeclaredMethod("reason");m.setAccessible(true);return (String)m.invoke(connection);
    }
    private void pass(Case c,String detail){c.passed=true;getLogger().info("TCF_DESTINATION PASS "+c.row+": "+detail);}
    private void fail(Throwable error){if(done)return;done=true;getLogger().log(java.util.logging.Level.SEVERE,"TCF_DESTINATION FAIL",error);}
}
