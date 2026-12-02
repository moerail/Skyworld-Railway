package net.skyworld.skytrain;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.util.Vector;

/** Includes physical frames: testing the force integrator alone misses the launch dead zone. */
public final class FirstNotchLaunchTest {
    public static void main(String[] args)throws Exception {
        AutomaticBrakingMotionTest.rails();
        for (String id : VehicleProfiles.BUNDLED) {
            var profile=AutomaticBrakingMotionTest.profile(id);
            for (boolean force : new boolean[]{true,false})
                for (boolean reversed : new boolean[]{false,true})
                    for (int interval : new int[]{40,50,100}) {
                        var train=new Train(UUID.randomUUID(),"p1",0,profile.maxSpeed(),1);
                        for(int i=0;i<4;i++)train.addMember(UUID.randomUUID());
                        train.reversed=reversed;train.powerNotch=1;train.brakeNotch=0;
                        var start=new Location(RailSignAccessTest.world,.5,64.0625,30.5);
                        var direction=new Vector(0,0,reversed?-1:1);
                        var path=TrainRailPath.create(start,direction,reversed,3);
                        assert path!=null;
                        double travelled=0;
                        for(int tick=0;tick<100;tick++) {
                            double before=train.currentSpeed();long now=1000L+tick*interval;
                            double speed=force?train.updateDrivenForceSpeed(now,profile.maxSpeed(),profile.tractionForce(1),0,
                                    profile.mass(),profile.rollingForce(),profile.airForceFactor(),profile.grade(),0,
                                    profile.baseSpeed(),profile.weakeningSpeed(),profile.minimumRatio(),profile.autoDeceleration(),profile.emergencyForce(),false,true)
                                :train.updateDrivenSpeed(now,profile.maxSpeed(),profile.powerAcceleration(1),0,
                                    profile.rolling(),profile.air(),profile.autoDeceleration(),profile.autoEmergency(),false,true);
                            double elapsed=interval/50.0;
                            var result=MotionAdvance.advance(train,path,speed,elapsed,
                                    MotionAdvance.bound(speed*elapsed,speed*elapsed,null,1,false),()->true);
                            assert result.speed()>before : id+" P1 acceleration was erased at "+interval+" ms";
                            assert result.moved()>0&&train.currentSpeed()==result.speed();
                            travelled+=result.moved();
                            var position=path.placements(4,1,reversed).get(reversed?3:0).location();
                            assert Math.abs(position.getZ()-(30.5+direction.getZ()*travelled))<1e-7;
                        }
                        assert train.currentSpeed()>.001&&travelled>0;
                    }
        }
        // A custom very weak notch must also accumulate rather than hit the rail-walk sampling tolerance.
        var train=new Train(UUID.randomUUID(),"weak",0,1,1);train.addMember(UUID.randomUUID());
        var path=TrainRailPath.create(new Location(RailSignAccessTest.world,.5,64.0625,.5),new Vector(0,0,1),false,0);
        for(int tick=0;tick<100;tick++) {
            double speed=train.updateDrivenSpeed(1000L+tick*50,1,.00005,0,0,0,.01,.02,false,true);
            var frame=MotionAdvance.advance(train,path,speed,1,new MotionAdvance.Bound(speed,""),()->true);
            assert frame.speed()>0&&frame.moved()>0 : "Sub-sampling-step launch must not hard-stop";
        }
        assert train.currentSpeed()>.0049;
        // Stalling is still real when P1 cannot overcome resistance; do not inject a minimum launch speed.
        var stalled=new Train(UUID.randomUUID(),"stall",0,1,1);
        assert stalled.updateDrivenSpeed(1000,1,.00005,0,.0001,0,.01,.02,false,true)==0;
        MotionAdvance.hardStop(train,"CHUNKS_LOADING");assert train.currentSpeed()==0;
        System.out.println("PASS all bundled P1 launches through physical frames, force/acceleration, 40/50/100 ms, forward/reverse, weak custom notch and genuine resistance stall");
    }
}
