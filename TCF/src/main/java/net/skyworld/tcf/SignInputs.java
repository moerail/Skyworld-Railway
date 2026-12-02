package net.skyworld.tcf;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import net.skyworld.skytrain.GameplayRails;

final class SignInputs {
    static boolean powered(GameplayRails.SignView sign,BlockFace face){var h=SignHeader.parse(sign.lines().get(0));return h!=null&&!h.never()&&(h.always()||sign.powerKnown()&&(GameplayRails.sidePower(sign,face)!=h.inverted()));}
    static int mask(GameplayRails.SignView sign){int mask=0;for(var face:new BlockFace[]{BlockFace.NORTH,BlockFace.EAST,BlockFace.SOUTH,BlockFace.WEST})if(powered(sign,face))mask|=1<<face.ordinal();return mask;}
    /** Null = inactive, empty = center, compass direction = launch toward that powered side. */
    static String stationInstruction(GameplayRails.SignView sign,Vector motion){
        var h=SignHeader.parse(sign.lines().get(0));if(h==null||!h.active(sign.powerKnown(),sign.powered()))return null;
        boolean diagonal=Math.abs(Math.abs(motion.getX())-Math.abs(motion.getZ()))<.05;
        boolean alongX=diagonal?Math.abs(sign.facingZ())>.5:Math.abs(motion.getX())>Math.abs(motion.getZ());
        BlockFace a=alongX?BlockFace.WEST:BlockFace.NORTH,b=a.getOppositeFace();boolean pa=powered(sign,a),pb=powered(sign,b);
        return pa!=pb?(pa?a:b).name().toLowerCase(java.util.Locale.ROOT):"";
    }
    static double centerShift(double length,double offset,Vector motion,double faceX,double faceZ){
        var axis=motion.clone();if(axis.getX()+axis.getY()+axis.getZ()<0)axis.multiply(-1);
        if(axis.dot(new Vector(faceZ,0,faceX))<0)axis.multiply(-1);
        return Math.max(0,length-1)*.5+(axis.dot(motion)<0?offset:-offset);
    }
}
