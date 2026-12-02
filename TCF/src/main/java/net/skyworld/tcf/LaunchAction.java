package net.skyworld.tcf;
import net.skyworld.skytrain.api.GameplayEngine;
import net.skyworld.skytrain.GameplayRails;
import org.bukkit.Bukkit;

/** TC LaunchFunction distances drive velocity per tick, then release back to regular rail physics. */
final class LaunchAction {
    private LaunchConfig config;private final double target;private Double newLimit;
    private LaunchFunction function;private long lastTick=Long.MIN_VALUE;private int elapsed=-1;private double distance,lastLimit,lastVelocity;private boolean initialized;
    LaunchAction(LaunchSpec spec){config=spec.config();target=spec.speed();newLimit=spec.speedLimit();}
    private void initialize(GameplayEngine.Context c){
        lastLimit=c.speedLimit();if(newLimit!=null&&newLimit>lastLimit){c.property("maxspeed",Double.toString(newLimit));lastLimit=c.speedLimit();}
        if(!config.hasDistance()&&!config.hasDuration()&&!config.hasAcceleration())config=LaunchConfig.distance(GameplayRails.straightLength(c.position(),c.direction()));
        function=config.linear()?new LaunchFunction.Linear():new LaunchFunction.Bezier();function.setMinimumVelocity(.001);
        function.setMaximumVelocity(newLimit==null?lastLimit:Math.max(lastLimit,newLimit));
        function.setVelocityRange(c.modelSpeed(),newLimit==null?target:Math.min(target,newLimit));
        if(function.getStartVelocity()<.05&&function.getEndVelocity()<.05)function.setStartVelocity(.05);
        function.configure(config);elapsed=-1;initialized=true;
    }
    boolean tick(GameplayEngine.Context c){
        long tick=Bukkit.getCurrentTick();if(tick==lastTick){c.velocity(lastVelocity);return false;}lastTick=tick;
        if(!c.motionReady()){c.hold();c.limit(0);return false;}
        if(!initialized)initialize(c);
        if(Math.abs(c.speedLimit()-lastLimit)>1e-9){
            newLimit=null;double remainingDistance=Math.max(0,config.distance()-distance);
            if(config.hasDuration())config=new LaunchConfig(-1,Math.max(0,config.ticks()-elapsed),-1,config.linear());
            else if(config.hasDistance())config=new LaunchConfig(remainingDistance,-1,-1,config.linear());
            distance=0;initialize(c);
        }
        int time=++elapsed;
        if(time>1&&lastVelocity>.01&&c.modelSpeed()<.001){c.hold();c.coast();return true;}
        if(function.isInstantaneous()||time>function.getTotalTime()){
            if(newLimit!=null&&newLimit<c.speedLimit())c.property("maxspeed",Double.toString(newLimit));
            c.velocity(target);c.coast();return true;
        }
        double expected=function.getDistance(time);lastVelocity=Math.max(0,expected-distance);distance=expected;c.velocity(Math.min(100,lastVelocity));return false;
    }
}
