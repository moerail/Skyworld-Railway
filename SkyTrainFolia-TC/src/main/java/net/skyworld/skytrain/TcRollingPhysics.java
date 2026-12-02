package net.skyworld.skytrain;

/** TC regular-rail defaults: RailTypePowered, railed gravity and post-move friction.
 * Samples are captured on each cart's owning region; no foreign-region block reads. */
final class TcRollingPhysics {
    record Sample(long at, boolean poweredRail, boolean powered, double grade, int bumper) {}
    static double step(double speed,Sample rail,double friction,double gravity){
        double horizontal=Math.sqrt(Math.max(.0001,1-rail.grade()*rail.grade()));
        double v=speed-.015625*rail.grade()*gravity;
        if(rail.poweredRail()){
            if(!rail.powered()){
                if(Math.abs(v)*horizontal<.03)v=0;
                else v*=Math.abs(rail.grade())>.01?1-.5/Math.sqrt(2):.5;
            }else if(Math.abs(v)*horizontal>.01)v+=Math.copySign(.06/horizontal,v);
            else if(rail.bumper()==2)v=0;
            else if(rail.bumper()!=0)v=.02*rail.bumper()/horizontal;
        }
        return v*Math.max(0,1-.003*Math.max(0,friction));
    }
}
