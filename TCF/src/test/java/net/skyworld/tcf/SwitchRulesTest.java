package net.skyworld.tcf;
import java.util.*;
import org.bukkit.block.BlockFace;
public final class SwitchRulesTest {
    public static void main(String[] args){
        var rows=List.of("left: tag = express","right: default");
        assert SwitchRules.select(rows,"",List.of("express")).equals("left");
        assert SwitchRules.select(rows,"",List.of()).equals("right");
        assert SwitchRules.matched(List.of("right: default","left: express"),"Depot",List.of("express")).equals("left"):"Default cannot shadow a later matching tag";
        assert SwitchRules.matched(List.of("right: default","left: t@express"),"Depot",List.of("express")).equals("left");
        assert SwitchRules.matched(List.of("express","default"),"Depot",List.of("express")).equals("implicit_left");
        assert SwitchRules.matched(List.of("north: d@Depot;Yard"),"Depot",List.of()).equals("north");
        assert SwitchRules.matched(List.of("left: default","right: default"),"Depot",List.of()).isBlank();
        assert SwitchRules.fallback(List.of("left: default","right: express")).equals("left");
        assert SwitchRules.constantDirection(List.of("east: true","south: express")).equals("east");
        assert SwitchRules.constantDirection(List.of("south: express","east: true")).isBlank():"Train-dependent conditions must not be baked into the graph";
        assert SwitchRules.constantDirection(List.of("east: default","south: express")).isBlank();
        assert SwitchRules.matched(List.of("east: !unknown = true"),"",List.of()).isBlank();
        assert SwitchRules.select(List.of("east: destination = Depot"),"Depot",List.of()).equals("east");
        assert SwitchRules.select(List.of("east: unknown = true"),"Depot",List.of()).isBlank();
        assert SwitchRules.exit("east",0,-1,0,1)==BlockFace.EAST;
        assert SwitchRules.exit("left",0,-1,0,1)==BlockFace.EAST;
        assert SwitchRules.exit("continue",0,-1,-1,0)==BlockFace.WEST;
        assert SwitchRules.exit("unknown",0,-1,-1,0)==null;
        assert RailGraphLite.flatShape(BlockFace.NORTH,null)==null;
        assert RailGraphLite.flatShape(BlockFace.NORTH,BlockFace.NORTH)==null;
        System.out.println("PASS railway switch selectors, priority/default behavior, unknown rejection and invalid/U-turn shape rejection");
    }
}
