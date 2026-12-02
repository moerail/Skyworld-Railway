package net.skyworld.skyatolite;

import net.skyworld.sta.api.v8.AutomaticTrainService;

/** Read-only diagnostics; unknown evidence must be described, not treated as clearance. */
final class SalInfo {
    static String train(AutomaticTrainService.View v,boolean covers,String handover,SkyATOLitePlugin.Job job,long now){
        return v.name()+" ["+v.train()+"] 状态="+v.status()+" ATP="+v.mode()
            +" TIMS="+v.integrity()+"/"+v.integrityReason()+" hold="+v.integrityHeld()
            +" 观测="+(now-v.observedAt())+"ms bodyKnown="+v.bodyKnown()+" 覆盖牌位="+covers
            +"；"+(job==null?"无SAL任务":"任务="+job.line+"/"+job.phase+" "+job.reason)
            +"；纳管="+(handover.isEmpty()?"本车条件满足，仍需停稳确认与显式释放":handover);
    }
}
