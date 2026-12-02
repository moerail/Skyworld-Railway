package net.skyworld.skyatolite;

import java.util.*;
import net.skyworld.sta.api.v8.AutomaticTrainService.*;

/** Consent belongs to one stop, berth and driver lease. Never infers release from absence. */
final class DepotHandover {
    static final long STOP_MILLIS=3000,CONFIRM_MILLIS=30000;
    static final class Offer {
        final ManualDriver driver;final ParkingTarget target;final long since;
        String token,deliveredToken;long offeredAt,confirmedAt=-1,lastAttempt=-1;
        ParkingTarget marker;
        Offer(ManualDriver driver,ParkingTarget target,long since){this.driver=driver;this.target=target;this.since=since;}
    }
    private final java.security.SecureRandom random=new java.security.SecureRandom();
    private final Map<UUID,Offer> offers=new HashMap<>();
    private final Map<UUID,String> invalidations=new LinkedHashMap<>();
    static boolean ready(View v,ParkingTarget target,long now) {
        return reason(v,target,now).isEmpty();
    }
    static String reason(View v,ParkingTarget target,long now){
        if(v==null||now<v.observedAt()||now-v.observedAt()>1000)return "列车观测缺失或超过1秒";
        if(!v.bodyKnown())return "完整车身位置尚未确认";
        if(!"COMPLETE".equals(v.integrity())||v.integrityHeld())return "TIMS保持："+v.integrityReason();
        if(Set.of("TR","PT").contains(v.mode()))return "ATP保护保持："+v.mode();
        if(v.owner()!=null||!"MANUAL_DRIVER".equals(v.status()))return "请先取得手动驾驶权；当前状态："+v.status();
        if(!Double.isFinite(v.speedBlocksPerTick())||v.speedBlocksPerTick()<0||v.speedBlocksPerTick()>.001)return "列车尚未停稳";
        if(target==null||!target.contains(v))return "车身未覆盖已登记的depot停车点，或停车位置已变化";
        return "";
    }
    private void issue(Offer offer,long now){
        String code;boolean duplicate;do{code=Integer.toString(100000+random.nextInt(900000));duplicate=false;for(var other:offers.values())if(code.equals(other.token)){duplicate=true;break;}}while(duplicate);
        offer.token=code;offer.offeredAt=now;offer.confirmedAt=-1;offer.deliveredToken=null;offer.lastAttempt=-1;
        invalidations.remove(offer.driver.train());
    }
    void uncertain(ManualDriver driver,View v,long now){
        var old=offers.get(driver.train());if(old==null)return;
        if(!old.driver.equals(driver)){forget(driver.train(),"驾驶会话／租约已变化，请重新获取确认码");return;}
        if(v==null||now<v.observedAt()||now-v.observedAt()>1000)return;
        if(Double.isFinite(v.speedBlocksPerTick())&&v.speedBlocksPerTick()>.001){forget(driver.train(),"检测到列车移动，原确认码已取消");return;}
        if(Set.of("TR","PT").contains(v.mode())||v.owner()!=null){forget(driver.train(),"保护状态或控制权已变化，原确认码已取消");return;}
        if(v.bodyKnown()&&!old.target.contains(v))forget(driver.train(),"已确认车身离开原停车范围，原确认码已取消");
    }
    Offer observe(ManualDriver driver,View v,ParkingTarget target,long now) {
        if(!ready(v,target,now)){uncertain(driver,v,now);return null;}
        var old=offers.get(driver.train());
        if(old==null||!old.driver.equals(driver)||!old.target.berth().equals(target.berth())||!old.target.contains(v)) {
            old=new Offer(driver,target,now);offers.put(driver.train(),old);
        }
        if(old.confirmedAt>=0&&now-old.confirmedAt>CONFIRM_MILLIS)issue(old,now);
        if(old.confirmedAt<0&&now-old.since>=STOP_MILLIS){
            if(old.token==null||now-old.offeredAt>CONFIRM_MILLIS)issue(old,now);
            if(!old.token.equals(old.deliveredToken)&&(old.lastAttempt<0||now-old.lastAttempt>=1000)){old.lastAttempt=now;return old;}
        }
        return null;
    }
    Offer request(ManualDriver driver,View v,ParkingTarget target,long now){
        String reason=reason(v,target,now);if(!reason.isEmpty())throw new IllegalArgumentException(reason);
        var offer=new Offer(driver,target,now);issue(offer,now);offers.put(driver.train(),offer);return offer;
    }
    Offer confirm(UUID train,UUID driver,UUID lease,String token,long now) {
        var offer=offers.get(train);
        if(offer==null||offer.token==null)throw new IllegalArgumentException(invalidations.getOrDefault(train,"暂无有效确认申请，请 /sal handover 获取新码"));
        if(!offer.token.equals(token))throw new IllegalArgumentException("确认码已被新码替换，请使用最新提示或 /sal handover 获取新码");
        if(!offer.driver.driver().equals(driver)||!offer.driver.lease().equals(lease))throw new IllegalArgumentException("驾驶会话／租约已变化，请重新获取确认码");
        if(now<offer.offeredAt)throw new IllegalArgumentException("确认时间尚未同步，请稍后重试当前确认码");
        if(now-offer.offeredAt>CONFIRM_MILLIS)throw new IllegalArgumentException("确认码已超过30秒，请 /sal handover 获取新码");
        offer.confirmedAt=now;return offer;
    }
    Offer release(ManualRelease receipt,long now) {
        var offer=offers.get(receipt.train());
        boolean matches=offer!=null&&offer.confirmedAt>=0&&offer.driver.driver().equals(receipt.driver())
            &&offer.driver.lease().equals(receipt.lease())&&receipt.releasedAt()>=offer.confirmedAt
            &&receipt.releasedAt()-offer.confirmedAt<=CONFIRM_MILLIS&&now>=receipt.releasedAt()
            &&now-receipt.releasedAt()<=1500;
        if(!matches)return null;
        offers.remove(receipt.train(),offer);return offer;
    }
    // Driver and receipt collections are separate snapshots. Absence can be the
    // interval between explicit release and the next receipt poll, not revocation.
    void retain(Set<UUID> present,long now){for(var e:List.copyOf(offers.entrySet()))if(!present.contains(e.getKey())){
        var o=e.getValue();boolean expired=o.confirmedAt>=0?now-o.confirmedAt>CONFIRM_MILLIS+1500:o.token==null||now-o.offeredAt>CONFIRM_MILLIS;
        if(expired)forget(e.getKey(),"确认申请已过期或未完成停稳计时，请 /sal handover 获取新码");
    }}
    boolean confirmed(UUID train){var offer=offers.get(train);return offer!=null&&offer.confirmedAt>=0;}
    boolean expects(ManualRelease receipt){var offer=offers.get(receipt.train());return offer!=null&&offer.confirmedAt>=0
        &&offer.driver.driver().equals(receipt.driver())&&offer.driver.lease().equals(receipt.lease())&&receipt.releasedAt()>=offer.confirmedAt;}
    boolean current(Offer offer){return offers.get(offer.driver.train())==offer&&offer.confirmedAt<0;}
    boolean deliverable(Offer offer,String token,long now){return current(offer)&&Objects.equals(token,offer.token)
        &&!Objects.equals(token,offer.deliveredToken)&&now>=offer.offeredAt&&now-offer.offeredAt<=CONFIRM_MILLIS;}
    void delivered(Offer offer,String token){if(current(offer)&&Objects.equals(offer.token,token))offer.deliveredToken=token;}
    Offer pending(UUID train){return offers.get(train);}
    String status(UUID train,long now){var o=offers.get(train);if(o==null)return invalidations.getOrDefault(train,"无当前申请");
        if(o.confirmedAt>=0)return "已确认，等待显式释放回执；操作剩余 "+Math.max(0,(CONFIRM_MILLIS-now+o.confirmedAt)/1000)+" 秒";
        return o.token==null?"连续停稳计时中":"已显示确认码，等待点击确认；剩余 "+Math.max(0,(CONFIRM_MILLIS-now+o.offeredAt)/1000)+" 秒（点击时仍复核本车状态）";
    }
    void forget(UUID train){forget(train,"确认申请已取消，请 /sal handover 获取新码");}
    void forget(UUID train,String reason){offers.remove(train);invalidations.put(train,reason);if(invalidations.size()>256)invalidations.remove(invalidations.keySet().iterator().next());}
}
