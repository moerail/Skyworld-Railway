# SkyRail Suite 2026.11.28 — Authority Transition

**[修正] SAL0.9.4**：已验证的新运行段路径优先于旧路径心跳；异步回复期间保留最新需求，同车仅一个请求在途。相同路径继续静默续租，失败请求限频重试，图版本及重置围栏保留。

配套 **STA2.10.1 / STF5.1.7 / STCS4.4.1 / PCC2.7.0**。本轮仅SAL代码变更，整包包含上一版列车名Tab补全及手动状态同步修复。替换JAR时移走旧SAL版本，保留配置、线路及占用账本。

根据生产日志定位：20边新计划仍在续租17边旧需求，导致旧路径末端1米MA。修复相应心跳饿死新请求的代码；仍需生产复测实际列车通过。未启动测试服、未部署生产服，不清占用，不解除TR/PT/TIMS。test1的库位空间不足独立处理。

[中文规则与复测](SAL-AUTHORITY-TRANSITION.md) · [English](SAL-AUTHORITY-TRANSITION.en.md) · [验证记录](../../VALIDATION.md)
