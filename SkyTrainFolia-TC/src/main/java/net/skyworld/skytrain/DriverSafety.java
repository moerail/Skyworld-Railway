package net.skyworld.skytrain;

import java.util.UUID;

final class DriverSafety {
    static boolean defaultFsReady(Train train,long now) {
        return train.reverser!=Reverser.NEUTRAL && train.operatingMode==OperatingMode.SB
            && train.protectionMode==ProtectionMode.ACTIVE && !train.tims.view(now).brakeHeld()
            && !train.activeAtp.releasePending();
    }
    static boolean neutralHotbarSlot(int slot) { return slot == 4; }
    static boolean sameSession(UUID expected, UUID current) {
        return expected != null && expected.equals(current);
    }
    static boolean ownsSeat(UUID owner, UUID requester, UUID seat, UUID actualSeat, boolean online) {
        return online && owner != null && owner.equals(requester) && seat != null && seat.equals(actualSeat);
    }
    static void brake(Train train) {
        train.driverEmergencyHold = true;

        train.pauseUntilMillis = 0;
        train.clearPlayerPush();
        train.manualTakeover = true;
        train.manualReleaseConfirmed = false;
        maintainBrake(train);
    }
    static void revokeAuthority(Train train) {
        brake(train);
        if(train.operatingMode!=OperatingMode.TR&&train.operatingMode!=OperatingMode.PT)train.operatingMode = OperatingMode.SB;
        train.activeAtp.clear();
        train.activeAtpLimitMps = null;
        train.activeAtpBrakeLevel = 0;
        train.activeAtpReason = "NO_DRIVER";
    }
    static void maintainBrake(Train train) {
        train.driveControlEnabled = true;
        train.powerNotch = 0;
        train.brakeNotch = 7;
        train.emergencyBrake = true;
        train.moving = true;
    }
}
