package net.skyworld.skyatolite;

import java.util.*;
import java.util.concurrent.*;
import net.skyworld.sta.api.v8.AutomaticAuthorityService;

public final class AuthorityMaintenanceTest {
    static final class Wire implements AutomaticAuthorityService {
        int requests,renewals;long lastSequence;boolean delayed;String result="REQUESTED_ACTIVE";
        List<String> received=List.of();CompletableFuture<String> pending;
        void sequence(long s){assert s>lastSequence:"Sequence fence must increase";lastSequence=s;assert pending==null||pending.isDone():"Only one wire operation may be in flight";}
        public CompletionStage<String> request(UUID t,UUID d,UUID l,long r,List<String> edges,long s){sequence(s);requests++;received=List.copyOf(edges);return reply(result);}
        public CompletionStage<String> renew(UUID t,UUID d,UUID l,long r,long s){sequence(s);renewals++;return reply("RENEWED");}
        CompletionStage<String> reply(String result){pending=delayed?new CompletableFuture<>():CompletableFuture.completedFuture(result);return pending;}
        public CompletionStage<String> release(UUID t,UUID d,UUID l,long s){throw new AssertionError("Path advancement does not clear MA/occupancy");}
        public CompletionStage<String> requestSr(UUID t,UUID d,UUID l,long r,long s){throw new AssertionError("No SR bypass");}
        public CompletionStage<String> requestFs(UUID t,UUID d,UUID l){throw new AssertionError();}
    }
    static List<String> edges(String prefix,int n){return java.util.stream.IntStream.range(0,n).mapToObj(i->prefix+i).toList();}
    static SkyATOLitePlugin.Job job(List<String> old){var j=new SkyATOLitePlugin.Job();j.train=UUID.randomUUID();j.owner=UUID.randomUUID();j.authoritySession.accepted(9412,old);return j;}
    static void step(SkyATOLitePlugin.Job j,Wire wire,long now,List<String> desired){AuthorityMaintenance.step(j,wire,9412,now,desired);}
    public static void main(String[] args){
        var old=edges("pickup-",17);var next=new ArrayList<>(edges("line-",20));next.set(0,old.getLast());
        var j=job(old);var w=new Wire();
        step(j,w,1000,null);assert w.renewals==1;
        step(j,w,1000,next);assert w.requests==1&&w.received.equals(next):"New 20-edge plan must beat old 17-edge heartbeat throttle";
        for(long now=1050;now<4000;now+=50){step(j,w,now,null);step(j,w,now,next);}
        assert w.requests==1&&w.renewals>1:"Unchanged demand renews silently, never repeats MA requests";
        assert j.authoritySession.path().equals(next);

        j=job(old);w=new Wire();w.delayed=true;step(j,w,1000,null);step(j,w,1000,next);
        assert w.requests==0&&w.renewals==1;
        step(j,w,1600,null);assert w.requests==0:"Do not overlap a slow heartbeat";
        w.pending.complete("RENEWED");step(j,w,1650,null);
        assert w.requests==1&&w.received.equals(next):"Queued demand must survive and take precedence in the next pre-pass";
        var later=edges("return-",12);step(j,w,1660,later);w.pending.complete("REQUESTED_ACTIVE");step(j,w,1670,null);
        assert w.requests==2&&w.received.equals(later):"A delayed old request reply cannot erase the newest demand";
        w.pending.complete("REQUESTED_ACTIVE");step(j,w,1680,null);assert j.authoritySession.path().equals(later);

        j=job(old);w=new Wire();w.result="REJECTED";step(j,w,1000,next);
        for(long now=1050;now<1500;now+=50){step(j,w,now,null);step(j,w,now,next);}
        assert w.requests==1:"Unchanged rejected demand remains throttled";
        step(j,w,1500,null);assert w.requests==2:"A failed request may retry without another plan change";

        j=job(old);w=new Wire();w.delayed=true;step(j,w,1000,null);step(j,w,1001,next);w.pending.complete("UNAVAILABLE");step(j,w,1002,null);
        assert w.requests==1&&w.received.equals(next):"A failed heartbeat must not discard new validated demand";

        j=job(old);w=new Wire();AuthorityMaintenance.step(j,w,9413,1000,null);assert w.requests==0&&w.renewals==0:"Graph changes require freshly validated demand";
        AuthorityMaintenance.step(j,w,9413,1001,next);assert w.requests==1;
        step(j,w,1002,null);assert w.requests==1:"A demand from another graph revision cannot be submitted";
        j.authoritySession.reset();j.authorityOperation=null;step(j,w,3000,null);assert w.requests==1:"Explicit reset must discard queued demand";
        System.out.println("PASS old-17/new-20 path starvation, synchronous/delayed heartbeats, latest-demand fencing, silent renewal, retry throttle and revision/reset gates");
    }
}
