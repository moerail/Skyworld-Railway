# STA v8 ATO 编号与接口契约

**[修正 · STCS4.4.2 · 2026-11-29]** 扫描仅访问已加载区块，未加载或距离上限保留旧连接并记录独立诊断；诊断变化不提升拓扑版本。图更新按完整路径依赖处理，保留无关列车的MA需求、预约与方向；实际断轨、受影响路径和保护条件仍生效。 [Details / 详细规则](SCOPED-GRAPH-UPDATES.md)

**[修正／新增 · 2026-11-29 · STA2.10.3 / STF5.1.10 / SAL0.9.7]** 正常等待按配置曲线制动，保留原停车边界；硬停同步内部速度与旧运动目标，各成员回报真实零速。回库在路径有效、MA及资源允许时连续运行并静默续租；真实折返仍须停稳。MA、EoA、TIMS、TR/PT及占用保护保留。 [Details / 详细规则](BRAKING-AND-HARD-STOP.md)

**[修正 · 2026-11-29]** 不改DTO、Message/Packet及1000ms车辆新鲜度门槛。读取车辆/成员样本后再取检查时间，运营投影复用同一帧；PCC响应时间取组装完成时刻。 [Details / 详细规则](TURNBACK-OBSERVATION.md)

**[新增／修改 · STA2.10.2]** maneuverClearanceBlocks只读报告折返净空，默认7.5格。OperatingNetworkService.Train增加可选intention（planningOnly=true、图版本、时间、阶段与分段）。原PARKED可凭原保存位置的停稳证明恢复为库内调整任务，仍需新MA；不改变Message/Packet编号。 [Details / 详细规则](DEPOT-RESTART-AND-INTENT.md)

**[修正 · SAL0.9.4]** SKY_ATO私有Packet5110路径请求与Packet5115续租的编号／语义不变；SAL在单请求在途条件下优先发送最新已验证需求，续租不能取代变更路径提交，仍由STCS判定许可。 [Details / 详细规则](SAL-AUTHORITY-TRANSITION.md)

**[新增 · STA 2.10.1]** v8服务增加只读 ControlState(train, automaticConfigured, automaticSession, restartPending, owner, observedAt)。旧提供者默认返回null，未知不得推断已手动。孤立状态恢复沿用已有释放／换通道契约，无新增Message或Packet编号。 [Details / 详细规则](MANUAL-CONTROL-STATE.md)

**[修正 · SAL 0.9.2]** 已显示确认申请在原有效期内可等待短暂观测恢复，但 Packet5118 最终提交与当前状态校验不变。确认码不等于许可，保留码也不表示允许在未知状态下确认。 [Details / 详细规则](SAL-HANDOVER-RECEIPT.md)

**[修正 · SAL 0.9.1]** Packet5118移管提交的编号和最终校验不变；SAL修复跨快照时序，未来／旧回执不销毁已确认申请，仍以1500ms内的同司机租约显式回执提交。 [Details / 详细规则](SAL-HANDOVER-RECEIPT.md)

**[新增 · 2026-11-28]** TrafficCompetitionService 为服务 v11；撤回确认使用现有 ATO envelope v8、Message6508、SKY_ATO 私有 Packet5120。只证明本组旧许可撤回，不是行车许可，不对应 UNISIG 标准编号。group/generation/train/lease 围栏与原序列号必须同时成立。 [Details / 详细规则](TRAFFIC-COMPETITION.md)

**[修改 · 2026-11-28]** Packet5119 READY 是 STF 对新鲜停稳、自检及可归因暂态 TIMS Trip 的证明；SAL 不再仅凭视图 TR 否决 READY，但提交时 STF 必须原子重查。私有 Message6508/Packet5119 编号与 DTO 结构不变；独立 TR/PT 不会得到此证明。 [Details / 详细规则](SAL-RECOVERY-DIAGNOSTICS.md)

## **[新增／修改 · 2026-11-27] 重启恢复契约**

| Family | Message | Packet | 操作与边界 |
| --- | --- | --- | --- |
| SKY_ATO | 6508 | 5118 DEPOT_HANDOVER_COMMIT | 既有编号；显式司机确认与释放回执通过后才允许 SHADOW/BYPASS → ACTIVE，无 TIMS/TR/PT 清除权限 |
| SKY_ATO | 6508 | 5119 RESTART_RESTORE | 新增私有编号；restartCandidates / restoreAfterRestart，按每次启动 ticket 和新 owner 幂等恢复 |

Message 与 Packet 不混用。5119 是项目私有编号，不宣称是 SUBSET 标准映射。STA 默认实现返回空候选／UNSUPPORTED；升级 STA、STF、SAL 后启用。恢复要求旧许可已撤销且 STCS 观测新鲜，不复用旧 MA、租约或换向动作。[完整字段、失败与重启处理](SAL-ENFORCE-AND-RESTART.md)


**[新增／修改 · 2026-11-27 · STA 2.9.3 / STF 5.1.5 / SAL 0.8.1]** SHADOW／BYPASS 手动车可在 depot 申请移管；司机确认并明确 `/st release` 后，原子切到 ACTIVE（active）并进入 SAL 待命。真实 TIMS、TR/PT、调度保持与隔离状态不会自动解除。重启后，有新版持久化证据的 SAL 列车连续两秒自检通过且旧许可已撤销，库内恢复待命；原运行任务重新申请许可，先回库再待命，不重放旧 MA／换向。旧存档首次升级需人工检查并重新移管一次。 [Details / 详细规则](SAL-ENFORCE-AND-RESTART.md)

**[新增／修正 · SAL 0.8.0 / STF 5.1.4 · 2026-11-26]** depot纳管提示可补发、确认码过期刷新，停稳阈值与STF一致；出库接客和回库共用支持途中折返的分段寻路，经STCS释放旧MA、STA换向后逐段运行。hotbar等待区块加载不再清除手动牵引档，实际牵引仍被保护禁止。 [本版增量契约](SAL-MANEUVERS-AND-HANDOVER.md)

**[修正 · SAL 0.7.7 / STCS 4.3.6 · 2026-11-26]** 双车回库保留已选路径和库位，临时咽喉交通由 STCS 限制/延长 MA，不再因其他运行列车经过就丢计划。自动排道岔不得撤销另一列车 MA；目的库位净空、停放车障碍及真实故障检查保留。 [新版回库规则](SAL-RETURN-TRAFFIC.md)

**[新增／修正 · 2026-11-26]** STA2.9.2 / STF5.1.2 / SAL0.7.4：管理员 /sal override <列车名或UUID> 保持制动，确认撤销MA后退出SAL并保留手动状态，完成后可 /st drive。保留车身占用、TIMS及TR/PT，不授予行车许可。坡道定位改用STF经STA上报的实际railXYZ，不再floor实体坐标猜轨道。 [完整契约](SAL-OVERRIDE-AND-SLOPES.md)

**[新增／修改 · 2026-11-26]** 本轮当前版本 STA2.9.0 / SAL0.7.0 / PCC2.6.0（STF5.1.2、STCS4.3.5）。公共station、awake线路＋始发点、GLOBAL偏好车池／RESTRICTED限制、独立JVM快照计算与提交围栏，以[共享派车契约](SAL-SHARED-DISPATCH.md)／[English contract](SAL-SHARED-DISPATCH.en.md)为准。下文若涉及旧站名归属、每线必须有车辆段、awake车辆段＋线路，只作历史说明，不再使用。STCS的占用、MA和STA→STF执行权边界不变。

本说明最初随 STA 2.3.1、STF 4.1.1、STCS 4.2.1、SkyATO-Lite 0.1.1、SkyPCC 2.2.0 发布。
当前增量建图配套版本与新增 v9 依赖契约见 [RailGraph 增量说明](RAILGRAPH-INCREMENTAL.md)；本页的 v8 ATO 编号不变。
协议仍为 v8；这是原 v8 Java 服务的增量契约，插件版本与协议版本分别管理。

## 官方来源与编号性质

核对日期：2026-11-19，来源为 ERA 发布的 UNISIG 规范：

- [SUBSET-126 v1.1.0](https://www.era.europa.eu/sites/default/files/2026-04/index085_subset-126%20v1.1.0.pdf)，§7.1 Table 2、§7.2，PDF 第 14–15 页：ATO-OB↔ATO-TS 编号字段是 NID_PACKET_ATO，不是 NID_MESSAGE。
- [SUBSET-130 v1.0.0](https://www.era.europa.eu/system/files/2023-09/index087_-_SUBSET-130_v100.pdf)，§6.1 Table 2，PDF 第 10 页：ATO-OB↔ETCS-OB 使用 Packet Number，引用 SUBSET-143 的 NID_PACKET、Slot 1。表中 Message Data 是数据类别，不是 Message 编号。
- [SUBSET-139 v1.0.0](https://www.era.europa.eu/system/files/2023-09/index088_-_SUBSET-139_v100.pdf)，§7.2 Table 16，PDF 第 20 页：ATO 与车辆控制/反馈使用 Packet 31、32、33。

仅采用已核实的 **Packet 原编号 + 1000**。**Message 6508 是 STA 私有 ATO 外层**，与 v7 的私有 Message 6502 分开，没有真实标准编号来源。

## 实际运行的契约

新 ATO 头部统一为 `M_VERSION=8, NID_MESSAGE=6508`，强制携带 `NID_INTERFACE` 与 `NID_PACKET`。

| NID_INTERFACE | Packet | 数据/操作 | 来源 |
| --- | --- | --- | --- |
| SUBSET_139 | 1031 | SAL→STF，AutomaticTrainService.Intent | ATO_RST_data，31+1000 |
| SUBSET_139 | 1032 | STF→SAL，AutomaticTrainService.View | RST_ATO_data fast，32+1000 |
| SKY_ATO | 5100 | claim，接管 | 私有 |
| SKY_ATO | 5101 | release，释放驾驶控制权 | 私有 |
| SKY_ATO | 5102 | reverse，停稳后折返 | 私有 |
| SKY_ATO | 5103 | recover，受限 TIMS 恢复 | 私有 |
| SKY_ATO | 5104 | prepareSr，停止并隔离 FS | 私有 |
| SKY_ATO | 5105 | acceptRecoverySr，接收已批准恢复 SR | 私有 |
| SKY_ATO | 5106 | message，乘客 Title | 私有；不是协议 Message 类型 |
| SKY_ATO | 5107 | corridor，前方区块保活 | 私有 |
| SKY_ATO | 5110 | request，向 STCS 申请进路/许可 | 私有请求，不能充当 MA |
| SKY_ATO | 5111 | release，向 STCS 释放任务许可 | 私有 |
| SKY_ATO | 5112 | requestSr，申请待 PCC 批准 SR | 私有，不自行批准 |
| SKY_ATO | 5113 | requestFs，默认 FS 申请 | 私有，不自行授予 FS |
| SKY_ATO | 5114 | change，STCS→STF 道岔执行 | 私有，保留执行前 guard |
| SKY_ATO | 5115 | renew，静默续租已有进路 | 私有，不创建路径或授予 MA |
| SKY_ATO | 5116 | ParkingTarget / park，手推入位停车接管 | 私有，仅制动保持 |
| SKY_ATO | 5117 | releaseStandby，回库待命移交手动 | 私有，仅完整停稳的停车会话 |
| SKY_ATO | 5118 | acceptDepotHandover，确认移交自动待命 | 私有，显式释放回执、库位与停稳复核、一次性消费 |

5117/5118随STA 2.5.0新增，仍使用Message 6508，均非真实ATO标准编号。
新增不可变ManualDriver与ManualRelease反馈，不将断线/离车推定为显式释放。
[移管时序与STF 5.0破坏性变更](SAL-MANUAL-HANDOVER.md)。

1031/1032 仅致敬控制/反馈的方向与职责。Intent 是带 owner、sequence、expiresAt 的 Minecraft 目标距离/速度意图，
不是标准牵引/制动力百分比；View 是不可变观测，没有实现标准字段集合、周期或车辆接口。
这些 Java/JSON 整数不是标准 8 位字段的编码，不能发送给真实铁路设备。

## 已登记、尚未启用的参考编号

以下仅为 AtoProtocol.Packet 参考目录，`runtime=false`。Header 可描述这些已知类型，
执行入口与 DTO 不接受它们，尚未提供对应握手、计划下载、状态发布服务。

| 接口族 | STA Packet | 按编号顺序对应的概念 |
| --- | --- | --- |
| SUBSET_126 | 1000、1001、1002 | Handshake Request / Acknowledgement / Reject |
| SUBSET_126 | 1003、1004、1005 | Journey Profile Request / Profile / Acknowledgement |
| SUBSET_126 | 1006、1007 | Segment Profile Request / Profile |
| SUBSET_126 | 1008、1009 | Status Report / Acknowledgement |
| SUBSET_126 | 1010、1011 | Session Termination Request / Termination |
| SUBSET_130 | 1000、1001、1006 | ATO_ETCS_Status / ATO_ETCS_DMI / ETCS_ATO_Dynamic |
| SUBSET_139 | 1033 | RST_ATO_data slow |

运营线路不等于 STCS 工务线路；新增编号也没有将它们转换为标准 Journey/Segment Profile。

## 校验、兼容与权限边界

类型识别使用 `(M_VERSION, NID_MESSAGE, NID_INTERFACE, NID_PACKET)` 全组，不能只看整数。
SUBSET_126 Packet 1000 与 SUBSET_130 Packet 1000 是不同类型。Packet 1003 与既有 ETCS Message 1003 也是两个命名空间。
既有 MA **Message 1003 / Packet 1015**、遥测 **Message 1136** 保持原值及原契约。
ATO 请求必须取得 STCS 的有效许可才能牵引；控制意图不能充当 MA。

Header 构造时拒绝错误版本、Message、缺失接口族、未知接口族/Packet 配对；require(expected) 再验证具体操作与启用状态。
Intent/View 的规范构造器校验头部，Gson record 反序列化也经过这些校验。缺头部的旧 JSON 不能静默猜测。
旧参数 Java 构造器保留，自动生成正确头部；新增带 Header 的服务重载先校验再委托原实现。
SAL 实际控制、STF 默认 FS、STCS 道岔执行均已改用带 Header 入口。
旧无 Header 方法仅作为进程内兼容入口保留，不能用作未校验网络解码入口。

本次没有新增网络传输、鉴权或安全认证。编号不替代 owner/lease、序列围栏、图版本、有效期、TIMS、MA、
道岔占用与所属线程检查。物理实体操作仍只由 STF 在所属线程执行。

## 更新与验证

保留配置、任务、轨道图与占用账本；配套替换 STA/STF/STCS/SAL 并完整重启。View/Intent 新增 record 字段会改变
规范构造器与反射结构，外部消费者应重新编译并识别新头部；旧参数列表 Java 构造器保留。
PCC 既有 MA 与 SR 审批格式没有改变。

AtoProtocolContractTest 检查标准映射、接口族重号、Message/Packet 错位、版本错误、预留编号拒绝、Gson 往返及畸形头部、
不可变观测/路径，以及控制、许可、道岔入口在错误头部到达委托前拒绝。

验证结果：2026-11-19 完整构建成功，26.2、26.3 各 97 项 Java 测试通过（启用断言），包含新增契约测试及既有
权限、序列围栏、TIMS、MA、释放竞态测试。日志为 `Common/logs/ato-protocol-20261119.log`，
五个配套 JAR 与 SHA256 清单位于 `Latest/`。本补丁未再次运行实车场景，未修改生产服务器。


## **[修改 · 2026-11-25] 中心停车与库位容量**

**[破坏性修改 · 2026-11-25]** depot改为列车中心对牌；空间不足时只在本库位边界内调整计划中心，整列放不下则换位。同股道相邻库位沿轨中分并留净间隔；单端深处先停，双端评估两侧合法路径；出入库都排除车身阻挡。PCC显示容量、类型、范围和目标偏移。旧车头停车位置须手动调整，station语义不变。

配套 STA2.8.0 / STF5.1.0 / STCS4.3.5 / SAL0.6.0 / PCC2.5.0；以上旧版章节保留为历史实现说明，depot旧领车参考以本次中心参考为准。[完整边界、配置、契约与重启规则](SAL-CENTRE-STABLING.md) · [English](SAL-CENTRE-STABLING.en.md)
