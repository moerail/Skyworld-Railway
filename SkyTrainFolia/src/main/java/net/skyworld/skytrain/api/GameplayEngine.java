package net.skyworld.skytrain.api;

import java.util.*;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import org.bukkit.entity.Minecart;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/** STF gameplay contract v1. Callbacks run on the current leading cart's entity scheduler.
 * Contexts are valid only during their callback; never retain a context or its entity.
 * Speeds and distances use blocks/tick and blocks. No STA dependency. */
public interface GameplayEngine {
    int CONTRACT = 1;
    record View(UUID id, String name, int members, double speed, boolean controlled) {}
    record Sidebar(UUID id,String name,double speed,String destination,List<String> tags,boolean controlled) {
        public Sidebar { tags=List.copyOf(tags); }
    }
    interface Controller {
        default boolean adoptUnclaimed() { return false; }
        default boolean permitsPlayerPush(UUID train) { return false; }
        default void blocked(UUID train,String reason) {}
        void tick(Context context);
        default void moved(UUID train, double distance) {}
        default void retired(UUID train) {}
        default List<String> sidebar(Sidebar train, UUID player, String locale) { return List.of(); }
    }
    interface Context {
        UUID id();
        String name();
        Minecart leader();
        /** Authoritative rail-frame position, matching the moved-distance callback. */
        org.bukkit.Location position();
        Vector direction();
        double speed();
        boolean stopped();
        double length();
        void cruise(double speed);
        void hold();
        /** Hard movement boundary, renewed every tick; infinity removes the boundary. */
        void limit(double remaining);
        boolean reverse();
        String destination();
        void destination(String value);
        List<String> route();
        List<String> tags();
        void tag(String value, boolean add);
        double deceleration();
        void route(List<String> destinations);
        void property(String key, String value);
        void announce(String message);
        void eject();
        void destroy();
    }
    String baseline();
    /** STF's persisted player language, shared by every gameplay surface. Null selects console. */
    String language(UUID player);
    Collection<View> trains();
    /** One gameplay provider per server; rejected while STCS/SAL are enabled. */
    void attach(Plugin owner, Controller controller);
    void detach(Plugin owner);
    CompletionStage<String> claim(Plugin owner, UUID train);
    CompletionStage<String> release(Plugin owner, UUID train);
    CompletionStage<String> submit(Plugin owner, UUID train, Consumer<Context> action);
    /** Must run on the owning region; every spawn position must be loaded and owned. */
    UUID spawn(Plugin owner, String name, org.bukkit.Location rail, Vector direction, int members);
}
