package net.skyworld.tcf;

import java.util.*;
import org.bukkit.block.BlockFace;

/** Deliberately bounded railway selector grammar; unknown conditions never match. */
final class SwitchRules {
    static List<String> rows(net.skyworld.skytrain.GameplayRails.SignView sign){var rows=new ArrayList<>(sign.lines().subList(2,4));rows.addAll(net.skyworld.skytrain.GameplayRails.extraLines(sign));return rows;}
    static String select(List<String> rows,String destination,List<String> tags){
        String match=matched(rows,destination,tags);return match.isBlank()?fallback(rows):match;
    }
    static String matched(List<String> rows,String destination,List<String> tags){
        for(int i=0;i<rows.size();i++){var row=rows.get(i);int colon=row.indexOf(':');
            if(i>=2&&colon<0)continue;
            String direction=colon<0?(i==0?"implicit_left":"implicit_right"):row.substring(0,colon).trim().toLowerCase(Locale.ROOT);
            String condition=(colon<0?row:row.substring(colon+1)).trim();
            if(condition.isBlank()||condition.equalsIgnoreCase("default")||condition.equalsIgnoreCase("def"))continue;
            if(matches(condition,destination,tags))return direction;
        }return "";
    }
    static String fallback(List<String> rows){
        if(rows.stream().allMatch(String::isBlank))return "";
        boolean primary=rows.subList(0,Math.min(2,rows.size())).stream().anyMatch(s->!s.isBlank());
        for(int i=0;i<rows.size();i++){var row=rows.get(i);int colon=row.indexOf(':');String condition=(colon<0?row:row.substring(colon+1)).trim();
            if(i<2&&!primary||i>=2&&colon<0)continue;
            if(condition.isBlank()||condition.equalsIgnoreCase("default")||condition.equalsIgnoreCase("def"))return colon<0?(i==0?"implicit_left":"implicit_right"):row.substring(0,colon).trim().toLowerCase(Locale.ROOT);
        }return "";
    }
    static String constantDirection(List<String> rows){
        for(int i=0;i<rows.size();i++){var row=rows.get(i);int colon=row.indexOf(':');String condition=(colon<0?row:row.substring(colon+1)).trim().toLowerCase(Locale.ROOT);
            if(i>=2&&colon<0)continue;
            if(condition.isBlank()||Set.of("def","default","false","!true").contains(condition))continue;
            if(!Set.of("true","!false").contains(condition))return ""; // A train-dependent statement must defer to runtime.
            return colon<0?(i==0?"implicit_left":"implicit_right"):row.substring(0,colon).trim().toLowerCase(Locale.ROOT);
        }return "";
    }
    static boolean matches(String condition,String destination,List<String> tags){
            if(condition.startsWith("!")){
                String operand=condition.substring(1);int eq=operand.indexOf('=');
                if(eq>=0&&!Set.of("tag","destination").contains(operand.substring(0,eq).trim().toLowerCase(Locale.ROOT)))return false;
                return !matches(operand,destination,tags);
            }
            if(condition.equalsIgnoreCase("true"))return true;if(condition.equalsIgnoreCase("false"))return false;
            if(condition.equalsIgnoreCase("destination"))return !destination.isBlank();
            if(condition.startsWith("d@"))return Arrays.stream(condition.substring(2).split(";",-1)).anyMatch(destination::equals);
            if(condition.startsWith("t@")||condition.startsWith("tag@"))condition=condition.substring(condition.indexOf('@')+1);
            int equals=condition.indexOf('=');if(equals<0){for(var value:condition.split(";"))if(tags.stream().anyMatch(t->t.equalsIgnoreCase(value)))return true;return false;}
            String key=condition.substring(0,equals).trim().toLowerCase(Locale.ROOT),value=condition.substring(equals+1).trim();
            return key.equals("destination")&&destination.equals(value)||key.equals("tag")&&tags.stream().anyMatch(t->t.equalsIgnoreCase(value));
    }
    static BlockFace exit(String name,double faceX,double faceZ,double motionX,double motionZ){
        double x=0,z=0;switch(name){case "n","north"->z=-1;case "s","south"->z=1;case "e","east"->x=1;case "w","west"->x=-1;
            case "left","l","implicit_left"->{x=-faceZ;z=faceX;}case "right","r","implicit_right"->{x=faceZ;z=-faceX;}
            case "forward","front","f"->{x=-faceX;z=-faceZ;}case "backward","back","b"->{x=faceX;z=faceZ;}
            case "continue"->{x=motionX;z=motionZ;}case "reverse"->{x=-motionX;z=-motionZ;}default->{return null;}}
        return Math.abs(x)>Math.abs(z)?x>0?BlockFace.EAST:BlockFace.WEST:z>0?BlockFace.SOUTH:BlockFace.NORTH;
    }
}
