package net.skyworld.suite;

import java.util.*;

/** User-facing selectors; durable control and safety contracts still use UUIDs. */
public final class TrainCommandTargets {
    private TrainCommandTargets() {}
    public static UUID resolve(Map<UUID,String> names,String selector) {
        try { var id=UUID.fromString(selector);if(id.toString().equalsIgnoreCase(selector))return id; } catch(IllegalArgumentException ignored) {}
        var matches=names.entrySet().stream().filter(e->selector.equalsIgnoreCase(e.getValue())).map(Map.Entry::getKey).toList();
        if(matches.isEmpty())throw new IllegalArgumentException("列车不存在："+selector);
        if(matches.size()!=1)throw new IllegalArgumentException("列车名称不唯一，请使用UUID："+selector);
        return matches.getFirst();
    }
    public static List<String> complete(Map<UUID,String> names,String prefix) {
        var out=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);String p=prefix.toLowerCase(Locale.ROOT);
        for(var e:names.entrySet()){
            String name=e.getValue();boolean unique=name!=null&&!name.isBlank()&&!name.chars().anyMatch(Character::isWhitespace)
                &&names.values().stream().filter(v->name.equalsIgnoreCase(v)).count()==1;
            String choice=unique?name:e.getKey().toString();
            if(choice.toLowerCase(Locale.ROOT).startsWith(p))out.add(choice);
            if(!p.isEmpty()&&e.getKey().toString().startsWith(p))out.add(e.getKey().toString());
        }
        return List.copyOf(out);
    }
}
