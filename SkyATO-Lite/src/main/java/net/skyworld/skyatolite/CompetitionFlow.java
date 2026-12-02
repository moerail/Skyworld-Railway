package net.skyworld.skyatolite;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.skyworld.sta.api.v8.*;
import net.skyworld.sta.api.v11.TrafficCompetitionService;

/** SAL obeys STCS's batch fence, but still uses the ordinary authority release/request contract. */
final class CompetitionFlow {
    static final class State {UUID group,session;long generation,next;boolean active,reset,retainLease;CompletableFuture<String> release;}
    static boolean step(SkyATOLitePlugin.Job j,AutomaticTrainService.View v,AutomaticTrainService trains,AutomaticAuthorityService authority,
            TrafficCompetitionService source,TrafficCompetitionService.Snapshot snapshot,long now){
        if(j.competition==null)j.competition=new State();var s=j.competition;
        boolean fresh=snapshot!=null&&snapshot.status().equals("AVAILABLE")&&now>=snapshot.observedAt()&&now-snapshot.observedAt()<=1500;
        TrafficCompetitionService.Group group=null;TrafficCompetitionService.Member member=null;
        if(fresh)outer:for(var g:snapshot.groups())for(var m:g.members())if(m.train().equals(j.train)&&!m.action().equals("CLEAR")){group=g;member=m;break outer;}
        if(!fresh||group==null){
            if(!s.active)return false;
            if(fresh&&snapshot.session().equals(s.session)){
                boolean finished=snapshot.groups().stream().anyMatch(g->g.id().equals(s.group)&&g.generation()==s.generation&&g.members().stream().anyMatch(m->m.train().equals(j.train)&&m.action().equals("CLEAR")));
                if(finished){s.active=false;reset(j);return false;}
            }
            hold(j,trains,now,"竞争组状态不可用／会话改变，保持停车等待核查");return true;
        }
        if(!s.active||!group.id().equals(s.group)||group.generation()!=s.generation){
            s.active=true;s.group=group.id();s.generation=group.generation();s.session=snapshot.session();s.release=null;s.reset=false;s.next=0;
        }
        if(!member.lease().equals(j.owner)){hold(j,trains,now,"竞争组控制权不匹配，等待核查");return true;}
        if(member.action().equals("RUN")){
            s.retainLease=false;
            if(!s.reset){reset(j);s.reset=true;}return false;
        }
        s.retainLease=(member.action().equals("STOP")||member.action().equals("HOLD"))&&s.release==null;
        hold(j,trains,now,"竞争组 "+group.id()+" · "+group.phase()+" · "+group.reason());
        if(!member.action().equals("RELEASE")||source==null)return true;
        if(v==null||now<v.observedAt()||now-v.observedAt()>1000||!v.bodyKnown()||v.speedBlocksPerTick()>.001
                ||!v.integrity().equals("COMPLETE")||v.integrityHeld()||Set.of("TR","PT").contains(v.mode())||!j.owner.equals(v.owner()))return true;
        if(now<s.next)return true;
        if(s.release==null){
            s.release=authority.release(AtoProtocol.Packet.AUTHORITY_RELEASE.header(),j.train,j.owner,j.owner,++j.sequence).toCompletableFuture().exceptionally(ex->"FAILED");
            s.next=now+250;return true;
        }
        if(!s.release.isDone())return true;
        if(!s.release.getNow("FAILED").equals("RELEASED")){s.release=null;s.next=now+500;return true;}
        String result=source.acknowledgeRelease(AtoProtocol.Packet.COMPETITION_RELEASE_ACK.header(),s.group,s.generation,j.train,j.owner);
        if(result.equals("ACKNOWLEDGED")){reset(j);s.reset=true;}else{s.next=now+250;j.reason="竞争组等待STCS撤回证明："+result;}
        return true;
    }
    private static void reset(SkyATOLitePlugin.Job j){if(j.authoritySession!=null)j.authoritySession.reset();j.authorityOperation=null;j.nextRequest=0;}
    private static void hold(SkyATOLitePlugin.Job j,AutomaticTrainService trains,long now,String reason){
        j.reason=reason;trains.intent(j.train,AutomaticTrainService.Intent.brakeToStop(j.owner,++j.sequence,now+1000,j.line,"","COMPETITION_HOLD"));
    }
}
