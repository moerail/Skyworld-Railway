package net.skyworld.tcf;
public final class RoutePolicyTest {
    public static void main(String[] args){
        for(String status:new String[]{"DESTINATION_UNKNOWN","NO_ROUTE"}){
            assert RoutePolicy.advisory(status);
            assert !RoutePolicy.blocksMotion(status,false)&&!RoutePolicy.blocksMotion(status,true):"A failed TC path must retain the existing track and permit motion";
        }
        for(String status:new String[]{"SCANNING","PLANNING","REPLANNING"}){
            assert !RoutePolicy.blocksMotion(status,false):"Do not brake on plain track just to compute a route";
            assert RoutePolicy.blocksMotion(status,true):"Wait before a junction whose selection is still pending";
        }
        for(String status:new String[]{"SWITCH_BUSY","TRACK_CHANGED","TRACK_UNKNOWN","DESTINATION_DUPLICATE"})assert RoutePolicy.blocksMotion(status,false);
        System.out.println("PASS TC missing-path diagnostics preserve motion; asynchronous planning only waits at junctions; physical/turnout guards remain");
    }
}
