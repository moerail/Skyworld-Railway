package net.skyworld.tcf;
import java.util.*;

/** Native spawn options on row two, ordinary-cart train pattern across rows three/four. */
record SpawnSpec(int members,double speed,double interval,boolean reverse,Center center) {
    enum Center { AUTO,MIDDLE,LEFT,RIGHT }
    static SpawnSpec parse(List<String> lines){
        String third=lines.get(2).trim(),fourth=lines.get(3).trim();String first=third.split(" +")[0];
        boolean legacy=!fourth.isBlank()&&StationDirection.normalize(first)!=null;
        String composition=(legacy?fourth:third+fourth).replace(" ","").toLowerCase(Locale.ROOT);Center center=Center.AUTO;
        if(!composition.isEmpty()&&"[<({".indexOf(composition.charAt(0))>=0){
            char closing=switch(composition.charAt(0)){case '['->']';case '<'->'>';case '('->')';default->'}';};
            if(composition.charAt(composition.length()-1)==closing){center=Center.MIDDLE;composition=composition.substring(1,composition.length()-1);}
            else if(composition.indexOf(closing)<0){center=Center.RIGHT;composition=composition.substring(1);}
        }else if(!composition.matches(".*[\\[<({].*")&&!composition.isEmpty()&&"]>)}".indexOf(composition.charAt(composition.length()-1))>=0){center=Center.LEFT;composition=composition.substring(0,composition.length()-1);}
        int count;if(composition.matches("[0-9]+"))count=Integer.parseInt(composition); // Earlier preview extension.
        else{var parser=new Pattern(composition);count=parser.sequence('\0');if(parser.index!=composition.length())throw new IllegalArgumentException("UNSUPPORTED_SPAWN_COMPOSITION");}
        Values.finite(count,1,32);double speed=0,interval=0;boolean reverse=false;
        String[] options=lines.get(1).trim().split(" +");
        if(legacy){var departure=Operations.departure(third,.4);if(!Set.of("","continue","reverse").contains(departure.direction()))throw new IllegalArgumentException("UNSUPPORTED_LEGACY_SPAWN_DIRECTION");speed=departure.speed();reverse=departure.direction().equals("reverse");if(options.length>1)interval=Values.seconds(options[1]);}
        else if(options.length==2){if(options[1].contains(":"))interval=Values.seconds(options[1]);else speed=Values.signedSpeed(options[1]);}
        else if(options.length==3){if(options[1].contains(":")){interval=Values.seconds(options[1]);speed=Values.signedSpeed(options[2]);}else{speed=Values.signedSpeed(options[1]);interval=Values.seconds(options[2]);}}
        else if(options.length>3)throw new IllegalArgumentException("UNSUPPORTED_SPAWN_OPTIONS");
        if(speed<0){reverse=!reverse;speed=-speed;}
        return new SpawnSpec(count,speed,interval,reverse,center);
    }
    static boolean trigger(SignHeader header,boolean known,boolean power,Boolean previous){
        if(header.always())return previous==null||known&&previous!=power;
        return header.triggered(known,power,previous,previous==null);
    }
    private static final class Pattern {
        final String text;int index;
        Pattern(String text){this.text=text;}
        int sequence(char closing){int result=0;boolean closed=closing=='\0';while(index<text.length()){
            char c=text.charAt(index);if(c==closing){index++;closed=true;break;}
            int start=index;while(index<text.length()&&Character.isDigit(text.charAt(index)))index++;
            int amount=index==start?1:Integer.parseInt(text.substring(start,index));if(index>=text.length())throw new IllegalArgumentException("UNSUPPORTED_SPAWN_COMPOSITION");
            c=text.charAt(index++);int members;if(c=='m')members=1;else if("[<({".indexOf(c)>=0)members=sequence(switch(c){case '['->']';case '<'->'>';case '('->')';default->'}';});else throw new IllegalArgumentException("UNSUPPORTED_SPAWN_COMPOSITION");
            long total=(long)result+(long)amount*members;Values.finite(total,0,32);result=(int)total;
        }if(!closed)throw new IllegalArgumentException("UNSUPPORTED_SPAWN_COMPOSITION");return result;}
    }
}
