package net.skyworld.stcs;

import java.util.*;

/** Bounded history for fresh in-flight reports; never treats a revision number as safety proof. */
final class GraphContinuity {
    private long revision=-1;
    private final LinkedHashMap<Long,Map<String,String>> history=new LinkedHashMap<>();
    void update(RailGraph graph){
        revision=graph.revision;history.put(revision,GraphIncremental.stamps(graph));
        while(history.size()>16)history.remove(history.keySet().iterator().next());
    }
    boolean unchanged(long from,Collection<String> edges){
        var old=history.get(from);var current=history.get(revision);
        return old!=null&&current!=null&&!edges.isEmpty()&&edges.stream().allMatch(id->
                old.containsKey(id)&&Objects.equals(old.get(id),current.get(id)));
    }
}
