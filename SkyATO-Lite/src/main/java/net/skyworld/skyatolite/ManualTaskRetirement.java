package net.skyworld.skyatolite;

import net.skyworld.sta.api.v8.AutomaticTrainService;
import net.skyworld.sta.api.v6.OperationalAuthorityService;

/** A live manual desk supersedes a stale SAL record only after its old authority is absent. */
final class ManualTaskRetirement {
    static boolean allowed(SkyATOLitePlugin.Job j,AutomaticTrainService.ManualDriver driver,
            AutomaticTrainService.View v,OperationalAuthorityService.Snapshot authority,long now){
        return j!=null&&j.overrideAdmin==null&&j.owner!=null&&driver!=null&&v!=null
            &&driver.train().equals(j.train)&&driver.train().equals(v.train())&&v.owner()==null&&v.status().equals("MANUAL_DRIVER")
            &&now>=v.observedAt()&&now-v.observedAt()<=1000
            &&authority!=null&&authority.status().equals("AVAILABLE")&&now>=authority.emittedAtMillis()&&now-authority.emittedAtMillis()<=1000
            &&authority.grants().stream().noneMatch(g->g.trainId().equals(driver.train())&&g.driverLeaseId().equals(j.owner))
            &&authority.pendingSr().stream().noneMatch(p->p.trainId().equals(driver.train())&&p.driverLeaseId().equals(j.owner));
    }
}
