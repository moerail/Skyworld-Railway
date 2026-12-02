package net.skyworld.tcf;
import java.util.List;
public final class LaunchSpecTest {
    public static void main(String[] args){
        var nativeSign=LaunchSpec.parse(List.of("[train]","launch","36km/h","backward"),.4,.1);
        assert nativeSign.direction().equals("reverse")&&Math.abs(nativeSign.speed()-.5)<1e-9;
        assert LaunchSpec.parse(List.of("[train]","launch","0.3 m/s","left"),.4,0).direction().equals("left");
        var capped=LaunchSpec.parse(List.of("[train]","launch","speedlimit 0.3","forward"),.4,0);assert capped.speedLimit()==.3&&capped.speed()==.3;
        var relative=LaunchSpec.parse(List.of("[train]","launch","+0.1","right"),.4,.2);assert Math.abs(relative.speed()-.3)<1e-9;
        assert LaunchSpec.parse(List.of("[train]","launch","continue 0.4",""),.2,0).direction().equals("continue");
        assert LaunchSpec.parse(List.of("[train]","launch 10l","0.4","forward"),.4,0).config().distance()==10;
        var energy=LaunchSpec.parse(List.of("[train]","launch 20t","0.3 +0.1","continue"),.4,.1);assert Math.abs(energy.speed()-.4)<1e-9&&energy.speedLimit()==.3;
        var relativeLimit=LaunchSpec.parse(List.of("[train]","launch","speedlimit +0.1",""),10,.2,.4);assert Math.abs(relativeLimit.speed()-.3)<1e-9&&relativeLimit.speedLimit()==.5;
        System.out.println("PASS native TC launcher speed/direction line order, unit/relative/cap syntax and native distance/time curves and speed-limit plus energy values");
    }
}
