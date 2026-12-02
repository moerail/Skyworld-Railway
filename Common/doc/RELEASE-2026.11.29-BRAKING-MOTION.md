# SkyRail Suite 2026.11.29 — Braking Motion

**[修正]** 正常等待改为曲线制动，保留原停车边界；必须硬停时同步内部速度与旧运动目标，实体零速由各成员真实回报。有效回库计划在 MA 和资源条件允许时连续运行，真实折返与保护停车保留。

| 模块 | 版本 |
| --- | --- |
| STA | 2.10.3 |
| STF | 5.1.10 |
| STCS | 4.4.1 |
| SAL | 0.9.7 |
| SkyPCC | 2.7.2 |

**配套更新要求：** STA、STF、SAL 必须一起更新。没有新增消息编号或线缆字段；已有 DRIVE_INTENT 增加制动请求语义。保留 MA、EoA、TR/PT、TIMS、占用和道岔保护。不清空账本，不启动测试服。

[中文说明及验收](BRAKING-AND-HARD-STOP.md) · [English contract and verification](BRAKING-AND-HARD-STOP.en.md) · [验证记录](../../VALIDATION.md)

ZIP 包含完整 JAR、源码、各语言手册与校验清单；解压后相对链接仍可使用。
