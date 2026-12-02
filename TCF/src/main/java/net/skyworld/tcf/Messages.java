package net.skyworld.tcf;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class Messages {
    static final List<String> LANGUAGES=List.of("zh","en","fr","ja","ru","nl","ja_classical");
    private final Map<String,Properties> translations=new HashMap<>();
    private final TcfPlugin plugin;
    Messages(TcfPlugin plugin){this.plugin=plugin;for(String lang:LANGUAGES){var p=new Properties();try(var in=plugin.getResource("lang/"+lang+".properties")){if(in==null)throw new IllegalStateException("Missing language "+lang);p.load(new InputStreamReader(in,StandardCharsets.UTF_8));}catch(IOException ex){throw new UncheckedIOException(ex);}translations.put(lang,p);}}
    String language(CommandSender sender){return language(plugin.engine.language(sender instanceof Player p?p.getUniqueId():null));}
    String language(String locale){String l=locale.toLowerCase(Locale.ROOT).replace('-','_');if(l.equals("jp"))return "ja";if(l.equals("ja_classical"))return l;int i=l.indexOf('_');if(i>0)l=l.substring(0,i);return translations.containsKey(l)?l:"en";}
    String playerLanguage(UUID player,String locale){return language(plugin.engine.language(player));}
    String text(String lang,String key,Object...args){String template=translations.getOrDefault(lang,translations.get("en")).getProperty(key,translations.get("en").getProperty(key,key));for(int i=0;i<args.length;i++)template=template.replace("{"+i+"}",String.valueOf(args[i]));return template;}
    void send(CommandSender sender,String key,Object...args){String msg="§b[TCF] §r"+text(language(sender),key,args);if(sender instanceof Player p)p.getScheduler().run(plugin,t->p.sendMessage(msg),()->{});else sender.sendMessage(msg);}
}
