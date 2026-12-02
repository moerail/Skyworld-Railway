package net.skyworld.sta.api.v11;

import java.util.*;
import net.skyworld.sta.api.v8.AtoProtocol;

/** STCS-owned arbitration. Instructions request braking/release; never grant movement authority. */
public interface TrafficCompetitionService {
    record Member(UUID train,UUID lease,String name,int order,String action,boolean released,boolean cleared,boolean late) {}
    record Group(UUID id,long generation,long graphRevision,String phase,String reason,long stoppedMillis,long requiredStopMillis,
            UUID active,int completed,int total,List<Member> members){public Group{members=List.copyOf(members);}}
    record Snapshot(UUID session,long sequence,long observedAt,String status,List<Group> groups){public Snapshot{groups=List.copyOf(groups);}}
    Snapshot competitionSnapshot();
    default String acknowledgeRelease(AtoProtocol.Header header,UUID group,long generation,UUID train,UUID lease){
        header.require(AtoProtocol.Packet.COMPETITION_RELEASE_ACK);return "UNSUPPORTED";
    }
}
