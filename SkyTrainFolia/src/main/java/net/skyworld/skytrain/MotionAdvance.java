package net.skyworld.skytrain;
import java.util.function.BooleanSupplier;

/** One physical frame: braking may advance, a hard boundary synchronizes model and targets. */
final class MotionAdvance {
    record Bound(double distance,String reason) {}
    record Result(double speed,double moved) {}
    static Bound bound(double planned,double automatic,Double remainingEoa,double scale,boolean enforce){
        if(!Double.isFinite(planned)||planned<0||!Double.isFinite(automatic)||automatic<0)return new Bound(0,"INVALID_MOVEMENT_BOUND");
        double distance=Math.min(planned,automatic);String reason=distance<planned?"ATO_TARGET_BOUNDARY":"";
        if(enforce&&remainingEoa!=null){
            if(!Double.isFinite(remainingEoa)||!Double.isFinite(scale)||scale<=0)return new Bound(0,"INVALID_EOA_BOUND");
            double cap=Math.max(0,remainingEoa)*scale;
            if(cap<=distance&&cap<planned){distance=cap;reason="EOA_BOUNDARY";}
        }
        return new Bound(distance,reason);
    }
    static void hardStop(Train train,String reason){
        synchronized(train){train.seedCurrentSpeed(0);train.clearMemberTargets();train.motionStopReason=reason;}
        // Actual member velocities/evidence are updated only by each owning actuator.
        // Never declare the entire consist stopped by rewriting historical observations.
    }
    static Result advance(Train train,TrainRailPath path,double speed,double elapsed,Bound limit,BooleanSupplier pointReady){
        if(!Double.isFinite(speed)||speed<0||!Double.isFinite(elapsed)||elapsed<0){hardStop(train,"INVALID_MOTION_FRAME");return new Result(0,0);}
        if(limit.distance()<=0&&!limit.reason().isEmpty()){hardStop(train,limit.reason());return new Result(0,0);}
        // The dynamics layer decides when resistance/braking settles to zero.
        // P1 can legitimately gain less than the standstill tolerance per frame.
        if(speed==0){path.move(0,train.reversed);return new Result(0,0);}
        if(elapsed==0){path.move(0,train.reversed);return new Result(speed,0);}
        if(!pointReady.getAsBoolean()){hardStop(train,"SWITCH_BLOCKED");return new Result(0,0);}
        boolean complete=path.move(limit.distance(),train.reversed);double actual=path.lastMoveDistance();
        if(!complete){hardStop(train,"TRACK_END_OR_UNAVAILABLE");return new Result(0,actual);}
        if(actual<=0){hardStop(train,"NO_PHYSICAL_ADVANCE");return new Result(0,0);}
        train.motionStopReason="";
        if(actual+1e-9<speed*elapsed){speed=actual/elapsed;train.seedCurrentSpeed(speed);}
        return new Result(speed,actual);
    }
}
