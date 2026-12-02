# TCF 0.1.6 运行牌对照

本次以本地 `Github_TrainCarts/TrainCarts` 源码为依据；配套 STF **5.1.12TC.2**。这是普通铁路、普通矿车范围的对照，不代表整个 TrainCarts 已移植。

| 牌子 | 本轮对齐的语法与行为 | 仍有边界 |
| --- | --- | --- |
| station | 整列中心停车；第二行 `station 2m 4l` 的偏移与发车曲线；第三行等待时间；第四行方向、速度、`max`、`route`；单侧红石决定发车方向；断电撤销停车；停站拉杆输出 | 道岔处要求将已占用的刚性编组横向改道时仍报告不可用方向；自定义轨道不支持 |
| launch / launcher | 第二行距离、时间或加速度，`l` / `b` 线性与 Bezier 曲线；第三行速度、相对速度、速度上限与额外能量；第四行方向；结束后交还滑行 | 保留 STF 的实体、轨道、区块安全边界及速度限制 |
| destination | 第三行为节点名，第四行为下个目的地；第四行空白保留当前值；循环 route 支持重复站名和持久化游标；红石触发可覆盖当前目的地 | 图只包含可扫描的原版轨道；未知目的地诊断不自行停车 |
| spawn | 第二行速度与间隔可交换，负速度反向发车；第三、四行组合 `mmm`、`3m`、`2[mm]`；`[mmm]` 居中、`[mmm` 车尾贴牌、`mmm]` 车头贴牌；方向过滤及侧面供电；红石边沿与定时器 | 仅普通矿车，最多 32 节；命名保存列车、混合车种及附件模板暂不支持 |
| switcher / tag | 标签语句优先于目的地，默认语句最后；每个道岔只执行本地出口决定；下方同向附加文本牌可写显式方向语句 | 只支持文档列出的标签、目的地、布尔语句，不支持 TC 完整表达式、计数器和 from/to |
| destroy | 实车进入或受控红石事件时销毁；不阻断图扫描，也不提前制动 | `[cart]` 单车动作暂不支持 |
| property | 补齐 addtag / settag / remtag 等标签别名、route set/add/remove/clear、带单位 speedlimit；条件布尔属性在占用期间重算；错误的元数据属性不停车 | 不是 TC 完整属性注册表；命名保存 route 不支持 |
| announce | 第三、四行直接拼接，保留空格，转换 `&` 颜色；读取下方同向文本牌 | 附加文本限制 32 层；特殊远程广播模式不支持 |
| eject | 第三行相对位移、第四行 yaw/pitch；`eject at` 使用绝对位置；相对位移限制 10 格；显式清客可越过 playersExit=false | 跨区通过玩家自身调度器处理；客户端视角体验仍需人工验收 |

## 常用写法

每个例子依次为牌子四行。

```text
[+train]
station 4l
10s
continue max
```

整列中心停十秒，然后在四格内线性加速到列车上限。`forward` / `backward` 按 TC station 的旧语义相对入站方向；`left` / `right` 相对牌面。第四行留空会保持停站。

```text
[+train]
station
5s
route max
```

等待五秒后查询目的地出口；没有目的地或有效连接时等待。第四行也可加方向作为无路线时的回退；已在当前目的地时保持停站。

```text
[+train]
launch 20tl
0.2 +0.1
backward
```

二十 tick 线性发车，速度上限 0.2，额外能量 0.1，按入站方向反向。降低速度上限在曲线结束时应用。

```text
[train]
spawn -0.2 00:05
[mmm]

```

供电期间每五秒生成居中三节普通矿车，并反向发车。普通 `spawn` 不写速度时生成后静止。`[+train]` 除首次发现激活外，也响应实际红石边沿。

## 核对依据

核对了本地 TC 的 `SignActionStation`、`Station`、`GroupActionWaitStationRouting`、`SignActionLauncher`、`LauncherConfig`、`LaunchFunction`、`MemberActionLaunch`、`SignActionSpawn`、`SpawnSign`、`TrainSpawnPattern`、`SignActionDestination`、`SignActionSwitcher`、`SignActionDestroy`、`SignActionProperties`、`SignActionAnnounce`、`SignActionEject` 及对应属性、牌子电源和附加文本实现。

TC 的纯数学 LaunchFunction 经适配后使用，MIT 声明随插件打包。实测依据见 [VALIDATION.md](VALIDATION.md)。

尚未移植的其他 TC 牌子（如 wait、blocker、mutex、detector、trigger、enter、skip）不列作本版已支持功能；相应牌型仍明确拒绝，避免被误认为已生效。
