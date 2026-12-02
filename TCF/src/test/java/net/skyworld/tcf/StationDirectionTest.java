package net.skyworld.tcf;
import org.bukkit.block.data.Rail;
public final class StationDirectionTest {
    public static void main(String[] args){
        var ew=Rail.Shape.EAST_WEST;var ns=Rail.Shape.NORTH_SOUTH;
        assert StationDirection.resolve("left",ew,0,-1,1,0)==StationDirection.Decision.CONTINUE;
        assert StationDirection.resolve("right",ew,0,-1,1,0)==StationDirection.Decision.REVERSE;
        assert StationDirection.resolve("left",ew,0,1,1,0)==StationDirection.Decision.REVERSE;
        assert StationDirection.resolve("right",ew,0,1,1,0)==StationDirection.Decision.CONTINUE;
        assert StationDirection.resolve("left",ns,1,0,0,-1)==StationDirection.Decision.REVERSE;
        assert StationDirection.resolve("right",ns,1,0,0,-1)==StationDirection.Decision.CONTINUE;
        assert StationDirection.resolve("left",ns,0,-1,0,-1)==StationDirection.Decision.UNAVAILABLE;
        assert StationDirection.resolve("west",Rail.Shape.NORTH_EAST,0,-1,1,1)==StationDirection.Decision.UNAVAILABLE;
        assert StationDirection.resolve("north",Rail.Shape.ASCENDING_NORTH,0,1,0,-1)==StationDirection.Decision.CONTINUE;
        for(String alias:new String[]{"forward","forwards","front","f"})assert Operations.departure(alias,.4).direction().equals("continue");
        for(String alias:new String[]{"backward","backwards","back","b"})assert Operations.departure(alias,.4).direction().equals("reverse");
        assert Operations.departure("left 36km/h",.4).direction().equals("left");
        assert Math.abs(Operations.departure("left 36km/h",.4).speed()-.5)<1e-9;
        assert Operations.departure("right",.4).direction().equals("right");
        System.out.println("PASS TC station legacy forward/backward aliases, sign-relative left/right, back-side orientation, slope/curve rail-port validation and direction+speed parsing");
    }
}
