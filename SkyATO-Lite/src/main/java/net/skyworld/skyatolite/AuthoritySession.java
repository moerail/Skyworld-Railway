package net.skyworld.skyatolite;
import java.util.*;
/** A path change submits demand once; unchanged demand uses a silent, fenced heartbeat. */
final class AuthoritySession {
    private long revision=-1;private List<String> path=List.of();private boolean accepted;
    private long desiredRevision=-1;private List<String> desired;private boolean urgent;
    void desire(long r,List<String> p){if(desired==null||desiredRevision!=r||!desired.equals(p)){desiredRevision=r;desired=List.copyOf(p);urgent=true;}}
    List<String> desired(long r){return desiredRevision==r?desired:null;}
    boolean urgent(){return urgent;}
    void dispatched(){urgent=false;}
    void invalidate(){accepted=false;}
    boolean needsSubmit(long r,List<String> p){return !accepted||revision!=r||!path.equals(p);}
    void accepted(long r,List<String> p){revision=r;path=List.copyOf(p);accepted=true;}
    List<String> path(){return path;}
    boolean active(){return accepted;}
    void reset(){accepted=false;desired=null;desiredRevision=-1;urgent=false;}
}
