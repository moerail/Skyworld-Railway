package net.skyworld.skytrain;
import java.util.*;
import java.lang.reflect.Proxy;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
public final class SharedGameplayLanguageTest {
    public static void main(String[] args)throws Exception{
        var id=UUID.randomUUID();var player=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class<?>[]{Player.class},(p,m,a)->m.getName().equals("getUniqueId")?id:null);
        var ui=new UiMessages(null);ui.setLanguageCode(player,"nl");assert ui.sharedLanguage(id).equals("nl");assert ui.language(player)==UiLanguage.EN;
        var saved=new YamlConfiguration();saved.loadFromString(ui.preferences().saveToString());var restored=new UiMessages(null);restored.loadPreferences(saved);
        assert restored.sharedLanguage(id).equals("nl"):"Dutch must survive STF preference persistence";
        restored.setLanguage(player,UiLanguage.RU);assert restored.sharedLanguage(id).equals("ru");
        restored.setLanguageCode(player,"ja_classical");assert restored.sharedLanguage(id).equals("ja_classical")&&restored.language(player)==UiLanguage.JP;
        System.out.println("PASS shared STF/gameplay language changes, Dutch persistence and classical Japanese fallback");
    }
}
