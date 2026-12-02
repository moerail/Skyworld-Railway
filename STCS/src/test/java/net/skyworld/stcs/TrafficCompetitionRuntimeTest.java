package net.skyworld.stcs;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import net.skyworld.sta.api.v1.*;
import net.skyworld.sta.api.v3.*;
import net.skyworld.sta.api.v5.*;
import net.skyworld.sta.api.v8.*;

public final class TrafficCompetitionRuntimeTest {
    public static void main(String[] args)throws Exception{
        var a=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"balise","",0,0);
        var j=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"switch","",20,0);
        var k=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"switch","",80,0);
        var b=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"balise","",100,0);
        var d=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"end","",80,30);
        var e=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"end","",20,30);
        var aj=LineBoundaryExitTest.edge("aj",a,j,"east","straight");var jk=LineBoundaryExitTest.edge("jk",j,k,"common","common");
        var kd=LineBoundaryExitTest.edge("kd",k,d,"diverging","south");var bk=LineBoundaryExitTest.edge("bk",b,k,"west","straight");
        var kj=LineBoundaryExitTest.edge("kj",k,j,"common","common");var je=LineBoundaryExitTest.edge("je",j,e,"diverging","south");
        var ja=LineBoundaryExitTest.edge("ja",j,a,"straight","east");var kb=LineBoundaryExitTest.edge("kb",k,b,"straight","west");
        var graph=new RailGraph(1,256,1,List.of(a,j,k,b,d,e),List.of(aj,jk,kd,bk,kj,je,ja,kb),List.of());
        var currentGraph=new AtomicReference<>(graph);
        var first=new AutomaticTrafficConflictTest.Car();var second=new AutomaticTrafficConflictTest.Car();var session=UUID.randomUUID();
        var sourceState=new AtomicInteger(0);var switches=new HashMap<String,String>();switches.put(j.id(),"straight");switches.put(k.id(),"straight");
        java.util.function.Supplier<ShadowRuntime.Inputs> source=()->{
            long now=System.currentTimeMillis();var reports=new ArrayList<StaMessage>();var roster=new ArrayList<ConsistObservation>();var desks=new ArrayList<DriverDeskService.Desk>();
            for(var car:List.of(first,second)){
                boolean one=car==first;int phase=one?sourceState.get():0;
                var edge=one?(phase==0?aj:phase==1?jk:kd):bk;double offset=one?(phase==0?5:phase==1?30:20):5;
                double x=one?(phase==0?5:phase==1?50:80):95,z=one&&phase==2?20:0;
                var physical=new TrainTelemetrySnapshot(car.train(),one?"A":"B",1,now,"world",(int)x,64,(int)z,x+.5,64.0625,z+.5,one?1:-1,0,0,0,1,1,false,false,TrainMode.AUTOMATIC,"");
                var p=new TrackPositionSnapshot(1,edge.id(),edge.from(),edge.to(),offset,edge.distanceMeters(),"",null,now,true,false);
                reports.add(new StaMessage(new StaMessage.Header(5,StaMessage.Kind.TRACK_REPORT,StaMessage.Source.STCS,session,1,now,car.train()),new StaMessage.Physical(physical,1),new StaMessage.Tracking(session,1,now,now,15000,60000,1,StaMessage.Quality.VALID,p,"")));
                roster.add(new ConsistObservation(session,1,car.train(),one?"A":"B",now,List.of(car.member()),List.of(new ConsistObservation.Member(car.member(),"world",x+.5,64.0625,z+.5,now,now,ConsistObservation.State.OBSERVED)),false,ShadowRuntimeTest.completeIntegrity(List.of(car.member()),now)));
                desks.add(new DriverDeskService.Desk(car.train(),car.driver(),car.lease(),"ACTIVE"));
            }
            return new ShadowRuntime.Inputs(currentGraph.get(),Map.copyOf(switches),true,session,session,desks,roster,reports);
        };
        var dir=Files.createTempDirectory("traffic-competition-runtime");
        try(var runtime=new ShadowRuntime(null,null,dir.resolve("ledger.json"),MaSettings.legacy(600,2),source,(request,guard,progress)->{
            if(guard.getAsBoolean())switches.put(request.switchId().toString(),request.targetState());return CompletableFuture.completedFuture("COMPLETED");
        })){
            runtime.competitionVehicles=()->source.get().reports().stream().map(m->{var car=m.header().trainId().equals(first.train())?first:second;var p=m.physical().state();return new AutomaticTrainService.View(car.train(),p.trainName(),List.of(car.member()),"world",p.x(),p.y(),p.z(),p.motionX(),0,0,0,1,p.observedAtMillis(),"COMPLETE","CONFIRMED",false,"FS",car.lease(),"RUNNING",0);}).toList();
            assert runtime.automaticRequest(first.train(),first.driver(),first.lease(),1,List.of("aj","jk","kd"),1).equals("REQUESTED_ACTIVE");
            assert runtime.automaticRequest(second.train(),second.driver(),second.lease(),1,List.of("bk","kj","je"),1).equals("REQUESTED_ACTIVE");
            var field=ShadowRuntime.class.getDeclaredField("reserved");field.setAccessible(true);
            @SuppressWarnings("unchecked")var reservations=(Map<UUID,Set<String>>)field.get(runtime);
            reservations.put(first.train(),Set.of("cell@world:35:64:0"));reservations.put(second.train(),Set.of("cell@world:65:64:0"));runtime.tick();
            assert runtime.competition.groups.size()==1:runtime.snapshot().authorities();var batch=runtime.competition.groups.values().iterator().next();
            batch.since=System.currentTimeMillis()-5100;runtime.tick();assert batch.phase.equals("RELEASING"):batch.phase+" "+batch.reason;
            var remote=LineBoundaryExitTest.node(UUID.randomUUID().toString(),"end","",1000,0);
            var expanded=new ArrayList<>(graph.nodes);expanded.add(remote);
            currentGraph.set(new RailGraph(2,256,1,expanded,graph.edges,List.of()));runtime.tick();
            assert batch.revision==2&&batch.phase.equals("RELEASING"):"Unrelated topology edit must preserve the batch and its release barrier: "+batch.reason;
            var occupiedField=ShadowRuntime.class.getDeclaredField("occupied");occupiedField.setAccessible(true);var before=new HashMap<>((Map<?,?>)occupiedField.get(runtime));
            assert runtime.automaticRelease(first.train(),first.driver(),first.lease(),10).equals("RELEASED");
            assert runtime.acknowledgeRelease(AtoProtocol.Packet.COMPETITION_RELEASE_ACK.header(),batch.id,batch.generation,first.train(),first.lease()).equals("ACKNOWLEDGED");
            assert runtime.automaticRelease(second.train(),second.driver(),second.lease(),10).equals("RELEASED");
            String secondAck=runtime.acknowledgeRelease(AtoProtocol.Packet.COMPETITION_RELEASE_ACK.header(),batch.id,batch.generation,second.train(),second.lease());
            assert secondAck.equals("ACKNOWLEDGED"):secondAck+" "+runtime.competition.views(System.currentTimeMillis());
            runtime.tick();assert batch.active!=null:batch.phase+" "+batch.reason;
            assert before.equals(occupiedField.get(runtime)):"Group release cannot clear actual train bodies";
            var head=batch.active.equals(first.train())?first:second;var waiting=head==first?second:first;
            assert runtime.automaticRequest(waiting.train(),waiting.driver(),waiting.lease(),1,waiting==first?List.of("aj","jk","kd"):List.of("bk","kj","je"),11).equals("COMPETITION_WAIT");
            assert runtime.acknowledgeRelease(AtoProtocol.Packet.COMPETITION_RELEASE_ACK.header(),batch.id,batch.generation,waiting.train(),waiting.lease()).equals("ACKNOWLEDGED"):"A queued retry cannot resurrect a released route";
            assert runtime.automaticRequest(head.train(),head.driver(),head.lease(),1,head==first?List.of("aj","jk","kd"):List.of("bk","kj","je"),11).equals("REQUESTED_ACTIVE");
            assert runtime.automaticRequest(head.train(),head.driver(),head.lease(),1,head==first?List.of("aj","jk","kd"):List.of("bk","kj","je"),9).equals("STALE_REQUEST");
            assert runtime.cancelCompetition(batch.id).equals("STOP_AND_RELEASE_ALL_FIRST");
            assert runtime.competitionSnapshot().groups().getFirst().total()==2;
            currentGraph.set(new RailGraph(3,256,1,expanded,graph.edges,List.of(new RailGraph.Issue(j.id(),"common","rail_broken",30))));
            runtime.tick();assert batch.phase.equals("BLOCKED"):"A changed competition region must stay blocked";
        }finally{try(var files=Files.walk(dir)){for(var file:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}}
        System.out.println("PASS runtime cycle detection, stopped release receipts, untouched occupancy, one selected MA requester, parked competitors and stale sequence rejection");
    }
}
