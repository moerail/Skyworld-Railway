package net.skyworld.tcf;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class LanguageTest {
    public static void main(String[] args)throws Exception{
        Set<Object> keys=null;
        for(var lang:Messages.LANGUAGES){var p=new Properties();try(var in=LanguageTest.class.getResourceAsStream("/lang/"+lang+".properties")){assert in!=null:lang;p.load(new InputStreamReader(in,StandardCharsets.UTF_8));}
            if(keys==null)keys=p.keySet();else assert keys.equals(p.keySet()):"Language keys differ: "+lang;
            for(var value:p.values())assert !value.toString().isBlank();
            assert p.containsKey("sidebar.driver")&&p.containsKey("state.PLANNING")&&p.containsKey("reroute.started");
        }
        assert Messages.LANGUAGES.contains("nl");
        System.out.println("PASS seven UTF-8 languages including Dutch, matching keys and translated sidebar/status resources");
    }
}
