# 手动接管、孤立自动状态与路径诊断

**[修正／新增 · 2026-11-28]** 配套 STA 2.10.1、STF 5.1.7、STCS 4.4.1、SAL 0.9.3、PCC 2.7.0。本版不改变运行许可、车身占用或真实故障的安全条件。

## 接管与恢复

~~SAL 没有任务的车一律不能 override。~~ 如果 STF 仍报告自动配置、真实自动会话或重启恢复状态，管理员可以 `/sal override test1`，不再要求存在运营任务。

SAL 使用独立、持久化的恢复队列，不伪造运营线路任务。先保持停车，取得新鲜的整列停稳观测，撤回旧 MA，再经 STA 交还手动。`/sal status` 显示恢复阶段和等待原因。重启会重新验证旧许可已撤回，不沿用上次未完成的证明。真正的手动车没有自动残留时拒绝此操作，不撤销它的正常许可。

完成后 `/st drive`。已经持有合法驾驶权时再次 `/st drive`，也会清理遗留自动属性及自动恢复标记，保留原驾驶租约。实际仍由自动会话持有的车不能靠重复手动命令抢走。

TR/PT、真实 TIMS 故障、隔离状态和车身占用不会由此解除。若 TIMS 已 COMPLETE/CONFIRMED 且 hold=false，不必反复 TIMS ack。TR 仍须由合法手动驾驶员检查并按既有流程确认；接管本身不会授予 MA。

## 列车名与 Tab

**[新增]** 以下命令可用当前列车名，并按输入前缀 Tab 补全：

- `/sal stop test2`：暂停任务。
- `/sal resume test2`：检查后先回库；没有任务不会自动创建一个。
- `/sal finish test2`：停稳后结束任务。
- `/sal override test2`：撤回自动控制并转手动。
- `/stcs automatic test2`：只读查看路径、MA、待排道岔及阻挡。
- `/stcs occupancy test2`：只读占用观察。
- `/stcs integrity test2`：只读完整度观察，也支持名称补全。
- `/stcs sr test2 <目标设备UUID>`：列车用名字；目标仍为设备ID。
- 控制台 `stcs ma clear test2 confirm`：支持账本中记录的名称，保留原有人工巡查确认及列车仍在场时的拒绝条件；不是普通恢复步骤。

UUID仍兼容。名称大小写不敏感；重名拒绝解析，Tab提供UUID消歧。改名后使用新名字，内部任务和许可仍按UUID关联。`/sal release`操作驾驶员当前车；`handover`后仍是六位确认码；设备、访问点、竞争组UUID不改为列车名。

## 本次短 MA 的诊断

截图显示 FS MA 终点仅剩1米、原因为 ROUTE_END，TIMS正常；`/stcs competition`无组时不能推断是竞争组卡死。冻结占用只阻挡与其相交的实际资源，不能整本清空。

更新后在停车时执行 `/stcs automatic test2` 和 `/sal status`，保留完整输出。前者显示 STCS 实际接收路径的修订、边数、首段和末边、当前偏移、正式 MA 的 EoA、下一待排道岔及锁持有者；后者显示 SAL 计划终点和提交路径。两者都不申请许可、不拨道岔、不清占用。

若 STCS 路径已在当前边结束，先核对 SAL 是否只提交了该段；若仍有后续边，核对待排道岔、转换结果及他车实际阻挡。ROUTE_END仅表示当前授权路径端点，不能证明整条运营线路完成。本版尚未取得这次生产现场的完整路径输出，**不宣称已修复该现场短MA原因**。

## 回归步骤

1. 在无SAL任务但仍显示SAL自动的旧车上 `/sal override <列车名>`，观察 `/sal status` 完成后 `/st drive`。应为手动且保持停车，TR/PT与TIMS不被解除。
2. 已持有人类驾驶权而自动属性残留时，再次 `/st drive` 应修正属性，不更换司机租约；真实自动会话仍必须先override。
3. 对真正手动车override应拒绝，不撤掉它的正常MA。断开STCS数据时，孤立恢复应等待而非宣告成功。
4. 对有任务的车试 `/sal res<Tab> test<Tab>`；名称应可补全，`resume test2`不再出现Invalid UUID。重名应明确要求消歧。
5. 短MA现场运行上述两条只读诊断；调用前后车、MA与道岔状态不应因诊断而改变。

## STA契约

v8 `AutomaticTrainService.controlState(UUID)` 增加只读 `ControlState(train, automaticConfigured, automaticSession, restartPending, owner, observedAt)`；真实会话owner包括PARKED会话。默认null兼容旧提供者，SAL必须视为未知并提示配套更新，不推断已手动。控制状态和车辆视图均须新鲜（1000ms内且非未来）。仍沿用原释放、换通道及手动移交契约，无新增Message／Packet编号。STF在最终提交时重新验证停稳与STCS许可失效，保留TIMS/TR/PT。
