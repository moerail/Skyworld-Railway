package net.skyworld.skytrain;

/** Metadata follows actual ownership. Never acknowledges a protection hold or grants movement. */
final class ManualControlState {
    static boolean apply(Train train){
        boolean changed=train.properties().conductionMode.automatic()||train.automaticRestart.managed||train.automaticRestart.pending;
        train.properties().conductionMode=ConductionMode.MANUAL;train.automaticRestart.manual();return changed;
    }
}
