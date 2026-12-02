package net.skyworld.tcf;

public final class SignSemanticsTest {
    public static void main(String[] args){
        assert SignHeader.parse("[+train]").active(false,false);
        assert !SignHeader.parse("[-train]").active(true,true);
        assert SignHeader.parse("[!train]").active(true,false);
        assert !SignHeader.parse("[train]").active(false,true):"Unknown power must not activate";
        assert SignHeader.parse("[/train]").triggered(true,true,false,false);
        assert !SignHeader.parse("[/train]").triggered(true,true,null,true):"Entering a high input is not an edge";
        assert SignHeader.parse("[\\train]").triggered(true,false,true,false);
        assert SignHeader.parse("[train:n]").allows(0,1,0,-1);
        assert !SignHeader.parse("[train:n]").allows(0,-1,0,-1);
        assert SignHeader.parse("[stf]")==null;
        assert SignHeader.parse("[cart]").cart();
        assert Math.abs(Values.speed("28.8km/h")-.4)<1e-9;
        assert Math.abs(Values.speed("8m/s")-.4)<1e-9;
        assert Values.seconds("1:30")==90;
        assert Values.seconds("500ms")==.5;
        assert Math.abs(Operations.departure("continue 28.8km/h",.2).speed()-.4)<1e-9;
        assert Operations.departure("reverse",.2).direction().equals("reverse");
        for(String value:new String[]{"NaN","Infinity","-1","101"}){boolean rejected=false;try{Values.speed(value);}catch(IllegalArgumentException ex){rejected=true;}assert rejected:value;}
        System.out.println("PASS sign level/edge/unknown power, entry filters, separate headers, speed units, finite bounds and dwell/departure parsing");
    }
}
