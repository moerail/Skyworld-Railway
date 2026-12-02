package net.skyworld.tcf;
import java.util.List;

final class DestinationSpec {
    static String next(String here,String fourth,String current,List<String> route,int routeIndex,boolean redstone){
        String next=fourth.trim().isEmpty()?null:fourth.trim();
        if(redstone||here.isEmpty())return next;
        if(!current.isEmpty()&&!current.equals(here))return null;
        if(!route.isEmpty()){
            int index=routeIndex>=0&&routeIndex<route.size()&&route.get(routeIndex).equals(here)?routeIndex:route.indexOf(here);
            if(index>=0)return route.get((index+1)%route.size());
            if(next==null)return route.getFirst();
        }return next;
    }
}
