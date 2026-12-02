package net.skyworld.sta.api.v11;

import java.util.*;
import com.google.gson.Gson;
import net.skyworld.sta.api.v8.AtoProtocol;

public final class TrafficCompetitionContractTest {
    public static void main(String[] args){
        var packet=AtoProtocol.Packet.COMPETITION_RELEASE_ACK;assert packet.id()==5120&&packet.header().NID_MESSAGE()==6508&&packet.family()==AtoProtocol.Family.SKY_ATO;
        var member=new TrafficCompetitionService.Member(UUID.randomUUID(),UUID.randomUUID(),"A",1,"RELEASE",false,false,false);
        var list=new ArrayList<>(List.of(member));var group=new TrafficCompetitionService.Group(UUID.randomUUID(),1,5,"RELEASING","reason",5000,5000,null,0,2,list);list.clear();assert group.members().size()==1;
        var snapshot=new TrafficCompetitionService.Snapshot(UUID.randomUUID(),1,1000,"AVAILABLE",List.of(group));
        assert new Gson().fromJson(new Gson().toJson(snapshot),TrafficCompetitionService.Snapshot.class).equals(snapshot);
        TrafficCompetitionService old=()->snapshot;
        assert old.acknowledgeRelease(packet.header(),group.id(),1,member.train(),member.lease()).equals("UNSUPPORTED");
        try{old.acknowledgeRelease(AtoProtocol.Packet.AUTHORITY_RELEASE.header(),group.id(),1,member.train(),member.lease());throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS private Message6508/Packet5120 separation, immutable competition snapshots, JSON and wrong-header/default-provider fencing");
    }
}
