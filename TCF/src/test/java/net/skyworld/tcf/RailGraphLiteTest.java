package net.skyworld.tcf;

import java.util.*;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Rail;

public final class RailGraphLiteTest {
    private static RailGraphLite.Pos p(int x,int y,int z){return new RailGraphLite.Pos("world",x,y,z);}
    private static RailGraphLite.Node node(Rail.Shape shape,boolean junction,String... destinations){return new RailGraphLite.Node(shape,junction,List.of(destinations));}
    public static void main(String[] args){
        var nodes=new HashMap<RailGraphLite.Pos,RailGraphLite.Node>();
        nodes.put(p(0,0,0),node(Rail.Shape.EAST_WEST,false));nodes.put(p(1,0,0),node(Rail.Shape.EAST_WEST,true));nodes.put(p(2,0,0),node(Rail.Shape.EAST_WEST,false,"east"));
        nodes.put(p(1,0,1),node(Rail.Shape.NORTH_SOUTH,false,"south"));
        var graph=new RailGraphLite(7,nodes);
        var east=graph.plan(p(0,0,0),BlockFace.WEST,"east",100);
        assert east.found()&&east.steps().size()==3&&east.revision()==7;
        assert east.steps().get(1).shape()==Rail.Shape.EAST_WEST;
        var south=graph.plan(p(0,0,0),BlockFace.WEST,"south",100);
        assert south.found()&&south.steps().get(1).shape()==Rail.Shape.SOUTH_WEST;
        var connection=graph.connection(p(1,0,0),BlockFace.WEST,"south",100);
        assert connection.found()&&connection.node().equals(p(1,0,0))&&connection.exit()==BlockFace.SOUTH&&connection.shape()==Rail.Shape.SOUTH_WEST;
        assert graph.connection(p(1,0,0),BlockFace.WEST,"missing",100).reason().equals("DESTINATION_UNKNOWN");
        var constantNodes=new HashMap<>(nodes);constantNodes.put(p(1,0,0),new RailGraphLite.Node(Rail.Shape.EAST_WEST,true,List.of(),List.of(new RailGraphLite.Rule("south",0,-1,SignHeader.parse("[+train]")))));
        var constantGraph=new RailGraphLite(9,constantNodes);
        assert constantGraph.plan(p(0,0,0),BlockFace.WEST,"east",100).reason().equals("NO_ROUTE"):"An upstream switch must not promise a route a constant downstream switch refuses";
        assert constantGraph.plan(p(0,0,0),BlockFace.WEST,"south",100).found();
        assert graph.plan(p(0,0,0),BlockFace.EAST,"east",100).reason().equals("NO_ROUTE"):"No instantaneous U turn";
        assert graph.plan(p(0,0,0),BlockFace.WEST,"missing",100).reason().equals("DESTINATION_UNKNOWN");
        assert graph.plan(p(0,0,0),BlockFace.WEST,"east",1).reason().equals("SEARCH_BUDGET");
        nodes.put(p(3,0,0),node(Rail.Shape.EAST_WEST,false,"east"));
        assert new RailGraphLite(8,nodes).plan(p(0,0,0),BlockFace.WEST,"east",100).reason().equals("DESTINATION_DUPLICATE");
        assert graph.nodes.size()==4:"immutable snapshot";
        var slope=Map.of(p(0,0,0),node(Rail.Shape.ASCENDING_EAST,false),p(1,1,0),node(Rail.Shape.EAST_WEST,false,"up"));
        assert new RailGraphLite(1,slope).plan(p(0,0,0),BlockFace.WEST,"up",100).found();
        assert new RailGraphLite(1,Map.of(p(0,0,0),node(Rail.Shape.EAST_WEST,false),p(1,0,0),node(Rail.Shape.NORTH_SOUTH,false,"wrong"))).plan(p(0,0,0),BlockFace.WEST,"wrong",100).reason().equals("NO_ROUTE"):"Adjacent is not connected";
        var deterministic=graph.plan(p(0,0,0),BlockFace.WEST,"south",100);
        assert deterministic.equals(south);
        System.out.println("PASS RailGraphLite directed junctions, slopes, physical connectivity, no U-turns, duplicates, budget, immutable snapshots and deterministic plans");
    }
}
