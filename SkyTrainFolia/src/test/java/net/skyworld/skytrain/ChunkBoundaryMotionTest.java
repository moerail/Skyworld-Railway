package net.skyworld.skytrain;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.util.Vector;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

/** Real loader calls with deliberately delayed asynchronous chunk completions. */
public final class ChunkBoundaryMotionTest {
    record Key(int x,int z) {}
    public static void main(String[] args)throws Exception {
        AutomaticBrakingMotionTest.rails();
        var requests=new HashMap<Key,CompletableFuture<Chunk>>();
        var tickets=new HashSet<Key>();
        var regions=new ArrayDeque<Runnable>();
        RegionScheduler scheduler=RailSignAccessTest.proxy(RegionScheduler.class,(m,a)->{
            if(m.equals("run")) {
                @SuppressWarnings("unchecked") var action=(Consumer<ScheduledTask>)a[a.length-1];
                regions.add(()->action.accept(null));
            }
            return null;
        });
        World rails=RailSignAccessTest.world;
        World world=RailSignAccessTest.proxy(World.class,(m,a)->switch(m){
            case "getName"->"braking-world";
            case "getChunkAtAsync"->requests.computeIfAbsent(new Key((int)a[0],(int)a[1]),k->new CompletableFuture<>());
            case "addPluginChunkTicket"->tickets.add(new Key((int)a[0],(int)a[1]));
            case "removePluginChunkTicket"->tickets.remove(new Key((int)a[0],(int)a[1]));
            case "getMinHeight"->-64;case "getMaxHeight"->320;case "isChunkLoaded"->true;
            case "getBlockAt"->a[0] instanceof Location p?RailSignAccessTest.block(p.getBlockX(),p.getBlockY(),p.getBlockZ()):RailSignAccessTest.block((int)a[0],(int)a[1],(int)a[2]);
            default->null;
        });
        RailSignAccessTest.world=world;RailSignAccessTest.blocks.clear();
        var server=RailSignAccessTest.proxy(Server.class,(m,a)->switch(m){
            case "getWorld"->world;case "getRegionScheduler"->scheduler;case "isOwnedByCurrentRegion"->true;default->null;
        });
        var sf=Bukkit.class.getDeclaredField("server");sf.setAccessible(true);sf.set(null,server);
        var plugin=(SkyTrainPlugin)DepotControlTransferTest.bare(SkyTrainPlugin.class);
        var loader=new TrainChunkLoader(plugin);
        var train=new Train(UUID.randomUUID(),"boundary",0,1,1);
        UUID member=UUID.randomUUID();train.addMember(member);
        var start=new Location(world,.5,64.0625,15.8);
        train.snapshot(member,new MemberSnapshot(member,start,new Vector(0,0,.4),1000));
        train.trackPath(TrainRailPath.create(start,new Vector(0,0,1),false,0));
        assert !loader.update(train,start,1):"Initial required chunks are not ticketed yet";
        Chunk chunk=RailSignAccessTest.proxy(Chunk.class,(m,a)->null);
        requests.values().forEach(f->f.complete(chunk));while(!regions.isEmpty())regions.remove().run();
        assert loader.update(train,start,1);
        var crossed=start.clone().add(0,0,.4);
        train.snapshot(member,new MemberSnapshot(member,crossed,new Vector(0,0,.4),1050));
        train.trackPath(TrainRailPath.create(crossed,new Vector(0,0,1),false,0));
        train.driveControlEnabled=true;train.moving=true;train.reverser=Reverser.FORWARD;train.operatingMode=OperatingMode.FS;
        var granted=new ActiveAtpState.Decision(OperatingMode.FS,20,0,false,true,"VALID");
        for(int notch:new int[]{0,4}) {
            train.powerNotch=notch;train.seedCurrentSpeed(.4);
            for(int i=0;i<6;i++) {
                boolean ready=loader.update(train,crossed,1);
                assert ready:"Unfinished outer prefetch must not stop a train on ready track";
                var atp=TrainMotionController.chunkAvailability(train,granted,ready);
                double speed=train.updateDrivenSpeed(2000+notch*1000+i*50,1,.005,0,.0001,0,.02,.03,atp.emergency(),notch>0&&atp.tractionAllowed());
                assert speed>.39&&train.powerNotch==notch&&train.operatingMode==OperatingMode.FS;
            }
        }
        assert requests.values().stream().anyMatch(f->!f.isDone()):"Prefetch really remains pending";
        var ahead=crossed.clone();ahead.setZ(30.5);
        train.trackPath(TrainRailPath.create(ahead,new Vector(0,0,1),false,0));
        assert loader.update(train,crossed,1):"Distant route prefetch alone does not hold";
        assert loader.readyForMovement(train.trackPath(),false,.4):"Short frame stays on ready track";
        assert !loader.readyForMovement(train.trackPath(),false,2):"Unready chunks on the actual physical frame still hold";
        train.trackPath(TrainRailPath.create(crossed,new Vector(0,0,1),false,0));
        var missing=crossed.clone();missing.setZ(32.2);
        train.snapshot(member,new MemberSnapshot(member,missing,new Vector(),3000));
        assert !loader.update(train,crossed,1):"An actual member in an unready chunk must still hold";
        train.powerNotch=4;train.seedCurrentSpeed(.4);
        var path=train.trackPath();
        var held=MotionAdvance.advance(train,path,.4,1,new MotionAdvance.Bound(0,"CHUNKS_LOADING"),()->true);
        assert held.speed()==0&&train.powerNotch==4&&train.operatingMode==OperatingMode.FS;
        requests.values().forEach(f->f.complete(chunk));
        assert !loader.update(train,crossed,1):"Future completion alone is not a region-owned ticket receipt";
        while(!regions.isEmpty())regions.remove().run();
        assert loader.update(train,crossed,1);
        var restored=TrainMotionController.chunkAvailability(train,granted,true);
        double restarted=train.updateDrivenSpeed(8000,1,.005,0,.0001,0,.02,.03,restored.emergency(),restored.tractionAllowed());
        var resumed=MotionAdvance.advance(train,path,restarted,1,new MotionAdvance.Bound(restarted,""),()->true);
        assert resumed.speed()>0&&resumed.moved()>0&&train.powerNotch==4:"P resumes without another handle input after a genuine wait";
        var targetLocation=missing.clone();targetLocation.setZ(64.2);
        var target=new TrainMemberTarget(targetLocation,new Vector(0,0,1),.4,8000);
        train.publishMotionFrame(Map.of(member,target),8000,1);
        assert !loader.update(train,crossed,1):"A pending actuator target also requires its chunk";
        requests.values().forEach(f->f.complete(chunk));while(!regions.isEmpty())regions.remove().run();
        assert loader.update(train,crossed,1);
        loader.release(train.id());while(!regions.isEmpty())regions.remove().run();
        assert tickets.isEmpty():"Tickets are released after the train retires";
        RailSignAccessTest.world=rails;
        System.out.println("PASS delayed outer prefetch across chunk boundary preserves N/P speed and FS; missing occupied chunks and pending region receipts still hold; tickets released");
    }
}
