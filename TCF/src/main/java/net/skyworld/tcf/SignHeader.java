package net.skyworld.tcf;

import java.util.Locale;

/** TrainCarts train/cart headers, redstone modes and absolute entry filters. */
record SignHeader(boolean cart,boolean always,boolean never,boolean inverted,boolean rising,boolean falling,String directions) {
    static SignHeader parse(String line){
        if(line==null)return null;String s=line.trim().toLowerCase(Locale.ROOT);
        if(!s.startsWith("[")||!s.endsWith("]"))return null;s=s.substring(1,s.length()-1);
        boolean on=false,off=false,inv=false,rise=false,fall=false;int i=0;
        while(i<s.length()&&"+!- /\\".indexOf(s.charAt(i))>=0){switch(s.charAt(i++)){case '+'->on=true;case '-'->off=true;case '!'->inv=true;case '/'->rise=true;case '\\'->fall=true;}}
        s=s.substring(i);String[] parts=s.split(":",2);
        if(!parts[0].equals("train")&&!parts[0].equals("cart")&&!parts[0].equals("tcf"))return null;
        if(on&&off)throw new IllegalArgumentException("Conflicting header modes");
        return new SignHeader(parts[0].equals("cart"),on,off,inv,rise,fall,parts.length==2?parts[1]:"");
    }
    boolean active(boolean known,boolean power){return !never&&(always||known&&(power!=inverted));}
    boolean triggered(boolean known,boolean power,Boolean previous,boolean entering){
        if(never)return false;if(rising||falling)return known&&previous!=null&&power!=previous&&((power&&rising)||(!power&&falling));
        return active(known,power)&&(entering||previous!=null&&power!=previous);
    }
    boolean allows(double dx,double dz,double facingX,double facingZ){
        if(directions.isBlank()||directions.equals("all")||directions.equals("*"))return true;
        for(String part:directions.split("[, ]+")){
            double x=0,z=0;switch(part){case "n","north"->z=-1;case "s","south"->z=1;case "e","east"->x=1;case "w","west"->x=-1;
                case "f","forward"->{x=facingX;z=facingZ;}case "b","back"->{x=-facingX;z=-facingZ;}case "l","left"->{x=-facingZ;z=facingX;}case "r","right"->{x=facingZ;z=-facingX;}default->{continue;}}
            if(x*dx+z*dz<-.1)return true;
        }return false;
    }
}
