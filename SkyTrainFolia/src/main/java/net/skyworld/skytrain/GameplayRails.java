package net.skyworld.skytrain;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rail;
import org.bukkit.block.sign.Side;
import org.bukkit.util.Vector;

/** Public, region-owned rail primitives shared with gameplay plugins. No mutable train internals. */
public final class GameplayRails {
    private GameplayRails() {}
    public record SignView(String key, String world,int x,int y,int z,Side side,List<String> lines,
            double facingX,double facingZ,boolean powerKnown,boolean powered) {}
    public record Probe(Block rail,double distance,double centreDistance,Location position,Vector direction) {}
    public record Trace(List<Probe> probes,double distance,boolean complete) {}
    public static boolean readable(Block b){return RailSignAccess.readable(b);}
    public static Block railAt(Location l){var r=RailMath.findRail(l);return r==null?null:r.block;}
    public static Block railFor(Block sign){return RailSignAccess.railFor(sign);}
    public static List<SignView> signs(Block rail){
        var out=new ArrayList<SignView>();
        for(var b:RailSignAccess.signsFor(rail))if(b.getState() instanceof Sign sign)for(var side:Side.values()){
            var f=RailSignAccess.facing(b,side);boolean known=RailSignAccess.powerReadable(b);
            out.add(new SignView(RailSignAccess.key(b)+":"+side,b.getWorld().getName(),b.getX(),b.getY(),b.getZ(),side,
                    Arrays.stream(sign.getSide(side).getLines()).map(s->ChatColor.stripColor(s).trim()).toList(),f.getX(),f.getZ(),known,known&&RailSignAccess.powered(b)));
        }
        return List.copyOf(out);
    }
    public static Trace trace(Location from,Vector direction,double distance){
        if(!Double.isFinite(distance)||distance<0||distance>512)throw new IllegalArgumentException("Trace range");
        var walker=VanillaRailWalker.at(from,direction);if(walker==null)return new Trace(List.of(),0,false);
        var out=new ArrayList<Probe>();String last="";double moved=0;
        while(true){var p=walker.trackPosition();var b=from.getWorld().getBlockAt(p.railX,p.railY,p.railZ);
            String key=RailSignAccess.key(b);if(!key.equals(last)){
                var middle=VanillaRailWalker.at(b.getLocation().add(.5,.0625,.5),walker.direction());
                var delta=middle==null?new Vector():middle.position().toVector().subtract(walker.position().toVector());
                double centre=moved+Math.copySign(delta.length(),delta.dot(walker.direction()));
                out.add(new Probe(b,moved,centre,walker.position(),walker.direction()));last=key;
            }
            if(moved>=distance-.00001)return new Trace(List.copyOf(out),moved,true);
            double step=Math.min(.25,distance-moved);var next=walker.copy();if(!next.move(step))return new Trace(List.copyOf(out),moved,false);walker=next;moved+=step;
        }
    }
    /** Only vanilla switcher rails; STF registered switches retain their own actuator and locks. */
    public static boolean shape(Block b,Rail.Shape shape){
        if(!readable(b)||!(b.getBlockData() instanceof Rail rail)||!rail.getShapes().contains(shape))return false;
        var stf=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");
        if(stf instanceof SkyTrainPlugin p&&!p.querySwitchGeometry(b.getWorld().getName(),b.getX(),b.getY(),b.getZ()).isEmpty())return false;
        if(rail.getShape()!=shape){rail.setShape(shape);b.setBlockData(rail,false);}return true;
    }
}
