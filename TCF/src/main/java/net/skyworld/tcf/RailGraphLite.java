package net.skyworld.tcf;

import java.util.*;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Rail;

/** Immutable directed rail search. Entry face is part of the state: no instantaneous U turns. */
final class RailGraphLite {
    record Pos(String world,int x,int y,int z) implements Comparable<Pos> {
        Pos offset(BlockFace f,int dy){return new Pos(world,x+f.getModX(),y+dy,z+f.getModZ());}
        public int compareTo(Pos p){int c=world.compareTo(p.world);if(c!=0)return c;c=Integer.compare(x,p.x);if(c!=0)return c;c=Integer.compare(y,p.y);return c!=0?c:Integer.compare(z,p.z);}
    }
    record Ports(BlockFace a,BlockFace b,int aHeight,int bHeight) {
        BlockFace other(BlockFace entry){return entry==a?b:entry==b?a:null;}
        int height(BlockFace face){return face==a?aHeight:bHeight;}
    }
    record Rule(String direction,double facingX,double facingZ,SignHeader header) {}
    record Node(Rail.Shape shape,boolean junction,List<String> destinations,List<Rule> rules) {
        Node{destinations=List.copyOf(destinations);rules=List.copyOf(rules);}
        Node(Rail.Shape shape,boolean junction,List<String> destinations){this(shape,junction,destinations,List.of());}
    }
    record Step(Pos rail,BlockFace entry,BlockFace exit,Rail.Shape shape) {}
    record Plan(long revision,List<Step> steps,String reason,double distance) {Plan{steps=List.copyOf(steps);}boolean found(){return reason.equals("OK");}}
    record Connection(long revision,Pos node,BlockFace entry,BlockFace exit,Rail.Shape shape,String reason,double distance){boolean found(){return reason.equals("OK");}}
    private record State(Pos pos,BlockFace entry) {}
    private record Link(State previous,Step step) {}
    private record Queue(State state,double distance) {}
    final long revision;final Map<Pos,Node> nodes;
    private final Map<String,List<Pos>> destinations;
    RailGraphLite(long revision,Map<Pos,Node> nodes){this.revision=revision;this.nodes=Map.copyOf(nodes);var d=new HashMap<String,List<Pos>>();nodes.forEach((p,n)->n.destinations.forEach(name->d.computeIfAbsent(p.world+"\n"+name,k->new ArrayList<>()).add(p)));destinations=Map.copyOf(d);}
    static Ports ports(Rail.Shape shape){return switch(shape){
        case NORTH_SOUTH->new Ports(BlockFace.NORTH,BlockFace.SOUTH,0,0);case EAST_WEST->new Ports(BlockFace.EAST,BlockFace.WEST,0,0);
        case ASCENDING_NORTH->new Ports(BlockFace.NORTH,BlockFace.SOUTH,1,0);case ASCENDING_SOUTH->new Ports(BlockFace.NORTH,BlockFace.SOUTH,0,1);
        case ASCENDING_EAST->new Ports(BlockFace.EAST,BlockFace.WEST,1,0);case ASCENDING_WEST->new Ports(BlockFace.EAST,BlockFace.WEST,0,1);
        case NORTH_EAST->new Ports(BlockFace.NORTH,BlockFace.EAST,0,0);case NORTH_WEST->new Ports(BlockFace.NORTH,BlockFace.WEST,0,0);
        case SOUTH_EAST->new Ports(BlockFace.SOUTH,BlockFace.EAST,0,0);case SOUTH_WEST->new Ports(BlockFace.SOUTH,BlockFace.WEST,0,0);};}
    static Rail.Shape flatShape(BlockFace a,BlockFace b){if(a==null||b==null||a==b)return null;for(var shape:Rail.Shape.values()){var p=ports(shape);if(p.aHeight==0&&p.bHeight==0&&p.other(a)==b)return shape;}return null;}
    private static List<Rail.Shape> shapes(Node node,BlockFace entry){
        if(!node.junction())return List.of(node.shape());
        var motion=entry.getOppositeFace();
        for(var rule:node.rules())if(rule.header().allows(motion.getModX(),motion.getModZ(),rule.facingX(),rule.facingZ())){
            var exit=SwitchRules.exit(rule.direction(),rule.facingX(),rule.facingZ(),motion.getModX(),motion.getModZ());
            var shape=flatShape(entry,exit);return shape==null?List.of(node.shape()):List.of(shape);
        }
        return List.of(Rail.Shape.values());
    }
    Connection connection(Pos start,BlockFace entry,String destination,int budget){
        var plan=plan(start,entry,destination,budget);
        if(!plan.found())return new Connection(revision,start,entry,null,null,plan.reason(),0);
        var first=plan.steps().getFirst();return new Connection(revision,first.rail(),first.entry(),first.exit(),first.shape(),"OK",plan.distance());
    }
    Plan plan(Pos start,BlockFace entry,String destination,int budget){
        var goals=destinations.getOrDefault(start.world+"\n"+destination,List.of());
        if(goals.isEmpty())return new Plan(revision,List.of(),"DESTINATION_UNKNOWN",0);
        if(goals.size()!=1)return new Plan(revision,List.of(),"DESTINATION_DUPLICATE",0);
        if(!nodes.containsKey(start))return new Plan(revision,List.of(),"TRACK_UNKNOWN",0);
        var root=new State(start,entry);var dist=new HashMap<State,Double>();var links=new HashMap<State,Link>();
        var queue=new PriorityQueue<Queue>(Comparator.comparingDouble(Queue::distance).thenComparing(q->q.state.pos).thenComparing(q->q.state.entry.name()));
        queue.add(new Queue(root,0));dist.put(root,0.0);int visits=0;
        while(!queue.isEmpty()){
            var q=queue.remove();if(q.distance>dist.getOrDefault(q.state,Double.POSITIVE_INFINITY))continue;
            if(++visits>budget)return new Plan(revision,List.of(),"SEARCH_BUDGET",0);
            if(q.state.pos.equals(goals.getFirst())){
                var path=new ArrayList<Step>();var state=q.state;
                while(!state.equals(root)){var link=links.get(state);path.add(link.step);state=link.previous;}Collections.reverse(path);
                path.add(new Step(q.state.pos,q.state.entry,null,nodes.get(q.state.pos).shape));return new Plan(revision,path,"OK",q.distance);
            }
            var node=nodes.get(q.state.pos);if(node==null)continue;
            for(var shape:shapes(node,q.state.entry)){
                var p=ports(shape);if(node.junction&&(p.aHeight!=0||p.bHeight!=0))continue;
                var exit=p.other(q.state.entry);if(exit==null)continue;
                int height=p.height(exit);
                for(int dy:new int[]{height,height-1}){
                    var next=q.state.pos.offset(exit,dy);var target=nodes.get(next);if(target==null)continue;
                    var incoming=exit.getOppositeFace();boolean connects=false;
                    for(var ts:shapes(target,incoming)){
                        var tp=ports(ts);if(target.junction&&(tp.aHeight!=0||tp.bHeight!=0))continue;
                        if(tp.other(incoming)!=null&&dy+tp.height(incoming)==height){connects=true;break;}
                    }
                    if(!connects)continue;var n=new State(next,incoming);double cost=q.distance+(p.aHeight!=p.bHeight?Math.sqrt(2):1);
                    if(cost+1e-8<dist.getOrDefault(n,Double.POSITIVE_INFINITY)){dist.put(n,cost);links.put(n,new Link(q.state,new Step(q.state.pos,q.state.entry,exit,shape)));queue.add(new Queue(n,cost));}
                }
            }
        }return new Plan(revision,List.of(),"NO_ROUTE",0);
    }
}
