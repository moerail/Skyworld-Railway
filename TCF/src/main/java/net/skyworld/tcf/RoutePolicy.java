package net.skyworld.tcf;
import java.util.Set;

/** Missing TC paths are diagnostics, not a train-wide brake command. */
final class RoutePolicy {
    static boolean advisory(String result){return Set.of("DESTINATION_UNKNOWN","NO_ROUTE").contains(result);}
    static boolean blocksMotion(String result,boolean junctionAhead){
        if(result.equals("OK")||advisory(result))return false;
        if(Set.of("SCANNING","PLANNING","REPLANNING").contains(result))return junctionAhead;
        return true;
    }
}
