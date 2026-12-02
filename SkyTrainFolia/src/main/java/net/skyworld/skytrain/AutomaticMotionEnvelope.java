package net.skyworld.skytrain;

/** Physical target bound is independent of a temporary brake demand. No STA/Bukkit dependency. */
final class AutomaticMotionEnvelope {
    private boolean driving,bounded;
    private double remaining;
    void accept(double distance,boolean stopAtTarget,boolean brakeOnly){
        if(!Double.isFinite(distance)||distance<0)throw new IllegalArgumentException("Invalid target distance");
        if(brakeOnly)return;
        driving=true;bounded=stopAtTarget;remaining=distance;
    }
    double limit(double planned){
        if(!Double.isFinite(planned)||planned<0||!driving)return 0;
        return bounded?Math.min(planned,remaining):planned;
    }
    void advance(double actual){if(Double.isFinite(actual)&&actual>0)remaining=Math.max(0,remaining-actual);}
    double remaining(){return remaining;}
    void reset(){driving=false;bounded=false;remaining=0;}
}
