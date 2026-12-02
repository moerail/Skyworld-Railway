package net.skyworld.stcs;

import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

public final class TrafficCompetitionTest {
    static final UUID A=UUID.randomUUID(),B=UUID.randomUUID(),C=UUID.randomUUID(),LA=UUID.randomUUID(),LB=UUID.randomUUID(),LC=UUID.randomUUID();
    static TrafficCompetition.Train train(UUID id,UUID lease,Set<String> demand,String body,Set<String> reserved,boolean stopped,boolean released){return new TrafficCompetition.Train(id,lease,id.toString(),demand,Set.of(body),reserved,true,stopped,released,true);}
    static TrafficCompetition.Train a(boolean stopped,boolean released){return train(A,LA,Set.of("x","y","exitA"),"approachA",released?Set.of():Set.of("x"),stopped,released);}
    static TrafficCompetition.Train b(boolean stopped,boolean released){return train(B,LB,Set.of("x","y","exitB"),"approachB",released?Set.of():Set.of("y"),stopped,released);}
    static void tick(TrafficCompetition c,long now,TrafficCompetition.Train...trains){var body=new HashMap<UUID,Set<String>>();var reserved=new HashMap<UUID,Set<String>>();for(var t:trains){body.put(t.id(),t.body());reserved.put(t.id(),t.reserved());}c.tick(now,1,true,List.of(trains),body,reserved);}
    public static void main(String[] args){
        var yaml=new YamlConfiguration();assert TrafficCompetition.configuredStop(yaml)==5000;yaml.set("ma.competition.stop-seconds",2.5);assert TrafficCompetition.configuredStop(yaml)==2500;
        for(Object bad:List.of(0,61,Double.NaN,"5")){yaml.set("ma.competition.stop-seconds",bad);try{TrafficCompetition.configuredStop(yaml);throw new AssertionError();}catch(IllegalArgumentException expected){}}
        var c=new TrafficCompetition(5000);tick(c,1000,a(true,false),b(false,false));var g=c.groups.values().iterator().next();
        tick(c,2000,a(true,false),b(true,false));assert g.phase.equals("STOPPING");tick(c,6999,a(true,false),b(true,false));assert g.phase.equals("STOPPING");
        tick(c,7000,a(true,false),b(true,false));assert g.phase.equals("RELEASING")&&g.order.getFirst().equals(A);
        assert c.acknowledge(g.id,g.generation+1,A,LA,true).equals("STALE_GROUP");assert c.acknowledge(g.id,g.generation,A,LB,true).equals("STALE_GROUP");
        assert c.acknowledge(g.id,g.generation,A,LA,false).equals("WAITING_RELEASE_PROOF");
        c.acknowledge(g.id,g.generation,A,LA,true);tick(c,7100,a(true,true),b(true,false));assert g.active==null;
        c.acknowledge(g.id,g.generation,B,LB,true);tick(c,7200,a(true,true),b(true,true));assert A.equals(g.active)&&c.mayRun(A)&&!c.mayRun(B);
        var late=train(C,LC,Set.of("x","y","exitC"),"approachC",Set.of(),true,false);tick(c,7300,a(true,true),b(true,true),late);
        assert g.order.size()==2&&g.late.contains(C)&&c.action(g,C).equals("RELEASE")&&!c.mayRun(C)&&c.gates(C).contains("x");
        // Merely receiving permission or dropping a reservation is not whole-train clearance.
        tick(c,7400,a(true,true),b(true,true),late);assert g.cleared.isEmpty();
        var entered=train(A,LA,Set.of("x","y","exitA"),"x",Set.of("x"),false,false);tick(c,7500,entered,b(true,true),late);assert g.entered;
        var outside=train(A,LA,Set.of("exitA"),"beyondA",Set.of("x"),true,false);tick(c,7600,outside,b(true,true),late);assert A.equals(g.active);
        outside=train(A,LA,Set.of("exitA"),"beyondA",Set.of(),true,true);tick(c,7700,outside,b(true,true),late);assert g.cleared.contains(A)&&g.active==null:"Late old demand must withdraw before next admission";
        c.acknowledge(g.id,g.generation,C,LC,true);var releasedLate=train(C,LC,late.demand(),"approachC",Set.of(),true,true);
        tick(c,7800,outside,b(true,true),releasedLate);assert B.equals(g.active);
        tick(c,7900,outside,train(B,LB,Set.of("x","exitB"),"y",Set.of("y"),false,false),releasedLate);
        tick(c,8000,outside,train(B,LB,Set.of("exitB"),"beyondB",Set.of(),true,true),releasedLate);
        assert g.phase.equals("COMPLETE")&&g.cleared.size()==2&&c.mayRun(C)&&c.gates(C).isEmpty();
        var occupied=new TrafficCompetition(1000);tick(occupied,1000,a(true,false),b(true,false));tick(occupied,2000,a(true,false),b(true,false));
        var og=occupied.groups.values().iterator().next();occupied.tick(3000,1,true,List.of(a(true,false),b(true,false)),Map.of(A,Set.of("x"),B,Set.of("approachB")),Map.of());assert og.phase.equals("BLOCKED");
        var normal=new TrafficCompetition(1000);tick(normal,1000,a(true,false),train(B,LB,Set.of("z"),"approachB",Set.of("y"),true,false));assert normal.groups.isEmpty();
        var stale=new TrafficCompetition(1000);tick(stale,1000,a(true,false),b(true,false));stale.tick(1500,1,false,List.of(a(true,false),b(true,false)),Map.of(),Map.of());var sg=stale.groups.values().iterator().next();assert sg.since==-1&&!stale.mayRun(A);
        tick(stale,2000,a(true,false),b(true,false));tick(stale,2999,a(true,false),b(true,false));assert sg.phase.equals("STOPPING");
        stale.tick(3000,2,true,List.of(a(true,false),b(true,false)),Map.of(),Map.of());assert sg.phase.equals("BLOCKED");
        var destroyed=new TrafficCompetition(1000);tick(destroyed,1000,a(true,false),b(true,false));tick(destroyed,2000,a(true,false),b(true,false));
        var dg=destroyed.groups.values().iterator().next();destroyed.clearedRecord(A);
        tick(destroyed,3000,b(true,false));assert dg.cleared.contains(A)&&!destroyed.action(dg,B).equals("RUN"):"Confirmed destruction is clearance, not an MA for the survivor";
        destroyed.acknowledge(dg.id,dg.generation,B,LB,true);tick(destroyed,3100,b(true,true));assert B.equals(dg.active);
        System.out.println("PASS cycle-only batches, configurable continuous stop, immutable late queue, fenced all-release barrier, FIFO admission and body/reservation tail clearance");
    }
}
