package net.skyworld.tcf;
import java.util.*;
import org.bukkit.util.Vector;

public final class NativeSignsSpecTest {
    private static List<String> sign(String type,String third,String fourth){return List.of("[+train]",type,third,fourth);}
    private static void close(double a,double b){assert Math.abs(a-b)<1e-8:a+" != "+b;}
    public static void main(String[] args){
        close(Values.speed("36kmph"),.5);close(Values.signedSpeed("-20mi/h"),-.44704);close(Values.speed("32.8ft/s"),.5);
        assert LaunchConfig.parse("20tl").ticks()==20&&LaunchConfig.parse("20tl").linear();assert LaunchConfig.parse("10sb").ticks()==200;
        close(LaunchConfig.parse("5m/s/s").acceleration(),.0125);close(LaunchConfig.parse("1g").acceleration(),.024525);
        var linear=new LaunchFunction.Linear();linear.setVelocityRange(.1,.3);linear.configure(LaunchConfig.parse("10tl"));close(linear.getDistance(10),2.2);close(linear.getDistance(10)-linear.getDistance(9),.3);
        var bezier=new LaunchFunction.Bezier();bezier.setVelocityRange(.1,.3);bezier.configure(LaunchConfig.parse("10tb"));close(bezier.getDistance(10),2.2);
        bezier.configure(LaunchConfig.distance(6));close(bezier.getTotalDistance(),6);
        var station=StationSpec.parse(sign("station 2m 10l","1:05","route max backward"),10,.4);
        assert station.route()&&station.direction().equals("reverse")&&station.delay()==65;close(station.offset(),2);close(station.config().distance(),10);assert station.config().linear();close(station.speed(),.4);
        var bare=StationSpec.parse(sign("station","10s","route"),10,.4);assert bare.route()&&bare.direction().isEmpty()&&bare.speed()==10;
        close(SignInputs.centerShift(3.2,0,new Vector(1,0,0),0,-1),1.1);close(SignInputs.centerShift(3.2,2,new Vector(1,0,0),0,1),-.9);
        var swapped=SpawnSpec.parse(sign("spawn 00:05 -0.2","mm","m"));assert swapped.reverse()&&swapped.speed()==.2&&swapped.interval()==5;
        var middle=SpawnSpec.parse(sign("spawn","[3m]",""));assert middle.members()==3&&middle.center()==SpawnSpec.Center.MIDDLE;
        assert SpawnSpec.parse(sign("spawn","2[mm]","")).members()==4;
        assert SpawnSpec.parse(sign("spawn","mmm]","")).center()==SpawnSpec.Center.LEFT;
        assert SpawnSpec.parse(sign("spawn","[mmm","")).center()==SpawnSpec.Center.RIGHT;
        boolean empty=false;try{SpawnSpec.parse(sign("spawn","",""));}catch(IllegalArgumentException e){empty=true;}assert empty:"Empty TC compositions do not invent a cart";
        var route=List.of("A","B","A","C");assert DestinationSpec.next("A","","A",route,2,false).equals("C");
        assert DestinationSpec.next("A","Override","Other",route,0,true).equals("Override");
        assert DestinationSpec.next("A","","A",List.of(),0,false)==null;
        assert DestinationSpec.next("","New","Other",route,0,false).equals("New");
        var eject=EjectSpec.parse(sign("eject","20/0/0","90/10"),0,-1);close(eject.offset().length(),10);close(eject.yaw(),180);close(eject.pitch(),10);
        var absolute=EjectSpec.parse(sign("eject at","20/64/5","90"),0,-1);assert absolute.absolute();close(absolute.offset().getX(),20);close(absolute.yaw(),90);
        System.out.println("PASS native station config/offset/route/max, TC launch function calibration and units, energy, spawn order/composition/centering, destination cursor semantics and eject coordinates");
    }
}
