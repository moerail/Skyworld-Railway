package net.skyworld.skyatolite;

import net.skyworld.sta.api.v8.AutomaticTrainService.*;

final class OrphanOverridePolicy {
    static void restart(SkyATOLitePlugin.Job j){j.overrideAuthorityReleased=false;j.phase="OVERRIDE_STOP";j.operation=null;j.authorityOperation=null;j.nextRequest=0;j.reason="重启后重新确认孤立自动状态与旧许可撤回";}
    static String eligibility(ControlState state,View view,long now){
        if(state==null)return "缺少STF控制状态契约，请更新配套STA/STF";
        if(view==null||!state.train().equals(view.train())||now<state.observedAt()||now-state.observedAt()>1000
                ||now<view.observedAt()||now-view.observedAt()>1000)return "控制状态或车辆观测未确认";
        if(!state.automaticConfigured()&&!state.automaticSession()&&!state.restartPending())return "该车已是手动状态，没有SAL自动控制需要移交";
        if(state.automaticSession()&&state.owner()==null)return "自动会话owner不完整，保持停车等待核查";
        return "ELIGIBLE";
    }
}
