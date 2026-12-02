package net.skyworld.tcf;
import java.util.List;
public final class SpawnSpecTest {
    public static void main(String[] args){
        var plain=SpawnSpec.parse(List.of("[train]","spawn","mmm",""));assert plain.members()==3&&plain.speed()==0&&plain.interval()==0;
        var split=SpawnSpec.parse(List.of("[+train]","spawn 0.4 00:10","mm","m"));assert split.members()==3&&split.speed()==.4&&split.interval()==10;
        assert SpawnSpec.parse(List.of("[train]","spawn 00:05","3m","")).members()==3;
        assert SpawnSpec.parse(List.of("[train]","spawn 10","continue 0.4","mmm")).interval()==10;
        assert SpawnSpec.trigger(SignHeader.parse("[train]"),true,true,null);
        assert !SpawnSpec.trigger(SignHeader.parse("[train]"),true,false,null);
        assert SpawnSpec.trigger(SignHeader.parse("[train]"),true,true,false);
        assert SpawnSpec.trigger(SignHeader.parse("[+train]"),true,true,false):"TC always-on spawners also respond to real power edges";
        boolean rejected=false;try{SpawnSpec.parse(List.of("[train]","spawn","33m",""));}catch(IllegalArgumentException ex){rejected=true;}assert rejected;
        System.out.println("PASS TC third/fourth-line consists, spawn options, powered initial activation, redstone edges and consist bounds");
    }
}
