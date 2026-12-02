package net.skyworld.skytrain;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.block.data.Rail;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;

public final class TcNativeActionsTest {
    public static void main(String[] args)throws Exception{
        RailSignAccessTest.main(args);RailSignAccessTest.owned=true;RailSignAccessTest.loaded=true;
        UUID worldId=UUID.randomUUID();
        RailSignAccessTest.world=RailSignAccessTest.proxy(org.bukkit.World.class,(method,values)->switch(method){case "getName"->"native";case "getUID"->worldId;case "getMinHeight"->-64;case "getMaxHeight"->320;case "isChunkLoaded"->true;case "getBlockAt"->values[0] instanceof Location l?RailSignAccessTest.block(l.getBlockX(),l.getBlockY(),l.getBlockZ()):RailSignAccessTest.block((int)values[0],(int)values[1],(int)values[2]);default->null;});
        RailSignAccessTest.data.clear();for(int z=-20;z<=20;z++){Rail rail=RailSignAccessTest.proxy(Rail.class,(method,values)->method.equals("getShape")?Rail.Shape.NORTH_SOUTH:null);RailSignAccessTest.data.put(RailSignAccessTest.key(0,64,z),rail);}
        var path=TrainRailPath.create(new Location(RailSignAccessTest.world,.5,64.0625,5.5),new Vector(0,0,1),false,3);
        assert path!=null;assert Math.abs(path.centerLocation().getZ()-4)<1e-8;assert Math.abs(path.centerDistance(new Location(RailSignAccessTest.world,.5,64.0625,5),false)-1)<1e-8;
        assert path.centerDistance(new Location(RailSignAccessTest.world,.5,64.0625,5),true)<0;
        assert path.railContacts(false).stream().anyMatch(r->r.z()==3):"Group occupancy includes rails between carts";
        var props=TrainProperties.defaults();props.setRoute(List.of("A","B","A","C"));props.setDestination("A");props.setDestination("B");props.setDestination("A");assert props.routeIndex==2;props.setDestination("C");assert props.routeIndex==3;
        var yaml=new YamlConfiguration();props.save(yaml,"properties");var restored=TrainProperties.load(yaml.getConfigurationSection("properties"));assert restored.routeIndex==3&&restored.destination.equals("C");
        System.out.println("PASS consist centre/arc distance, complete group rail footprint and repeated-destination route-index persistence");
    }
}
