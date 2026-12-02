package net.skyworld.tcf;

import java.util.*;

/** Shared command parsing for queries, direct values, and explicit get/set forms. */
record PropertyCommand(String key,String value,boolean query) {
    static PropertyCommand parse(String[] args){
        if(args.length<3)throw new IllegalArgumentException("/train property <train> <property> [value]");
        String key=args[2].toLowerCase(Locale.ROOT);int valueAt=3;boolean query=args.length==3;
        if(Set.of("get","show","set").contains(key)){
            if(args.length<4||key.equals("set")&&args.length<5)throw new IllegalArgumentException("/train property <train> get <property> | set <property> <value>");
            query=!key.equals("set");key=args[3].toLowerCase(Locale.ROOT);valueAt=4;
        }
        String value=query?"":String.join(" ",Arrays.copyOfRange(args,valueAt,args.length));
        return new PropertyCommand(key,value,query);
    }
    String engineKey(){return key.equals("speedlimit")?"maxspeed":key;}
    String engineValue(){return Set.of("speed","maxspeed","speedlimit").contains(key)?Double.toString(Values.speed(value)):value;}
}
