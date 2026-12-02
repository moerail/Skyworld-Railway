package net.skyworld.tcf;
import java.util.*;
import org.bukkit.util.Vector;

record EjectSpec(Vector offset,Float yaw,Float pitch,boolean absolute,boolean configured) {
    static EjectSpec parse(List<String> lines,double facingX,double facingZ){
        boolean configured=!lines.get(2).isBlank()||!lines.get(3).isBlank();boolean absolute=lines.get(1).toLowerCase(Locale.ROOT).contains(" at");
        Vector offset=new Vector();String[] components=lines.get(2).trim().split("[,; /]+",-1);
        if(lines.get(2).isBlank())absolute=false;
        if(!lines.get(2).isBlank()){
            if(components.length!=3)throw new IllegalArgumentException("INVALID_EJECT_VECTOR");offset=new Vector(Double.parseDouble(components[0]),Double.parseDouble(components[1]),Double.parseDouble(components[2]));
            for(double v:new double[]{offset.getX(),offset.getY(),offset.getZ()})Values.finite(v,-30000000,30000000);
        }
        Float yaw=null,pitch=null;String angles=lines.get(3).trim();if(!angles.isBlank()){var parts=angles.split("[,; /]+");if(parts.length>2)throw new IllegalArgumentException("INVALID_EJECT_ROTATION");yaw=Float.parseFloat(parts[0]);pitch=parts.length>1?Float.parseFloat(parts[1]):0;Values.finite(yaw,-360000,360000);Values.finite(pitch,-90,90);}
        if(!absolute){if(offset.length()>10)offset.normalize().multiply(10);double signYaw=Math.toDegrees(Math.atan2(facingX,-facingZ)),r=Math.toRadians(signYaw),x=offset.getX(),z=offset.getZ();offset.setX(x*Math.sin(r)-z*Math.cos(r));offset.setZ(-x*Math.cos(r)-z*Math.sin(r));if(yaw!=null)yaw+=(float)signYaw+90;}
        return new EjectSpec(offset,yaw,pitch,absolute,configured);
    }
}
