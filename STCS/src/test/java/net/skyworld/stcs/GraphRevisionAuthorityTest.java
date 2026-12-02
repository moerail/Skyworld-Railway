package net.skyworld.stcs;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import net.skyworld.sta.api.v1.*;
import net.skyworld.sta.api.v5.*;

/** Real runtime: unrelated graph edits cannot reset either manual or automatic MA demand. */
public final class GraphRevisionAuthorityTest {
    public static void main(String[] args)throws Exception{
        for(boolean automatic:List.of(false,true))exercise(automatic);
        System.out.println("PASS scoped graph migration for manual/automatic MA, fresh old-revision report bridge, stale renew fencing and real break revocation");
    }
    private static void exercise(boolean automatic)throws Exception{
        var a=ShadowPlannerTest.node(UUID.randomUUID().toString(),"balise",0,0);
        var b=ShadowPlannerTest.node(UUID.randomUUID().toString(),"end",100,0);
        var c=ShadowPlannerTest.node(UUID.randomUUID().toString(),"balise",1000,0);
        var d=ShadowPlannerTest.node(UUID.randomUUID().toString(),"end",1100,0);
        var raw=ShadowPlannerTest.edge(a,b,"east","west");
        var edge=new RailGraph.Edge("a-b",raw.from(),raw.to(),raw.sourcePort(),raw.targetPort(),raw.distanceMeters(),raw.path());
        var remote=ShadowPlannerTest.edge(c,d,"east","west");
        var initial=new RailGraph(10,256,1,List.of(a,b,c,d),List.of(edge,remote),List.of());
        ShadowRuntimeTest.graph=initial;ShadowRuntimeTest.mode="ACTIVE";ShadowRuntimeTest.trainMode=automatic?TrainMode.AUTOMATIC:TrainMode.MANUAL;
        var graph=new AtomicReference<>(initial);var reportRevision=new AtomicLong(10);
        java.util.function.Supplier<ShadowRuntime.Inputs> inputs=()->{
            var base=ShadowRuntimeTest.input();var old=base.reports().iterator().next();long now=old.physical().state().observedAtMillis();
            var position=new TrackPositionSnapshot(reportRevision.get(),"a-b",a.id(),b.id(),20,100,"L",20.,now,true,false);
            var tracking=new StaMessage.Tracking(base.driverSession(),1,now,now,15000,60000,reportRevision.get(),StaMessage.Quality.VALID,position,"test");
            return new ShadowRuntime.Inputs(graph.get(),base.switchStates(),base.available(),base.driverSession(),base.rosterSession(),base.desks(),base.roster(),List.of(new StaMessage(old.header(),old.physical(),tracking)));
        };
        var dir=Files.createTempDirectory("scoped-graph-authority");
        try(var runtime=new ShadowRuntime(null,null,dir.resolve("ledger.json"),new MaSettings(600,150,300,2),inputs,request->CompletableFuture.completedFuture("COMPLETED"))){
            var train=ShadowRuntimeTest.train;var driver=ShadowRuntimeTest.driver;var lease=ShadowRuntimeTest.lease;
            var events=new ArrayList<ShadowRuntime.MaAction>();runtime.eventSink=events::add;
            String status=automatic?runtime.automaticRequest(train,driver,lease,10,List.of("a-b"),1):runtime.command(driver,"request");
            assert status.equals("REQUESTED_ACTIVE"):status;
            var original=runtime.operationalSnapshot().grants().getFirst();assert original.executable();
            // A genuine remote break changes the global graph revision; our complete path is unchanged.
            graph.set(new RailGraph(11,256,1,initial.nodes,initial.edges,List.of(new RailGraph.Issue(c.id(),"east","rail_broken",30))));
            runtime.tick();
            var continued=runtime.operationalSnapshot().grants().getFirst();
            assert continued.id().equals(original.id())&&continued.executable()&&continued.graphRevision()==11:continued;
            assert events.stream().noneMatch(e->e.action().equals("unavailable")):events;
            if(automatic){
                assert runtime.automaticRenew(train,driver,lease,10,2).equals("RENEWED"):"Fresh in-flight unchanged route can renew across a known revision";
                assert runtime.automaticRenew(train,driver,lease,999,3).equals("GRAPH_CHANGED");
                assert runtime.automaticRequest(train,driver,lease,10,List.of("a-b"),4).equals("ROUTE_ACTIVE");
            }
            reportRevision.set(11);runtime.tick();assert !runtime.operationalSnapshot().grants().isEmpty();
            // A confirmed fault on this train's route must still withdraw executable permission.
            graph.set(new RailGraph(12,256,1,initial.nodes,initial.edges,List.of(new RailGraph.Issue(a.id(),"east","rail_broken",60))));
            runtime.tick();assert runtime.operationalSnapshot().grants().isEmpty():"Affected MA must fail safe";
            assert events.stream().anyMatch(e->e.action().equals("unavailable"));
            if(automatic)assert runtime.automaticRenew(train,driver,lease,11,5).equals("GRAPH_CHANGED");
        }finally{try(var paths=Files.walk(dir)){for(var file:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}}
    }
}
