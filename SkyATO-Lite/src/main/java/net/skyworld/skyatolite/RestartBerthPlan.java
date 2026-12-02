package net.skyworld.skyatolite;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;
/** Geometry only: re-targeting never changes the observed physical position. */
final class RestartBerthPlan {
    record Decision(boolean adjustment,DepotLayout.Fit fit) {}
    static Decision assess(Topology graph,DepotLayout.Slot slot,ParkingTarget saved,View vehicle,double tolerance){
        if(slot==null||!slot.valid())throw new IllegalArgumentException("等待原库位拓扑重新确认");
        if(saved==null||!saved.berth().equals(slot.id())||!Double.isFinite(slot.coordinate(new Topology.Pos(saved.world(),saved.x(),saved.y(),saved.z()))))throw new IllegalArgumentException("原停车中心不在登记股道内");
        if(!saved.contains(vehicle))throw new IllegalArgumentException("列车已不在关服前保存位置，等待人工核对");
        var extent=DepotLayout.extent(graph,vehicle);var fit=slot.fit(extent.lengthBlocks(),tolerance);
        if(fit==null)return new Decision(true,null);
        var p=fit.middle();var corrected=new ParkingTarget(p.world(),p.x(),p.y(),p.z(),slot.id(),net.skyworld.sta.api.v8.AtoProtocol.Packet.DEPOT_CAPTURE.header(),1,tolerance);
        return new Decision(!corrected.contains(vehicle),fit);
    }
}
