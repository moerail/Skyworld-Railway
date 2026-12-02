# SkyRail Suite 2026.11.28 — Manual State

配套 STA **2.10.1** / STF **5.1.7** / STCS **4.4.1** / SAL **0.9.3** / PCC **2.7.0**。替换整套配套JAR，保留配置和持久化数据；不需要清空占用账本。

**[修正]** 合法手动接管清理遗留自动属性；无运营任务的孤立自动状态可经管理员override恢复，先停稳撤回旧许可。TR/PT、真实TIMS故障、隔离及车身占用保持。

**[新增]** SAL列车指令接受列车名及Tab前缀补全；UUID兼容，重名拒绝。STCS列车选择器同步支持名称；设备／竞争组ID保持原义。增加只读自动路径诊断，解释短MA的实际提交路径及末端，而不是清除安全记录。

未增加STA Message或Packet编号；增加可选只读ControlState方法，旧提供者未知时拒绝孤立恢复。PCC本轮无需修改。

生产截图中的FS 1m ROUTE_END原因仍需完整诊断，不将本版描述为已解决该现场问题。未启动测试服、未部署生产服。

[中文规则与测试](MANUAL-CONTROL-STATE.md) · [English contract](MANUAL-CONTROL-STATE.en.md) · [SAL中文手册](../../SkyATO-Lite/MANUAL.zh.md) · [验证记录](../../VALIDATION.md)
