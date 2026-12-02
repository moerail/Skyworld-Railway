# SkyRail Suite 许可范围 / Licensing

Copyright (c) 2026 Skyworld Minecraft Server & SkyRail Suite Contributors & Moerail/Saionji_Rin

| 组件或目录 | 本次及后续版本的许可 | 原文 |
| --- | --- | --- |
| SkyTrainFolia / STF | MIT | [LICENSE](SkyTrainFolia/LICENSE) |
| SkyworldTrainAPI / STA | MIT | [LICENSE](STA/LICENSE) |
| STCS | AGPL-3.0-only | [LICENSE-AGPL](STCS/LICENSE-AGPL) |
| SkyATO-Lite / SAL | AGPL-3.0-only | [LICENSE-AGPL](SkyATO-Lite/LICENSE-AGPL) |
| SkyPCC（前端与后端，独立图片授权除外） | AGPL-3.0-only | [LICENSE-AGPL](SkyPCC/LICENSE-AGPL) |
| Common/shared、共享构建/打包工具与项目文档 | MIT | [LICENSE](Common/LICENSE) |
| 既有 STF-TC / TCF 兼容预览 | MIT | [STF-TC](SkyTrainFolia-TC/LICENSE)、[TCF](TCF/LICENSE) |

本仓库不是“整套代码任选 MIT 或 AGPL”的双许可。以组件边界为准；AGPL 组件内的实现、测试和专用脚本适用该组件许可。既有第三方 MIT 材料保留其原声明，图片见[独立授权范围](Common/ASSET-LICENSE.md)。

STF 与 STA 的 MIT 许可允许使用、修改、合并、分发及销售，须保留版权和许可声明。仅通过 STA 的 MIT 接口开发独立扩展，不会仅因该接口本身要求扩展开源。

STCS、SAL 与 SkyPCC 使用 GNU AGPL v3（仅版本 3）。分发其覆盖的修改版时，须遵守 AGPL 关于许可、声明和 Corresponding Source（对应源代码）的要求；通过网络与修改版交互的用户须按第 13 条获显著的免费源代码获取途径。网络交互本身不等于第 0 条所称 convey。AGPL 允许商业运行和收费销售；不能附加禁止商业使用或销售的限制，也不能将受其覆盖的修改版改为专有许可。独立作品或聚合的边界由许可原文决定，不笼统要求服务器上所有插件开源。

## 对应源代码 / Corresponding Source

本次发布：[suite-2026.12.02](https://github.com/moerail/Skyworld-Railway/tree/suite-2026.12.02)，同一 GitHub Release 附带完整源码包、五插件发行包、校验值与构建脚本。构建步骤见 [Common/build.ps1](Common/build.ps1) 和[验证记录](VALIDATION.md)。STCS 的游戏内帮助/版本输出、SAL 的帮助与 SkyPCC 顶栏提供源代码链接。运行自己修改的版本时，应将提供给交互用户的链接指向自己版本的完整对应源代码，而不能只指向未包含修改的上游。

这次变更不撤销已发布旧版本的 MIT 授权；旧版本仍可依其原许可使用。

## 第三方声明

STF 对 TrainCarts / BKCommonLib 的致敬及派生部分保留 MIT 声明。原有 [TrainCarts 声明](SkyTrainFolia/src/main/resources/META-INF/NOTICE-TrainCarts.txt) 不被项目版权行替代。

规范文本：[GNU AGPL v3](https://www.gnu.org/licenses/agpl-3.0.html)（尤其第 0、4–6、13 条）。本页是范围说明，冲突时以相应完整许可原文为准。
