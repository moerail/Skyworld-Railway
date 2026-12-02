package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v8.*;

/** Validated demand outranks heartbeats; one operation remains in flight per train. */
final class AuthorityMaintenance {
    static void step(SkyATOLitePlugin.Job j,AutomaticAuthorityService auth,long revision,long now,List<String> desired){
        if(j.authoritySession==null)j.authoritySession=new AuthoritySession();var session=j.authoritySession;
        // Record demand even when the preceding heartbeat/request has not replied yet.
        if(desired!=null)session.desire(revision,desired);
        if(j.authorityOperation!=null){
            if(!j.authorityOperation.isDone())return;
            String status=j.authorityOperation.getNow("FAILED");j.authorityOperation=null;
            if(j.authoritySubmitting&&Set.of("REQUESTED_ACTIVE","REQUESTED","ROUTE_ACTIVE").contains(status))session.accepted(j.authorityRevision,j.authorityPath);
            else if(!j.authoritySubmitting&&!status.equals("RENEWED"))session.invalidate();
            if(!Set.of("RENEWED","REQUESTED_ACTIVE","REQUESTED","ROUTE_ACTIVE").contains(status))j.reason=status;
        }
        if(now<j.nextRequest&&!session.urgent())return;
        var pending=session.desired(revision);var path=pending==null?session.path():pending;
        if(path.isEmpty()||pending==null&&!session.active())return;
        boolean submit=session.needsSubmit(revision,path);
        // A graph revision needs revalidated demand; an old accepted path is insufficient.
        if(submit&&pending==null)return;
        session.dispatched();j.nextRequest=now+500;j.authoritySubmitting=submit;j.authorityRevision=revision;j.authorityPath=path;
        j.authorityOperation=(submit?auth.request(AtoProtocol.Packet.AUTHORITY_REQUEST.header(),j.train,j.owner,j.owner,revision,path,++j.sequence)
            :auth.renew(AtoProtocol.Packet.ROUTE_HEARTBEAT.header(),j.train,j.owner,j.owner,revision,++j.sequence))
            .toCompletableFuture().exceptionally(ex->"FAILED");
    }
}
