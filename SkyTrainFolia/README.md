# SkyTrainFolia / STF 5.1.17

**License: MIT ([full text](LICENSE)).** [Scope and source / 许可范围与源码](../LICENSES.md).

**[2026-12-02 · P1 起步]** 修正小于停稳判断阈值的有效起步速度在每帧被清零的问题；P1 可按车辆原有牵引与阻力正常累积速度。轨道步进和成员动作保留微小正位移，不添加最低起步速度；真实制动、硬边界及换向/模式切换的停稳门槛不变。

**[2026-12-02 · 区块预加载]** 行驶检查只等待车身、待执行目标和下一运动帧实际路径所需的区块；外围预加载新增任务不会再把 P/N 行驶中的速度清零。真正缺失区块仍停车，加载完成后保留的 P 级位自动恢复牵引。无需配置迁移。

**[命名统一 · 2026-12-01]** 列控通道正式命令改为 `/stcs admin active true|false`；`enforce` 为兼容别名。`ACTIVE` 枚举、存档与切换门槛保持原义；需配套 STCS 4.4.4。

**[修正 · 2026-11-30]** 与 STCS 4.4.3 配套：车载端按已接受 MA 的完整边依赖跨越无关图版本更新，保留许可身份与已消耗距离；过期、已撤销及本车 MA 路径真实变化仍阻止继续行车。琪露诺自动确认恢复后的短暂 TIMS 故障，并等待旧许可撤回与新驾驶指令后恢复牵引。[规则](../Common/doc/SCOPED-GRAPH-UPDATES.md)

**[接口与对比 · 2026-11-29]** 标准版保留完整 SkyRail 通号行为，并带版本化 Gameplay API v1。TC 专用运行策略暂不合入标准物理 tick，独立位于 [SkyTrainFolia-TC](../SkyTrainFolia-TC/README.md)，构建为 `5.1.12TC`；配套 TCF 的基线严格区分标准版与 TC 版。

**[修正／新增 · 2026-11-29 · STA2.10.3 / STF5.1.10 / SAL0.9.7]** 正常等待按配置曲线制动，保留原停车边界；硬停同步内部速度与旧运动目标，各成员回报真实零速。回库在路径有效、MA及资源允许时连续运行并静默续租；真实折返仍须停稳。MA、EoA、TIMS、TR/PT及占用保护保留。 [Details / 详细规则](../Common/doc/BRAKING-AND-HARD-STOP.md)

**[FIXED / ADDED · 2026-11-29 · STF5.1.9 / SAL0.9.6 / PCC2.7.2]** Capture vehicle frames before checking the clock, avoiding false future-frame holds during initial station reversal; reuse coherent body/intent observations. Interpolate the final edge endpoint to avoid empty fractional sampling. Reversal and unavailable-intent diagnostics expose specific conditions; genuine stop, TIMS, TR/PT and MA gates remain.

**[修正／新增 · 2026-11-29 · STF5.1.9 / SAL0.9.6 / PCC2.7.2]** 先取车辆帧再取检查时间，修正站台原地折返误判新帧为未来；车身和运营意图复用一致观测。意图终点改用末边插值，避免小数采样为空。折返等待与PCC意图不可用显示具体原因，真实停稳、TIMS、TR/PT及MA条件保留。 [Details / 详细规则](../Common/doc/TURNBACK-OBSERVATION.md)

**[ADDED / FIXED · 2026-11-28 · SAL0.9.5 / STF5.1.8 / STA2.10.2 / PCC2.7.1]** Refit depot centres after restart; adjustment requires self-checks and fresh MA, with alternate fitting slots when needed. Prefer simple shortest routes; use STA-reported whole-tail point clearance for reversals. PCC adds read-only driving intentions, directed legs and reversal markers, hides stale data, and hides engineering track lines with the infrastructure layer. TR/PT, TIMS and occupancy protection remain.

**[新增／修正 · 2026-11-28 · SAL0.9.5 / STF5.1.8 / STA2.10.2 / PCC2.7.1]** 重启重新适配depot中心，需要挪车时先自检、再申请新MA；原位放不下则换合适库位。优先采用简单最短路径，途中折返按STA报告的整列道岔净空规划。PCC新增只读运行意图、分段方向和折返点，过期数据隐藏；工务开关同时隐藏彩色轨道线。保留TR/PT、TIMS和占用保护。 [Details / 详细规则](../Common/doc/DEPOT-RESTART-AND-INTENT.md)

**[FIXED · SAL0.9.4 · 2026-11-28]** Changed route demand no longer starves behind the old heartbeat throttle. Queue the latest validated path during asynchronous replies, then submit it before renewing again. One operation remains in flight; unchanged paths renew silently, rejected demand remains rate-limited. STCS/STA, graph/reset fences, occupancy and protection remain authoritative.

**[修正 · SAL0.9.4 · 2026-11-28]** 新计划路径不再被旧路径心跳的500ms节流持续挡住。最新已验证需求在异步回复期间排队，旧操作结束后优先提交；同车仅一个请求在途，同一路径继续静默续租，拒绝后仍限频重试。保留STCS/STA、图版本与重置围栏，不清占用或解除保护。 [Details / 详细规则](../Common/doc/SAL-AUTHORITY-TRANSITION.md)

**[FIXED / ADDED · 2026-11-28 · STF 5.1.7 / SAL 0.9.3 / STCS 4.4.1 / STA 2.10.1]** Manual takeover clears stale automatic properties. Administrators can override orphan automatic state without an SAL task, after verified standstill and old-authority withdrawal; TIMS and TR/PT remain. SAL stop/resume/finish/override accept train names with prefix Tab completion and retain UUID compatibility; STCS train selectors also accept names. Device/group IDs are unchanged. Read-only /stcs automatic <train-name> and SAL path-end diagnostics help investigate short MA.

**[修正／新增 · 2026-11-28 · STF 5.1.7 / SAL 0.9.3 / STCS 4.4.1 / STA 2.10.1]** 手动接管同步清理遗留自动属性；无任务但有自动残留的列车也能管理员 override，经停稳及撤回旧许可后移交，保留 TIMS、TR/PT。SAL stop/resume/finish/override 支持列车名与 Tab 前缀补全，兼容 UUID；STCS 列车参数同样支持名称，设备及竞争组 ID 不变。新增只读 /stcs automatic <列车名> 和 SAL 路径终点诊断。 [Details / 详细规则](../Common/doc/MANUAL-CONTROL-STATE.md)

**[修正 · SAL 0.9.2 · 2026-11-28]** 已显示的确认码在原30秒内可跨过缺失／陈旧／车身暂未确认的观测，不再被轮询静默删除；点击仍以当前完整停稳状态复核。真实移动、离位、换租约或保护变化仍取消。相邻库位优先保持原申请；错误与 /sal info 明确显示失效原因和剩余时间，不泄露确认码。包含0.9.1释放回执竞态修复。 [Details / 详细规则](../Common/doc/SAL-HANDOVER-RECEIPT.md)

**[修正 · SAL 0.9.1 · 2026-11-28]** 修复“已确认并 /st release，但仍 IDLE”的回执／司机快照竞态；已确认申请等待原租约新鲜释放回执，未来或确认前旧回执不消费确认。司机操作仍限30秒，回执仍限1500ms；不以司机消失推断同意，不解除真实保护。/sal info 新增本车移管进度。 [Details / 详细规则](../Common/doc/SAL-HANDOVER-RECEIPT.md)

**[新增／修正 · 2026-11-28 · STA 2.10.0 / STCS 4.4.0 / SAL 0.9.0 / PCC 2.7.0]** STCS识别自动列车预约等待环，默认整组连续停稳5秒后，经STA撤回旧MA、固定本批并逐车准入。迟到车等待下一批，前车整列及预约出清才交棒；车身已入区、真实故障或图变化保持。PCC新增进路竞争解消进度。另修正同车历史道岔锁的停稳撤回握手，不能解除他车锁。 [Details / 详细规则](../Common/doc/TRAFFIC-COMPETITION.md)

**[新增／修正 · 2026-11-28 · STF 5.1.6 / SAL 0.8.2]** 自动恢复保留暂态 TIMS 跳闸来源，修复 TIMS 已 CONFIRMED 但仍卡 TR；有证据的暂态可自愈，独立 ATP/TR、PT 与真实故障仍保持。手动驾驶权明确且旧 SAL 许可已消失时清理本车残留任务，恢复 depot 提示；不受其他列车任务影响。新增只读 /sal info，查看8格内牌子、绑定、附近车辆与纳管阻断原因。 [Details / 详细规则](../Common/doc/SAL-RECOVERY-DIAGNOSTICS.md)

**[新增／修改 · 2026-11-27 · STA 2.9.3 / STF 5.1.5 / SAL 0.8.1]** SHADOW／BYPASS 手动车可在 depot 申请移管；司机确认并明确 `/st release` 后，原子切到 ACTIVE（active）并进入 SAL 待命。真实 TIMS、TR/PT、调度保持与隔离状态不会自动解除。重启后，有新版持久化证据的 SAL 列车连续两秒自检通过且旧许可已撤销，库内恢复待命；原运行任务重新申请许可，先回库再待命，不重放旧 MA／换向。旧存档首次升级需人工检查并重新移管一次。 [Details / 详细规则](../Common/doc/SAL-ENFORCE-AND-RESTART.md)

**[新增／修正 · SAL 0.8.0 / STF 5.1.4 · 2026-11-26]** depot纳管提示可补发、确认码过期刷新，停稳阈值与STF一致；出库接客和回库共用支持途中折返的分段寻路，经STCS释放旧MA、STA换向后逐段运行。hotbar等待区块加载不再清除手动牵引档，实际牵引仍被保护禁止。

**[修正 · SAL 0.7.7 / STCS 4.3.6 · 2026-11-26]** 双车回库保留已选路径和库位，临时咽喉交通由 STCS 限制/延长 MA，不再因其他运行列车经过就丢计划。自动排道岔不得撤销另一列车 MA；目的库位净空、停放车障碍及真实故障检查保留。

**[修改 · STF 5.1.3 · 2026-11-26]** 自动驾驶不再固定 P2/B4：起步默认 P4，接近目标速度收档，常用制动默认 B6，停车保持 B7。可配置档位上限；MA、ATP、TIMS 和车型限制不变。

**[修正 · SAL0.7.6 · 2026-11-26]** 回库库位复核、障碍保持、等待重新选位时维护原已接受进路的静默续租，避免超过1500ms心跳失效。复核默认2秒；车身暂不确定不再误报拓扑改变并立即丢目标。持续未知停为FAULT，真实空间／库位问题停稳后重选；状态显示具体原因并明确区分历史派车记录。

**[新增／修正 · 2026-11-26 · SAL0.7.6 / PCC2.6.4]** 轨道坐标和方向统一取自同一份STF遥测，避免转弯时混用不同帧。定位暂态立即制动、默认复核2秒；节点容差0.75格、投影误差仍默认1.5格，均可有限配置。两份独立观测确认不同分支则提前恢复；不新建或扩大MA。原始故障持久保留并在PCC事件正文与/sal status直接显示。

**[新增／修正 · 2026-11-26]** STA2.9.2 / STF5.1.2 / SAL0.7.6：管理员 /sal override <列车名或UUID> 保持制动，确认撤销MA后退出SAL并保留手动状态，完成后可 /st drive。保留车身占用、TIMS及TR/PT，不授予行车许可。坡道定位改用STF经STA上报的实际railXYZ，不再floor实体坐标猜轨道。

**[新增 · SAL0.7.6 · 2026-11-26]** 叫车队列和超时结果新增逐车原因：未参选的状态／归属／手动保留／任务／观测／TIMS／车身条件；正反向路径与接客估计上限；阻断的其他列车名称、观测年龄、缺失或无法匹配图的车身位置；实际车身挡住的轨道边，以及图版本／计算时效变化。保持原安全条件，不自动解除TIMS或忽略其他列车。其它列车仅有TIMS保持本身并不造成全局阻断。诊断数量有上限，不显示为已穷尽全网。

**[修改 · SAL0.7.6 / PCC2.6.4 · 2026-11-26]** 两个访问点间自动取最短合法有向轨道路径，不再因存在更长绕行而报多路径。显式中间设备／图边仍约束走法；方向、图故障、闭环及MA检查保留。PCC沿真实轨道绘制，未完成草稿的已确认前缀也沿轨高亮，未确认部分才是估计线。

**[新增／破坏性变更 · 2026-11-26]** STA2.9.2 / STF5.1.2 / STCS4.3.5 / SAL0.7.6 / PCC2.6.4：公共station（第四行唯一名称）、awake线路＋始发站、共享待命车池、GLOBAL偏好／RESTRICTED限制、批次最小成本匹配、独立JVM计算线程、提交前版本与车身复核。PCC显示策略、访问引用、请求与决策；STCS发放MA、STA传递契约、STF操作实体的边界不变。旧awake需重写，旧站名自动迁移；保留列车/库位/账本。

[中文契约](../Common/doc/SAL-SHARED-DISPATCH.md) · [English contract](../Common/doc/SAL-SHARED-DISPATCH.en.md) · [中文生产测试](../SkyATO-Lite/TEST.zh.md)

**[修正 · 2026-11-25]** STF5.1.2 / SAL0.7.6：手动司机选定前进或后退后才自动申请FS/MA，取得驾驶权但空挡时不申请。手动纳管放宽为车身任意部分覆盖depot并停稳3秒，自动提供随机六位码；也可停稳后 `/sal handover` 立即申请，再 `/sal handover 六位码` 确认、`/st release` 移交。自动回库中心停车不变。


[中文](../Common/README.zh.md) · [English](../Common/README.en.md) · [Français](../Common/README.fr.md) · [Nederlands](../Common/README.nl.md) · [Русский](../Common/README.ru.md) · [日本語](../Common/README.ja.md) · [文語體](../Common/README.ja.classical.md)

## Current role / 当前职责

Train entities, physics, chunk tickets, manual driving, TIMS and executable ATP. / 列车实体、物理、区块票据、手动驾驶及保护执行。

## **[ADDED / CHANGED · 2026-11-24]**

New driving sessions request FS by default; authority is still required before motion. SAL actuation goes through STA and the owning entity/region thread. Legacy automatic signs and mode auto/automatic are removed. SAL handover requires confirmation and explicit release of the same driving lease. / 默认申请FS并等待有效MA；自动驾驶实体操作经STA；旧伪ATO移除；纳管须确认并释放同一驾驶权。

[English driver guide](../Common/doc/driver/README.en.md) · [中文驾驶说明](../Common/doc/driver/README.zh.md) · [Handover](../Common/doc/SAL-MANUAL-HANDOVER.md) · [Cab direction](../Common/doc/CAB-SWITCH-DIRECTION.md)

## Compatible set / 配套版本

**[UPDATED · 2026-11-28] STA2.10.2 / STF5.1.9 / STCS4.4.1 / SAL0.9.6 / PCC2.7.2. The older dated sets below are historical.**

STA2.9.2 / STF5.1.4 / STCS4.3.6 / SAL0.8.0 / PCC2.6.4. Stop and back up before replacing plugins; preserve trains, graph, route state and occupancy ledgers. / 停服备份后更新，保留列车、图、线路与占用数据。

[Validation / 验证](../VALIDATION.md) · [Breaking changes / 破坏性更新](../README.md#breaking-changes--破坏性更新)


## **[2026-11-25] Centre-aligned storage / 中心停车**

**[破坏性修改 · 2026-11-25]** depot改为列车中心对牌；空间不足时只在本库位边界内调整计划中心，整列放不下则换位。同股道相邻库位沿轨中分并留净间隔；单端深处先停，双端评估两侧合法路径；出入库都排除车身阻挡。PCC显示容量、类型、范围和目标偏移。旧车头停车位置须手动调整，station语义不变。

**[BREAKING · 2026-11-25]** Depot stops now align the consist middle. Clamp the planned centre inside its own berth; reject an oversized train and consider another berth. Neighbouring markers split along-track space with a net gap. Single-ended roads fill deep first; double-ended roads consider both legal approaches. Body obstructions exclude blocked departures and arrivals. PCC displays capacity, access type, boundaries and target offset. Manually reposition old front-aligned trains; station semantics stay unchanged.

[中文设计、契约与配置](../Common/doc/SAL-CENTRE-STABLING.md) · [English design and contract](../Common/doc/SAL-CENTRE-STABLING.en.md)
