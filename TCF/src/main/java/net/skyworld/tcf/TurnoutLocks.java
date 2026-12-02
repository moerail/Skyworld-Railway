package net.skyworld.tcf;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.block.data.Rail;
import net.skyworld.skytrain.GameplayRails;

/** Passage locks are released by distance travelled after selection, never by a timeout. */
final class TurnoutLocks {
    private static final class Lock {final UUID train;final Rail.Shape shape;double remaining;Lock(UUID train,Rail.Shape shape,double remaining){this.train=train;this.shape=shape;this.remaining=remaining;}}
    private final Map<RailGraphLite.Pos,Lock> locks=new HashMap<>();
    synchronized boolean select(UUID train,RailGraphLite.Pos pos,Rail.Shape shape,double releaseDistance){
        var old=locks.get(pos);if(old!=null&&(!old.train.equals(train)||old.shape!=shape))return false;
        var world=Bukkit.getWorld(pos.world());if(world==null)return false;
        if(!GameplayRails.shape(world.getBlockAt(pos.x(),pos.y(),pos.z()),shape))return false;
        if(old==null)locks.put(pos,new Lock(train,shape,releaseDistance+3));return true;
    }
    synchronized void moved(UUID train,double distance){var it=locks.values().iterator();while(it.hasNext()){var lock=it.next();if(lock.train.equals(train)){lock.remaining-=distance;if(lock.remaining<=0)it.remove();}}}
    synchronized void retired(UUID train){locks.values().removeIf(l->l.train.equals(train));}
    synchronized boolean canReverse(UUID train){return locks.values().stream().noneMatch(l->l.train.equals(train));}
    synchronized Rail.Shape heldShape(UUID train,RailGraphLite.Pos pos){var lock=locks.get(pos);return lock!=null&&lock.train.equals(train)?lock.shape:null;}
}
