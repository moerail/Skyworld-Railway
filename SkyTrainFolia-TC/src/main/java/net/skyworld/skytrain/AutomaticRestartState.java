package net.skyworld.skytrain;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** Durable SAL provenance, with a new one-shot ticket for each process load.
 * No authority, driver lease or motion intent is restored from disk. */
final class AutomaticRestartState {
    record Target(String world,double x,double y,double z,String berth,double tolerance) {}
    volatile boolean managed,parked,pending,allowStartupAck;
    volatile Target target;
    volatile UUID ticket,restoredOwner;
    volatile long goodSince=-1;
    volatile long nextChunkRequest;
    volatile String reason="";
    synchronized void managed(boolean parked,Target target){this.managed=true;this.parked=parked;this.target=target;pending=false;}
    synchronized void manual(){managed=false;pending=false;parked=false;target=null;restoredOwner=null;ticket=null;goodSince=-1;}
    static void load(Train t,ConfigurationSection c){
        var s=t.automaticRestart;
        s.managed=c.getBoolean("sal.managed",ConductionMode.parse(c.getString("properties.conduction-mode","manual")).automatic());
        if(!s.managed)return;
        s.parked=c.getBoolean("sal.parked",false);s.pending=true;s.ticket=UUID.randomUUID();
        s.allowStartupAck=c.contains("sal.managed")&&c.getBoolean("sal.clean-tims",false)
                &&Arrays.stream(OperatingMode.values()).anyMatch(m->m.name().equals(c.getString("operating-mode")));
        String trip=c.getString("sal.tims-trip-reason");
        if(s.allowStartupAck&&t.operatingMode==OperatingMode.TR&&AutomaticRecoveryPolicy.mayAcknowledgeTims(trip,t.operatingMode,true,null)){
            t.integrityTrip=true;t.integrityTripReason=trip;
        }
        if(c.contains("sal.target.world")){
            s.target=new Target(c.getString("sal.target.world"),c.getDouble("sal.target.x"),c.getDouble("sal.target.y"),c.getDouble("sal.target.z"),c.getString("sal.target.berth"),c.getDouble("sal.target.tolerance",.75));
            var x=s.target;if(x.world()==null||x.world().isBlank()||x.berth()==null||x.berth().isBlank()||!Double.isFinite(x.x())||!Double.isFinite(x.y())||!Double.isFinite(x.z())||!Double.isFinite(x.tolerance())||x.tolerance()<0){s.target=null;s.allowStartupAck=false;}
        }
        t.properties().conductionMode=ConductionMode.AUTOMATIC;
        t.moving=false;t.powerNotch=0;t.brakeNotch=7;t.emergencyBrake=true;
    }
    static void save(Train t,ConfigurationSection c,String path){
        var s=t.automaticRestart;String p=path+".sal.";
        c.set(p+"managed",s.managed);c.set(p+"parked",s.parked);
        boolean restartOnly=s.pending&&s.allowStartupAck&&startupOnly(t);
        boolean transientHold=s.managed&&AutomaticRecoveryPolicy.transientHold(t);
        c.set(p+"tims-trip-reason",transientHold&&t.integrityTrip?AutomaticRecoveryPolicy.reason(t):null);
        c.set(p+"clean-tims",(restartOnly||transientHold||!t.tims.latched())&&t.tims.permanentFailure()==null
                &&(t.operatingMode!=OperatingMode.TR||transientHold)&&t.operatingMode!=OperatingMode.PT&&!t.dispatcherBrake.held());
        if(s.target!=null){var x=s.target;c.set(p+"target.world",x.world());c.set(p+"target.x",x.x());c.set(p+"target.y",x.y());c.set(p+"target.z",x.z());c.set(p+"target.berth",x.berth());c.set(p+"target.tolerance",x.tolerance());}
    }
    static boolean startupOnly(Train t){
        String reason=t.tims.latchedReason();
        return t.automaticRestart.pending&&t.automaticRestart.allowStartupAck&&t.tims.permanentFailure()==null
                &&(reason==null||reason.equals("RESTORED_HOLD"));
    }
    synchronized String check(Train t,long now){
        if(!pending)return restoredOwner==null?"NOT_PENDING":"RESTORED";
        String block=null;
        if(!allowStartupAck)block="BLOCKED:旧状态或关服前故障无法证明安全，需人工确认";
        else if(t.operatingMode==OperatingMode.TR&&!AutomaticRecoveryPolicy.transientHold(t)||t.operatingMode==OperatingMode.PT||t.dispatcherBrake.held())block="BLOCKED:ATP/调度保护保持";
        else if(t.protectionMode!=ProtectionMode.ACTIVE)block="BLOCKED:保护模式不是enforce";
        else if(!t.tims.manifest().equals(t.members())||!startupOnly(t)&&!AutomaticRecoveryPolicy.transientHold(t))block="BLOCKED:真实TIMS/编组故障保持";
        else {
            var v=t.tims.view(now);
            if(v.state()!=TrainIntegrityMonitor.State.COMPLETE||v.expectedMembers().isEmpty()||now<v.observedAtMillis()||now-v.observedAtMillis()>1000)block="WAITING:等待完整TIMS重新检测";
            else if(t.currentSpeed()>.001||t.maxMemberSpeed()>.001||t.members().stream().anyMatch(id->{var m=t.snapshot(id);return m==null||now<m.timeMillis||now-m.timeMillis>1000||m.velocity.lengthSquared()>.000001;}))block="WAITING:等待整列新鲜观测及停稳";
        }
        if(block!=null){goodSince=-1;reason=block;return block;}
        if(goodSince<0)goodSince=now;
        if(now-goodSince<2000||t.members().stream().anyMatch(id->t.snapshot(id).timeMillis<=goodSince))return reason="WAITING:完整停稳复核2秒";
        return reason="READY";
    }
}
