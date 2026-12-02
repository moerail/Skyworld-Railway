package net.skyworld.tcf;
public final class PropertyCommandTest {
    public static void main(String[] args){
        var query=PropertyCommand.parse(new String[]{"property","TCF-Branch","destination"});assert query.query()&&query.key().equals("destination");
        var set=PropertyCommand.parse(new String[]{"property","TCF-Branch","set","speedlimit","28.8km/h"});assert !set.query()&&set.engineKey().equals("maxspeed")&&Math.abs(Double.parseDouble(set.engineValue())-.4)<1e-9;
        assert PropertyCommand.parse(new String[]{"property","a","get","sound"}).query();
        assert PropertyCommand.parse(new String[]{"property","a","destination","Central","Station"}).value().equals("Central Station");
        boolean rejected=false;try{PropertyCommand.parse(new String[]{"property","a","set","speed"});}catch(IllegalArgumentException e){rejected=true;}assert rejected;
        System.out.println("PASS property queries, get/set/direct forms, unit conversion and complete destination names");
    }
}
