package net.skyworld.tcf;
import java.util.*;
import java.util.regex.Pattern;

record StationSpec(String direction,double speed,double delay,double offset,boolean route,LaunchConfig config) {
    private static final Pattern OFFSET=Pattern.compile("(?:^|\\s|[a-zA-Z])((-)?[\\d.,]+)m(?:$|\\s|[0-9\\-])");
    static StationSpec parse(List<String> lines,double fallback,double limit){
        var tokens=lines.get(3).trim().toLowerCase(Locale.ROOT).split(" +");String direction="";double speed=fallback;boolean route=false;
        for(int i=0;i<tokens.length;i++){
            String token=tokens[i];if(token.isBlank())continue;if(token.equals("route")){route=true;continue;}
            String normalized=StationDirection.normalize(token);if(normalized!=null){direction=normalized;continue;}
            if(token.equals("max")){speed=limit;continue;}
            if(i+1<tokens.length&&tokens[i+1].contains("/")){token+=" "+tokens[++i];}
            speed=Values.signedSpeed(token);
        }
        if(speed<0){direction=opposite(direction.isBlank()?"continue":direction);speed=-speed;}
        String config=lines.get(1).trim().replaceFirst("^[a-zA-Z ]+","");double offset=0;var matcher=OFFSET.matcher(config);
        if(matcher.find()){offset=Double.parseDouble(matcher.group(1).replace(',','.'));int start=matcher.start(1),end=matcher.end(1)+1;config=config.substring(0,start)+" "+config.substring(end);}
        Values.finite(offset,-128,128);
        return new StationSpec(direction,speed,Values.seconds(lines.get(2)),offset,route,LaunchConfig.parse(config.trim()));
    }
    static String opposite(String direction){return switch(direction){case "continue"->"reverse";case "reverse"->"continue";case "left"->"right";case "right"->"left";case "north"->"south";case "south"->"north";case "east"->"west";case "west"->"east";default->direction;};}
}
