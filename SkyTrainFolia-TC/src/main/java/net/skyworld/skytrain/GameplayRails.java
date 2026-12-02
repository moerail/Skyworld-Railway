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
            double facingX,double facingZ,boolean powerKnown,boolean powered,int powerMask,String passengerMessage) {
        public SignView(String key,String world,int x,int y,int z,Side side,List<String> lines,double facingX,double facingZ,boolean powerKnown,boolean powered,int powerMask){this(key,world,x,y,z,side,lines,facingX,facingZ,powerKnown,powered,powerMask,null);}
        public SignView(String key,String world,int x,int y,int z,Side side,List<String> lines,double facingX,double facingZ,boolean powerKnown,boolean powered){this(key,world,x,y,z,side,lines,facingX,facingZ,powerKnown,powered,-1);}
    }
    public record Probe(Block rail,double distance,double centreDistance,Location position,Vector direction) {}
    public record Trace(List<Probe> probes,double distance,boolean complete) {}
    public record StationTarget(Location center,org.bukkit.block.data.Rail.Shape shape,String world,int x,int y,int z) {}
    public static java.util.concurrent.CompletableFuture<StationTarget> stationTarget(SignView sign,Vector incoming,double offset){
        var result=new java.util.concurrent.CompletableFuture<StationTarget>();var world=Bukkit.getWorld(sign.world());if(world==null){result.complete(null);return result;}
        Runnable capture=()->{try{var rail=railFor(world.getBlockAt(sign.x(),sign.y(),sign.z()));if(rail==null||!readable(rail)||!(rail.getBlockData() instanceof Rail data)){result.complete(null);return;}
            var center=walk(rail.getLocation().add(.5,.0625,.5),incoming,0);if(center!=null&&offset!=0)center=walk(center,incoming.clone().multiply(offset<0?-1:1),Math.abs(offset));
            result.complete(center==null?null:new StationTarget(center,data.getShape(),world.getName(),rail.getX(),rail.getY(),rail.getZ()));
        }catch(RuntimeException ex){result.completeExceptionally(ex);}};
        if(Bukkit.isOwnedByCurrentRegion(world.getBlockAt(sign.x(),sign.y(),sign.z()).getLocation()))capture.run();
        else{var plugin=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");if(plugin==null||!plugin.isEnabled())result.complete(null);else Bukkit.getRegionScheduler().run(plugin,world,sign.x()>>4,sign.z()>>4,t->capture.run());}return result;
    }
    public static boolean readable(Block b){return RailSignAccess.readable(b);}
    public static Block railAt(Location l){var r=RailMath.findRail(l);return r==null?null:r.block;}
    public static Block railFor(Block sign){return RailSignAccess.railFor(sign);}
    public static boolean sidePower(SignView sign,BlockFace face){
        if(sign.powerMask()>=0)return (sign.powerMask()&(1<<face.ordinal()))!=0;
        var world=Bukkit.getWorld(sign.world());if(world==null)return false;var block=world.getBlockAt(sign.x(),sign.y(),sign.z());
        return readable(block)&&SignPower.get(block,face,true)==SignPower.State.ON;
    }
    public static boolean stationOutput(SignView sign,boolean powered){
        var world=Bukkit.getWorld(sign.world());if(world==null)return false;var block=world.getBlockAt(sign.x(),sign.y(),sign.z());
        if(readable(block))return StationOutput.apply(block,powered,b->false);
        var plugin=Bukkit.getPluginManager().getPlugin("SkyTrainFolia");if(plugin==null||!plugin.isEnabled()||!world.isChunkLoaded(sign.x()>>4,sign.z()>>4))return false;
        Bukkit.getRegionScheduler().run(plugin,world,sign.x()>>4,sign.z()>>4,t->StationOutput.apply(block,powered,b->false));return true;
    }
    public static Location walk(Location from,Vector direction,double distance){
        var walker=VanillaRailWalker.at(from,direction);return walker!=null&&walker.move(distance)?walker.position():null;
    }
    public static Vector direction(Block rail,Vector preference){var info=readable(rail)?RailMath.findRail(rail):null;return info==null?new Vector():RailMath.direction(info.rail.getShape(),preference);}
    public static double signedDistance(Location from,Location to,Vector direction,double maximum){
        if(!from.getWorld().equals(to.getWorld()))return Double.NaN;
        boolean back=to.toVector().subtract(from.toVector()).dot(direction)<0;
        double a=distance(from,to,back?direction.clone().multiply(-1):direction,maximum);
        if(Double.isFinite(a))return back?-a:a;
        a=distance(from,to,back?direction:direction.clone().multiply(-1),maximum);return Double.isFinite(a)?back?a:-a:Double.NaN;
    }
    private static double distance(Location from,Location to,Vector direction,double maximum){
        var target=RailMath.findRail(to);var walker=VanillaRailWalker.at(from,direction);if(target==null||walker==null)return Double.NaN;
        for(double moved=0;moved<=maximum;moved+=.125){var point=walker.trackPosition();
            if(point.railX==target.block.getX()&&point.railY==target.block.getY()&&point.railZ==target.block.getZ()){
                var delta=to.toVector().subtract(walker.position().toVector());if(delta.dot(walker.direction())>=-.00001)return moved+delta.length();
            }
            if(!walker.move(.125))break;
        }return Double.NaN;
    }
    public static SignView live(SignView previous){
        var world=Bukkit.getWorld(previous.world());if(world==null)return null;var block=world.getBlockAt(previous.x(),previous.y(),previous.z());if(!readable(block)||!(block.getState() instanceof Sign sign))return null;
        var f=RailSignAccess.facing(block,previous.side());var power=SignPower.read(block);boolean known=power!=null;int mask=known?power.sides().stream().mapToInt(face->1<<face.ordinal()).reduce(0,(a,b)->a|b):-1;
        return captureMessage(new SignView(previous.key(),previous.world(),previous.x(),previous.y(),previous.z(),previous.side(),Arrays.stream(sign.getSide(previous.side()).getLines()).map(s->ChatColor.stripColor(s).trim()).toList(),f.getX(),f.getZ(),known,known&&power.powered(),mask));
    }
    public static String announcement(SignView view){
        if(view.passengerMessage()!=null)return view.passengerMessage();
        var world=Bukkit.getWorld(view.world());if(world==null)return "";var block=world.getBlockAt(view.x(),view.y(),view.z());if(!readable(block)||!(block.getState() instanceof Sign sign))return "";
        var lines=sign.getSide(view.side()).getLines();return ChatColor.translateAlternateColorCodes('&',lines[2]+lines[3]+String.join("",extraLines(view)));
    }
    private static SignView captureMessage(SignView view){
        if(!view.lines().get(1).trim().equalsIgnoreCase("announce"))return view;
        return new SignView(view.key(),view.world(),view.x(),view.y(),view.z(),view.side(),view.lines(),view.facingX(),view.facingZ(),view.powerKnown(),view.powered(),view.powerMask(),announcement(view));
    }
    public static List<String> extraLines(SignView view){
        var world=Bukkit.getWorld(view.world());if(world==null)return List.of();var out=new ArrayList<String>();
        for(int depth=1;depth<=32&&view.y()-depth>=world.getMinHeight();depth++){
            var block=world.getBlockAt(view.x(),view.y()-depth,view.z());if(!readable(block)||!(block.getState() instanceof Sign sign))break;
            var face=RailSignAccess.facing(block,view.side());if(Math.abs(face.getX()-view.facingX())>.01||Math.abs(face.getZ()-view.facingZ())>.01)break;
            var lines=sign.getSide(view.side()).getLines();String header=ChatColor.stripColor(lines[0]).trim().toLowerCase(java.util.Locale.ROOT);
            if(header.startsWith("[")&&header.endsWith("]")&&(header.contains("train")||header.contains("cart")||header.contains("tcf")))break;
            out.addAll(java.util.Arrays.asList(lines));
        }return List.copyOf(out);
    }
    public static double straightLength(Location from,Vector direction){
        var trace=trace(from,direction,20);for(var probe:trace.probes())if(probe.direction().dot(direction.clone().normalize())<.75)return Math.max(.1,probe.distance());return Math.max(.1,trace.distance());
    }
    public static List<SignView> signs(Block rail){
        var out=new ArrayList<SignView>();
        for(var b:RailSignAccess.signsFor(rail))if(b.getState() instanceof Sign sign)for(var side:Side.values()){
            var f=RailSignAccess.facing(b,side);var power=SignPower.read(b);boolean known=power!=null;int mask=known?power.sides().stream().mapToInt(face->1<<face.ordinal()).reduce(0,(a,c)->a|c):-1;
            out.add(captureMessage(new SignView(RailSignAccess.key(b)+":"+side,b.getWorld().getName(),b.getX(),b.getY(),b.getZ(),side,
                    Arrays.stream(sign.getSide(side).getLines()).map(s->ChatColor.stripColor(s).trim()).toList(),f.getX(),f.getZ(),known,known&&power.powered(),mask)));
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
