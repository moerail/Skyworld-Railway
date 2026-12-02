package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;

public final class DepotHandoverRaceTest {
    static DepotHandover.Offer confirmed(DepotHandover gate,long at){var o=gate.request(DepotHandoverTest.desk,DepotHandoverTest.view(at,0),DepotHandoverTest.target,at);return gate.confirm(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,o.token,at);}
    static ManualRelease receipt(long at){return new ManualRelease(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,UUID.randomUUID(),at);}
    public static void main(String[] args){
        var gate=new DepotHandover();var offer=confirmed(gate,1000);
        // Poll reads receipts before release, then observes that no manual driver remains.
        gate.retain(Set.of(),1100);assert gate.confirmed(DepotHandoverTest.train);
        var fresh=receipt(1150);assert gate.expects(fresh);
        assert gate.release(fresh,1149)==null&&gate.confirmed(fresh.train()):"A receipt newer than the poll clock must not destroy consent";
        assert gate.release(fresh,1150)==offer:"The following fresh poll completes the same explicit handover";
        assert gate.release(fresh,1151)==null:"One receipt consumes consent only once";
        gate=new DepotHandover();offer=confirmed(gate,2000);
        assert gate.release(receipt(1900),2100)==null&&gate.confirmed(DepotHandoverTest.train):"An old pre-consent receipt cannot delete the new confirmation";
        var forged=new ManualRelease(DepotHandoverTest.train,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),2100);
        assert !gate.expects(forged)&&gate.release(forged,2100)==null;
        assert gate.release(receipt(2200),2200)==offer;
        gate=new DepotHandover();offer=confirmed(gate,3000);
        gate.retain(Set.of(),33001);assert gate.release(receipt(32999),33001)==offer:"Release before the 30-second deadline survives bounded polling grace";
        gate=new DepotHandover();confirmed(gate,4000);gate.retain(Set.of(),35501);assert !gate.confirmed(DepotHandoverTest.train);
        gate=new DepotHandover();confirmed(gate,5000);assert gate.release(receipt(5010),6511)==null:"Receipt freshness is not extended";
        gate=new DepotHandover();confirmed(gate,6000);gate.observe(DepotHandoverTest.desk,DepotHandoverTest.view(6100,.01),DepotHandoverTest.target,6100);assert gate.release(receipt(6200),6200)==null;
        gate=new DepotHandover();confirmed(gate,7000);var other=new ManualDriver(DepotHandoverTest.train,DepotHandoverTest.driver,UUID.randomUUID());
        gate.observe(other,DepotHandoverTest.view(7100,0),DepotHandoverTest.target,7100);assert gate.release(receipt(7200),7200)==null:"A new driver's lease invalidates prior consent";
        System.out.println("PASS receipt/driver snapshot race, future and old receipt non-consumption, one-shot consent, deadline polling grace, freshness, movement and lease fences");
    }
}
