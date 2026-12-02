package net.skyworld.tcf;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Rail;

/** Matches TC Station's getDirectionLegacy: forward/backward follow incoming travel. */
final class StationDirection {
    enum Decision { CONTINUE, REVERSE, UNAVAILABLE }
    static String normalize(String token){return switch(token){
        case "continue","c","forward","forwards","front","f","route"->"continue";
        case "reverse","backward","backwards","back","b"->"reverse";
        case "left","l"->"left";case "right","r"->"right";
        case "north","n"->"north";case "east","e"->"east";case "south","s"->"south";case "west","w"->"west";
        case "none"->"";default->null;
    };}
    static Decision resolve(String direction,Rail.Shape shape,double facingX,double facingZ,double motionX,double motionZ){
        if(direction.equals("continue"))return Decision.CONTINUE;
        if(direction.equals("reverse"))return Decision.REVERSE;
        if(shape==null)return Decision.UNAVAILABLE;
        double x=0,z=0;switch(direction){
            case "left"->{x=-facingZ;z=facingX;}case "right"->{x=facingZ;z=-facingX;}
            case "north"->z=-1;case "south"->z=1;case "east"->x=1;case "west"->x=-1;
            default->{return Decision.UNAVAILABLE;}
        }
        var ports=RailGraphLite.ports(shape);
        BlockFace forward=score(ports.a(),motionX,motionZ)>=score(ports.b(),motionX,motionZ)?ports.a():ports.b();
        double a=score(ports.a(),x,z),b=score(ports.b(),x,z);
        if(Math.max(a,b)<=.1)return Decision.UNAVAILABLE;
        BlockFace requested=Math.abs(a-b)<1e-6?forward:a>b?ports.a():ports.b();
        return requested==forward?Decision.CONTINUE:Decision.REVERSE;
    }
    private static double score(BlockFace face,double x,double z){return face.getModX()*x+face.getModZ()*z;}
}
