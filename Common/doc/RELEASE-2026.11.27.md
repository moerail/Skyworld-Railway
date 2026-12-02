# SkyRail Suite · 2026.11.27

STA 2.9.3 · SkyTrainFolia 5.1.5 · STCS 4.3.6 · SkyATO-Lite 0.8.1 · SkyPCC 2.6.4.

## 新增／修改

- 手动 SHADOW/BYPASS 列车允许 depot 申请纳管。司机确认及明确 /st release 后，复核通过才原子启用 ACTIVE/enforce 并进入 SAL 待命。
- SAL 归属、原停车类别、目标与安全证据持久化；启动后逐车加载必要区块、连续两秒复核。库内车恢复待命，原正常运行任务重新申请许可，先回库再待命。
- 旧 MA、驾驶权租约、进路和换向动作不重放。私有 STA Message6508 / Packet5119 提供每启动 ticket、新 owner、幂等恢复与人工取消围栏。
- 司机释放或丢失不再将 TR/PT 清成 SB；真实 TIMS、Trip、调度保持、隔离及异常任务不自动解除。

## 升级注意

一起替换 STA/STF/SAL，保留数据和占用账本。旧文件首次升级缺少可信归属／保护证据，需人工检查并重新移管一次；此后可自动自检恢复。不可编辑 clean-tims 字段绕过检查。回滚恢复配套二进制与同一份数据备份。

## 验证 / Validation

26.2 与 26.3 各 136 项 Java 测试通过（启用断言），含新契约、模式切换、释放保留 TR/PT、持久化、重启时效／故障围栏和先回库计划重建。未启动测试服，未操作生产服。本包不代表已完成实车验收。

[中文契约](SAL-ENFORCE-AND-RESTART.md) · [English contract](SAL-ENFORCE-AND-RESTART.en.md) · [中文测试手册](../../SkyATO-Lite/TEST.zh.md)
