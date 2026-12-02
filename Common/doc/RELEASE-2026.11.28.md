# SkyRail Suite · 2026.11.28

STA 2.9.3 · STF 5.1.6 · STCS 4.3.6 · SAL 0.8.2 · PCC 2.6.4.

- 修复 TIMS CONFIRMED 后暂态 TIMS Trip 的来源丢失与自动恢复停滞；新鲜完整自检后受控 TR→PT→SB，独立跳闸及真实故障不解除。
- 库内 SAL 待命车主动尝试安全自愈，不必等到发车任务；运行车沿既有许可撤回握手恢复。持久化保留有证据的暂态 Trip 来源，旧无来源 TR 不猜测安全。
- 本车明确为手动驾驶、旧 SAL owner MA/SR 均撤销时清理失效任务，恢复 depot 纳管提示；不受其他车辆任务影响，不清账本。
- 新增只读 /sal info，八格内最多四个登记设备，显示绑定、验证、附近车状态、覆盖、纳管阻断原因、站点引用和叫车队列。
- 各语言手册与 STA 契约同步，编号及 DTO 结构未改变。保留上一版司机确认并 /st release 才切 enforce 的规则。

备份后配套替换 JAR，保留数据。旧无来源 TR 仍需诊断，不能自动放行。测试服保持关闭，生产实车验收待用户进行。

验证：26.2／26.3 各 138 项 Java 测试通过；各语言文档本地链接通过校验。含暂态跳闸来源、手工 TIMS ack 后恢复、库内主动恢复、独立 TR/PT 保护、旧任务与其他车辆隔离、只读诊断等回归。无实车验收声明。

[中文规则与验收](SAL-RECOVERY-DIAGNOSTICS.md) · [English](SAL-RECOVERY-DIAGNOSTICS.en.md) · [中文完整测试手册](../../SkyATO-Lite/TEST.zh.md)
