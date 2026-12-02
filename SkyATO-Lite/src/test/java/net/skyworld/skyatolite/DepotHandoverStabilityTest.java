package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;

public final class DepotHandoverStabilityTest {
    static String rejected(Runnable op){try{op.run();throw new AssertionError();}catch(IllegalArgumentException expected){return expected.getMessage();}}
    public static void main(String[] args){
        var gate=new DepotHandover();var offer=gate.request(DepotHandoverTest.desk,DepotHandoverTest.view(1000,0),DepotHandoverTest.target,1000);var token=offer.token;
        gate.delivered(offer,token);
        // A missing/stale/body-unknown poll must prevent commit, not silently revoke the displayed code.
        assert gate.observe(DepotHandoverTest.desk,null,DepotHandoverTest.target,1200)==null;
        gate.retain(Set.of(),1200);assert gate.pending(DepotHandoverTest.train)==offer;
        assert gate.observe(DepotHandoverTest.desk,DepotHandoverTest.view(1000,0),DepotHandoverTest.target,2100)==null;
        gate.retain(Set.of(),2100);assert offer.token.equals(token);
        var valid=DepotHandoverTest.view(2200,0);
        var unknown=new View(valid.train(),valid.name(),List.of(UUID.randomUUID(),UUID.randomUUID()),valid.world(),valid.x(),valid.y(),valid.z(),1,0,0,0,3,2200,"UNKNOWN","VERIFYING",true,"SB",null,"MANUAL_DRIVER",0);
        assert !DepotHandover.ready(unknown,DepotHandoverTest.target,2200);
        gate.observe(DepotHandoverTest.desk,unknown,DepotHandoverTest.target,2200);gate.retain(Set.of(),2200);assert offer.token.equals(token);
        assert gate.observe(DepotHandoverTest.desk,DepotHandoverTest.view(2300,0),DepotHandoverTest.target,2300)==null;
        assert gate.confirm(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,token,2400)==offer;
        gate=new DepotHandover();offer=gate.request(DepotHandoverTest.desk,DepotHandoverTest.view(3000,0),DepotHandoverTest.target,3000);token=offer.token;
        gate.observe(DepotHandoverTest.desk,DepotHandoverTest.view(3100,.01),DepotHandoverTest.target,3100);
        var movingGate=gate;var old=token;
        assert rejected(()->movingGate.confirm(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,old,3200)).contains("移动");
        gate=new DepotHandover();offer=gate.request(DepotHandoverTest.desk,DepotHandoverTest.view(4000,0),DepotHandoverTest.target,4000);var oldToken=offer.token;
        gate.request(DepotHandoverTest.desk,DepotHandoverTest.view(4100,0),DepotHandoverTest.target,4100);var replacement=gate;
        assert rejected(()->replacement.confirm(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,oldToken,4200)).contains("替换");
        var current=gate.pending(DepotHandoverTest.train);var expired=gate;
        assert rejected(()->expired.confirm(DepotHandoverTest.train,DepotHandoverTest.driver,DepotHandoverTest.lease,current.token,34101)).contains("30秒");
        gate.retain(Set.of(),34101);assert gate.pending(DepotHandoverTest.train)==null;
        assert !gate.status(DepotHandoverTest.train,34101).contains(current.token):"Public status never exposes the confirmation code";
        System.out.println("PASS stable displayed consent across missing/stale/unknown polls, fresh revalidation, real movement cancellation, replacement/expiry reasons and private-code diagnostics");
    }
}
