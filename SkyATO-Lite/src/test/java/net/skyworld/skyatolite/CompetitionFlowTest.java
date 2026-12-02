package net.skyworld.skyatolite;

import java.util.*;
import java.lang.reflect.Proxy;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import net.skyworld.sta.api.v8.*;
import net.skyworld.sta.api.v11.TrafficCompetitionService;

public final class CompetitionFlowTest {
    static TrafficCompetitionService.Snapshot snapshot(UUID session,UUID group,SkyATOLitePlugin.Job j,String action,long now){return new TrafficCompetitionService.Snapshot(session,1,now,"AVAILABLE",List.of(new TrafficCompetitionService.Group(group,1,1,"RELEASING","wait",5000,5000,null,0,2,List.of(new TrafficCompetitionService.Member(j.train,j.owner,"A",1,action,action.equals("WAIT")||action.equals("RUN"),false,false)))));}
    public static void main(String[] args){
        var j=new SkyATOLitePlugin.Job();j.train=UUID.randomUUID();j.owner=UUID.randomUUID();j.line="L";j.phase="RUNNING";j.authoritySession.accepted(1,List.of("e"));
        var base=DepotLayoutTest.train(10,5,1000);var v=new AutomaticTrainService.View(j.train,"A",base.members(),base.world(),base.x(),base.y(),base.z(),1,0,0,0,6,1000,"COMPLETE","CONFIRMED",false,"FS",j.owner,"RUNNING",0,base.header(),base.body());
        var holds=new AtomicInteger();var releases=new AtomicInteger();var acks=new AtomicInteger();var future=new CompletableFuture<String>();
        var trains=(AutomaticTrainService)Proxy.newProxyInstance(CompetitionFlowTest.class.getClassLoader(),new Class[]{AutomaticTrainService.class},(p,m,a)->{if(m.getName().equals("intent")){var i=(AutomaticTrainService.Intent)a[1];assert i.brakeOnly()&&!i.stopAtTarget();holds.incrementAndGet();return true;}throw new AssertionError(m.getName());});
        var authority=(AutomaticAuthorityService)Proxy.newProxyInstance(CompetitionFlowTest.class.getClassLoader(),new Class[]{AutomaticAuthorityService.class},(p,m,a)->{assert m.getName().equals("release");((AtoProtocol.Header)a[0]).require(AtoProtocol.Packet.AUTHORITY_RELEASE);releases.incrementAndGet();return future;});
        TrafficCompetitionService source=new TrafficCompetitionService(){public Snapshot competitionSnapshot(){return null;}public String acknowledgeRelease(AtoProtocol.Header h,UUID g,long generation,UUID t,UUID lease){h.require(AtoProtocol.Packet.COMPETITION_RELEASE_ACK);assert t.equals(j.train)&&lease.equals(j.owner);acks.incrementAndGet();return "ACKNOWLEDGED";}};
        var session=UUID.randomUUID();var group=UUID.randomUUID();
        assert CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"STOP",1000),1000)&&j.competition.retainLease;
        assert releases.get()==0&&j.phase.equals("RUNNING");
        assert CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"RELEASE",1100),1100);assert releases.get()==1&&acks.get()==0;
        CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"RELEASE",1400),1400);assert acks.get()==0;
        future.complete("RELEASED");CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"RELEASE",1500),1500);assert acks.get()==1&&!j.authoritySession.active();
        assert CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"WAIT",1600),1600);
        assert !CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"RUN",1700),1700);
        assert CompetitionFlow.step(j,v,trains,authority,source,null,1800):"Missing source cannot implicitly release the gate";
        assert CompetitionFlow.step(j,v,trains,authority,source,new TrafficCompetitionService.Snapshot(UUID.randomUUID(),1,1800,"AVAILABLE",List.of()),1800):"Session change cannot resume an old group";
        assert !CompetitionFlow.step(j,v,trains,authority,source,snapshot(session,group,j,"CLEAR",1900),1900);
        assert releases.get()==1&&holds.get()>=5;
        System.out.println("PASS SAL stop/heartbeat, async release proof before ACK, stable task phase, FIFO run gate and missing/restarted-source hold");
    }
}
