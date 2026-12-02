package net.skyworld.tcf;
import java.util.*;

/** Native launcher rows: curve, formatted velocity/energy, legacy launch direction. */
record LaunchSpec(String direction,double speed,Double speedLimit,LaunchConfig config) {
    static LaunchSpec parse(List<String> lines,double fallback,double currentSpeed){return parse(lines,fallback,currentSpeed,.4);}
    static LaunchSpec parse(List<String> lines,double fallback,double currentSpeed,double currentLimit){
        String[] instruction=lines.get(1).trim().split(" +",2);var config=LaunchConfig.parse(instruction.length>1?instruction[1]:"");
        String text=lines.get(2).trim().toLowerCase(Locale.ROOT),direction=lines.get(3).trim().toLowerCase(Locale.ROOT);
        String first=text.split(" +")[0];
        if(direction.isBlank()&&StationDirection.normalize(first)!=null&&!first.isBlank()){
            var legacy=Operations.departure(text,fallback);return new LaunchSpec(legacy.direction().isBlank()?"continue":legacy.direction(),legacy.speed(),null,config);
        }
        String normalized=direction.isBlank()?"continue":StationDirection.normalize(direction);if(normalized==null)throw new IllegalArgumentException("INVALID_LAUNCH_DIRECTION");if(normalized.isBlank())normalized="continue";
        boolean setLimit=text.startsWith("speedlimit ")||text.startsWith("maxspeed ");if(setLimit)text=text.substring(text.indexOf(' ')+1).trim();
        Double limit=null;double velocity=fallback;boolean twoValues=false;
        for(int i=0;i<text.length();i++)if(text.charAt(i)==' '){String a=text.substring(0,i).trim(),b=text.substring(i+1).trim();
            try{double speed=Values.signedSpeed(a),energy=Values.signedSpeed(b);limit=Math.max(0,speed+(relative(a)?currentLimit:0));velocity=speed+energy;twoValues=true;break;}catch(IllegalArgumentException ignored){}
        }
        if(!twoValues&&!text.isBlank()){
            double value=Values.signedSpeed(text);velocity=value+(relative(text)?currentSpeed:0);
            if(setLimit)limit=Math.max(0,value+(relative(text)?currentLimit:0));
        }else if(!twoValues&&setLimit)limit=fallback;
        if(velocity<0){normalized=StationSpec.opposite(normalized);velocity=-velocity;}
        return new LaunchSpec(normalized,Values.finite(velocity,0,100),limit,config);
    }
    private static boolean relative(String text){return text.startsWith("+")||text.startsWith("-");}
}