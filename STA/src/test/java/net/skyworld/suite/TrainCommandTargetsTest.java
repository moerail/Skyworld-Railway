package net.skyworld.suite;
import java.util.*;
public final class TrainCommandTargetsTest {
    public static void main(String[] args){
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();var names=new LinkedHashMap<UUID,String>();names.put(a,"test2");names.put(b,"test101");
        assert TrainCommandTargets.resolve(names,"TEST2").equals(a);
        assert TrainCommandTargets.resolve(names,a.toString()).equals(a);
        assert TrainCommandTargets.complete(names,"test2").equals(List.of("test2"));
        names.put(a,"renamed");assert TrainCommandTargets.resolve(names,"renamed").equals(a);
        try{TrainCommandTargets.resolve(names,"test2");throw new AssertionError();}catch(IllegalArgumentException expected){}
        names.put(b,"RENAMED");try{TrainCommandTargets.resolve(names,"renamed");throw new AssertionError();}catch(IllegalArgumentException expected){}
        assert TrainCommandTargets.complete(names,"").size()==2&&!TrainCommandTargets.complete(names,"").contains("renamed");
        names.remove(b);assert TrainCommandTargets.complete(names,"").equals(List.of("renamed"));
        assert TrainCommandTargets.resolve(Map.of(),b.toString()).equals(b):"Archived UUID remains usable";
        try{TrainCommandTargets.resolve(Map.of(),"1-1-1-1-1");throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS train names, prefix completion, rename/removal, duplicate rejection and UUID compatibility");
    }
}
