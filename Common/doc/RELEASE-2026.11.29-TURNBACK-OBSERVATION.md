# SkyRail Suite 2026.11.29 — Turnback Observation

配套 **STA2.10.2 / STF5.1.9 / STCS4.4.1 / SAL0.9.6 / PCC2.7.2**。

- **[修正]** 先采样再取得检查时间，避免站台原地折返在RETURN_RELEASE把正常新帧误判为未来；车头、车身和运营意图使用一致的观测帧。
- **[修正]** 小数路径终点直接按末边插值，避免采样为空导致运营意图失效。
- **[新增]** 折返等待显示分项原因；PCC解释意图缺失/过期，并显示最近报告的任务阶段。
- **[核对]** 使用此前生产导出430复算原地换向一次、约129.15m至所示目标；当前9431实时占用不由旧图证明。

保留真正过期/未来观测、车身缺失、停稳、TIMS、TR/PT、旧MA释放与新MA申请检查。未清占用、未启动或部署服务器。更新后PCC页面Ctrl+F5。物理瞬停与内部速度曲线的独立问题本轮尚未修改。

[中文规则与复测](TURNBACK-OBSERVATION.md) · [English](TURNBACK-OBSERVATION.en.md) · [生产图核对](PRODUCTION-TURNBACK-AUDIT-2026.11.29.md) · [验证记录](../../VALIDATION.md)
