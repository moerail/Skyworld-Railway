(() => {
  'use strict';
  let last = null, serverNow = 0;
  const {t} = window.PccI18n;
  const phases={"STOPPING":"Confirming batch standstill","RELEASING":"Withdrawing old permissions","RUNNING":"Sequential admission","BLOCKED":"Held for inspection","COMPLETE":"Batch resolved"}, actions={"STOP":"Confirming stop","RELEASE":"Waiting for MA withdrawal","WAIT":"Waiting in this batch","RUN":"Admitted; MA still required","CLEAR":"Batch restriction lifted","HOLD":"Stop and await verification"};
  const reasons = {"等待整组连续停稳":"Waiting for continuous standstill of the batch","GRAPH_CHANGED：需管理员停车核查后取消本组":"GRAPH_CHANGED: stop, inspect and cancel this batch","等待新鲜完整观测、原控制权与保护状态":"Waiting for fresh complete observations, original control and protection","BODY_IN_ZONE：车身已进入竞争区域，不能仅靠撤销预约解消":"BODY_IN_ZONE: physical vehicles cannot be cleared by cancelling reservations","等待本批与迟到列车撤回旧MA并确认":"Waiting for confirmed old-MA release by the batch and late arrivals","按最早停车顺序逐车放行":"Sequential admission in first-stop order","前车整列及预约出清，检查下一辆":"Previous train and reservations clear; checking the next train","本批全部出清，解除迟到列车准入限制":"Batch clear; late arrivals may compete again","等待迟到列车停稳并撤回冲突预约":"Waiting for late arrivals to stop and release conflicting reservations","队首等待：出口空间／完整通路／其他列车占用或预约未确认":"Head waiting: exit, complete route, occupancy or reservations unconfirmed","队首已获区域准入，仍须重新申请正式MA":"Head admitted to the zone; a fresh formal MA is still required","管理员核查后取消；车身占用保留":"Cancelled after administrator inspection; body occupancy retained"};
  function render(report, now) {
    last = report || null; serverNow = Number(now || Date.now());
    const status = document.getElementById('competitionStatus'), groups = document.getElementById('competitionGroups');
    if (!status || !groups) return;
    const available = report?.status === 'AVAILABLE' && serverNow >= report.observedAt && serverNow - report.observedAt <= 1500;
    status.textContent = available ? t('STCS arbitration; MA still required') : t('Competition data unavailable; no clearance implied');
    groups.replaceChildren();
    if (!report?.groups?.length) {const p=document.createElement('p');p.textContent=t('No competition groups');groups.append(p);return;}
    for (const group of report.groups) {
      const card=document.createElement('section');card.className='competition-card';
      const title=document.createElement('strong');title.textContent=`${String(group.id).slice(0,8)} · ${t(phases[group.phase] || group.phase)}`;card.append(title);
      const progress=document.createElement('p');progress.textContent=t('Cleared {done}/{total}; stopped {seconds}/{required}s', {
        done:group.completed,total:group.total,seconds:Math.floor(Math.min(Number(group.stoppedMillis),Number(group.requiredStopMillis))/1000),required:Number(group.requiredStopMillis)/1000});card.append(progress);
      const reason=document.createElement('p');reason.textContent=t(reasons[group.reason] || group.reason || '');card.append(reason);
      const list=document.createElement('ol');
      for(const member of group.members || []) {
        const row=document.createElement('li');row.textContent=`${member.name || member.train} · ${member.late?t('Next batch'):member.order} · ${t(actions[available?member.action:'HOLD'] || actions.HOLD)}`;
        if(member.train===group.active)row.className='competition-active';list.append(row);
      }
      card.append(list);groups.append(card);
    }
  }
  document.getElementById('languageSelect')?.addEventListener('change',()=>render(last,serverNow));
  window.PccCompetition={render};
})();
