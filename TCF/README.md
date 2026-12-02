# TrainCartFolia — B5.1.12TC.2-TCF0.1.6

TCF is a standalone railway gameplay plugin on STF's Folia train engine. **This is a preview, not full TrainCarts compatibility.** The current comparison requires the separate **SkyTrainFolia 5.1.12TC.2** build, Java 25 and the adapted Shiroha/Folia 26.2 or 26.3 core. TrainCarts, BKCommonLib and STA are not required. Standard STF 5.1.12 is retained separately for full SkyRail.

TCF 是基于 STF 的独立铁路玩法层。本首版提供牌子交互、异步 RailGraphLite 寻路、站停发车、目的地与线路、属性与标签、广播、清客和普通矿车生成／销毁。**不是全部 TC 玩法或原版手感等价的声明。**

## Baseline and installation / 基线与安装

The version has two parts: **B5.1.12TC.2** is the exact STF Baseline/flavour; **TCF0.1.6** is TCF's own release. TCF refuses a different STF version, including ordinary 5.1.12. Gameplay contract v1 has additive `coast` and `speedLimit` methods in this baseline; TCF requires this exact TC.2 baseline. The TC implementation is isolated in `../SkyTrainFolia-TC` for comparison before future integration into standard STF.

版本前半段向 ERTMS Baseline 命名致敬，不代表任何真实铁路认证。后续升级 STF 时，先验证接管接口、轨道行为和测试，再更新 TCF 的基线；TCF 自身功能变更单独升级后半段。

1. Use a separate test server first; stop it before changing JARs.
2. Install the matching `SkyTrainFolia-5.1.12TC.2.jar` and `TrainCartFolia-B5.1.12TC.2-TCF0.1.6.jar`.
3. For this preview, remove STCS and SkyATO-Lite from that installation. TCF rejects concurrent railway-control mode. The full SkyRail distribution remains a separate option.
4. Start normally. A default installation requires no new STF configuration.

当前采用服务器级玩法选择，但控制权逐列车申请。未被 TCF 接管的列车保持原 STF 行为。不要让原版 TrainCarts 同时管理这些实体。

## Commands / 命令

`/train` is the primary command; `/tcf` is a compatibility alias. Commands require `tcf.admin` (operator by default), except help and player language selection. Physical management commands retain their STF permissions. Building TCF signs requires `tcf.build`.

| Command | Behavior / 用途 |
| --- | --- |
| `/train version` | Baseline and TCF version / 查看配套版本 |
| `/train list` | List known STF trains and ownership / 列车列表 |
| `/train claim <train>` | Take a stopped train without a driver / 接管停稳且无司机的列车 |
| `/train release <train>` | Return a fully stopped train to STF / 停稳后释放 |
| `/train start <train> [speed]` | Launch, then coast; default 0.4 blocks/tick / 起步或恢复 |
| `/train stop <train>` | Brake and cancel the current station action / 停车 |
| `/train destination <train> <name>` | Set a destination; `-` clears it / 设置或清除目的地 |
| `/train route <train> <stop1> <stop2> ...` | Set a cycling list of destination names; no stops clears it / 设置循环目的地表 |
| `/train tag <train> add\|remove <tag>` | Add/remove a tag / 标签 |
| `/train status <train>` | Current operating state / 当前状态 |
| `/train spawn <name> [members]` | Spawn 1–32 normal carts on rail at the player's feet, then claim / 脚下轨道生成 |
| `/train destroy <train>` | Remove the controlled consist / 销毁已接管编组 |
| `/train reroute` | Asynchronously rescan loaded chunks and rebuild RailGraphLite / 后台重建 |
| `/train reroute <train>` | Discard that train's cached switcher connection and recompute / 单车重算 |
| `/train scan [radius]` | Scan nearby carts using STF / 扫描附近矿车 |
| `/train graphscan [radius]` | Scan 0–4 chunks of rail geometry; default 2 / 局部轨道图扫描 |
| `/train property <train> <key> [value]` | Query or set a property; also accepts get/set / 查询或设置属性 |
| `/train language <language>` | `zh`, `en`, `fr`, `ja`, `ru`, **`nl`**, `ja_classical` |

Train arguments accept exact names or UUIDs. Names in these commands cannot contain spaces. Destination command text can contain spaces; route command entries are space separated.

## Sign headers and mounting / 牌头与安装

Signs attach to the rail's sign column: below the rail or on the side of its support, including sign stacks. Both sign sides are read. They do not select the nearest unrelated track.

| Header | Activation |
| --- | --- |
| `[train]` or `[tcf]` | Powered / 红石供电时 |
| `[+train]` | Always / 始终 |
| `[-train]` | Disabled / 禁用 |
| `[!train]` | Unpowered / 无电时 |
| `[/train]` | Rising edge while the train is at the sign / 列车位于牌处时的上升沿 |
| `[\train]` | Falling edge while the train is at the sign / 下降沿 |
| `[+train:n]` | Entering from the north; `n/s/e/w`, relative `f/b/l/r` supported / 来向过滤 |

Redstone is sampled on the owning region at the train tick. Pulses shorter than one tick are not guaranteed; there is no remote-train wildcard header. `[cart]` individual-member actions are deliberately rejected in this preview. Existing unsupported signs produce a sign error when reached; building unsupported types is rejected.

### Station / 站停

```text
[+train]
station
5
forward
```

The **whole consist centre** aligns with the rail centre, waits five seconds, then departs. Line two also accepts a signed metre offset and launcher curve, e.g. `station 2m 4l`. Fourth line blank holds indefinitely; `/train start` releases it. `reverse` requires the entire train stopped and its turnout passage locks cleared. `forward`/`backward` follow the incoming train direction, as in TC legacy station parsing; `continue`/`reverse` remain aliases. `left`/`right` are relative to the sign facing, not the incoming train; compass directions and their one-letter aliases also work. A direction without a connected rail port holds with an explicit unavailable-direction state. Departure can include a speed. Delays accept seconds, `ms`, `s`, `m`, or `minutes:seconds`.

站停提前沿当前选定轨道发现，以 STF 的权威轨道帧和实际行驶距离制动，逐帧限制前进边界。支持整列中心、偏移、单侧红石发车、停站输出拉杆及断电取消停车；第四行可组合 `route`、方向、速度或 `max`，无有效路线时等待。

### Destination and routes / 目的地与线路

```text
[+train]
destination
Central
Depot
```

Third line names this location; fourth optionally names the next destination. A named route advances cyclically when the corresponding destination is reached. As in native TC, a blank fourth line leaves the destination unchanged. A route can supply the next stop; otherwise only a nonblank fourth line changes it. A destination sign alone does not stop a train; add a station sign on the same rail to stop there.

目的地名称在同一世界内必须唯一。未知目的地或没有可达路线只显示警告，列车沿当前轨道继续滑行并允许手推；不自动猜测道岔走向。重复目的地、搜索超限及物理／道岔故障仍保留等待处理。异步规划在普通轨道上不强制停车，需要选择前方道岔时才等待结果。新发现或更改的目的地牌在列车经过时也会补录轨道图；图更新或 reroute 会使失败结果失效并重算。

### Switcher / 道岔选路

```text
[+train]
switcher


```

Put the sign at a **flat vanilla rail junction**. At each switcher, matching non-default conditions take priority. Otherwise a destination lookup returns this switcher's exit; the default row applies when destination handling does not apply. Graph search examines downstream connectivity, but only the approaching switcher is physically selected. A later switcher makes its own decision. Ordinary rails retain their real shape; adjacent rails are not automatically considered connected. Slopes and curves are included; the route cannot instantly reverse on a rail.

Rows 3–4 may contain bounded selectors, including when a destination is set:

```text
[+train]
switcher
left: tag = express
right: default
```

Conditions support native bare tag names, `t@tag`, `d@destination`, `destination`, `default`/`def`, `true`/`false`, and simple negation, plus the earlier `tag = value` / `destination = value` extensions. Rows without a direction prefix imply left/right. Non-default conditions outrank destination routing, even if a default row appears first. A failed destination lookup warns and retains the current track; it does not apply the default. This remains a bounded subset of TC statements. See `TC_REFERENCE.md` for source findings and limits.

`switcher` and `destination` build RailGraphLite without balises, origins, ends or STCS infrastructure. Geometry is captured on each owning region; graph extraction and search run on `TCF-planning`. Plans carry a graph revision and are checked again against nearby live rails. Loading/scanning/unknown geometry holds the train rather than guessing. `/train reroute` does not scan live blocks from a background thread.

Turnouts are reserved until the selected passage distance and consist length have cleared. A train cannot reverse while it retains such locks. Only the local selected passage is locked; a cached graph connection does not lock or throw downstream points. Locks are never released merely by timeout. **This is not an interlocking or network-wide occupancy protection system.** The first preview only switches vanilla junction rails, not STF's registered multi-block `switch` geometry.

### Property, launch and passenger actions / 属性与动作

```text
[+train]
property
tag
express
```

Property keys: `speed`, `speedlimit`, `maxspeed`, `destination`, `tag` (`-tag` removes), `route` (comma/semicolon separated), `displayname`, `playersenter`, `playersexit`, `sound`, `invincible`, `pushable`. Boolean values use `true/false`. Mode, ownership and protection cannot be changed by a sign. Speeds accept blocks/tick, `km/h`, `m/s`, `mph`; the STF vehicle cap still applies.

`launch`/`launcher` follows the native TC layout: line two `launch`, line three speed (for example `0.4` or `20 km/h`), line four direction (`left`, `right`, `forward`, `backward` or compass direction). Blank direction means forward. Simple signed relative speeds and absolute `speedlimit`/`maxspeed` prefixes are supported. Direction aliases match station signs. The earlier preview form `continue 0.4` on line three remains an extension when line four is blank. Line two accepts native distance, duration or acceleration (`launch 4l`, `launch 20tb`, `launch 5m/s/s`). The native TC LaunchFunction drives the linear/Bezier curve, with physical bounds retained. Two-speed energy forms and relative limit changes are supported; lowering the limit is deferred until the action completes. Default launch force is 10, separate from the usual 0.4 speed limit.

`announce` concatenates raw third/fourth lines and same-facing extra text signs, translating color codes. `eject` supports relative offsets, yaw/pitch and `eject at` absolute positions, using passenger entity schedulers. `destroy` removes the controlled train on actual entry through STF's removal flow. It is transparent to graph discovery and does not brake a train merely because the sign is ahead. Normal boarding and the `playersenter/playersexit` properties reuse STF.

### Spawn / 生成

```text
[train]
spawn
mmm

```

This native TC layout generates three normal minecarts when powered, initially stationary. Lines three and four are concatenated; `mmm`, split `mm`/`m`, `3m`, nested patterns such as `2[mm]`, bracket placement and a numeric count are supported (maximum 32). Options belong on line two: `spawn 0.4` launches, `spawn 00:10` is periodic, and `spawn 0.4 00:10` launches every ten seconds while active. `[+train]` activates on discovery and also responds to actual redstone edges. Speed/time option order may be swapped; negative velocity reverses the departure after placement. `[mmm]` centres, `[mmm` places the tail near the sign, and `mmm]` places the head near the sign. Subsecond intervals and occupied-track retries retain their configured interval. Plain `[train]` also responds when first discovered already powered.

Spawned consists wait for physical readiness before control/start. Every spawn position must be loaded, owned, on connected track and free of nearby minecarts. Failed spawns roll back new entities and report a throttled nearby/log diagnostic. `/train spawners` lists recorded results. The earlier preview's departure-on-line-three layout remains accepted for compatibility. Saved TC train syntax, mixed cart types and attachment templates are not implemented.

## Sidebar and languages / 侧栏与语言

While TCF mode is enabled, STF's driving sidebar shows train name, speed, destination, tags and state for all trains, including trains not yet claimed. The driver line is **BergerKiller**, as a tribute. Traction/brake notches and the SkyRail signal fields are omitted. The ordinary STF sidebar returns when TCF is absent.

Seven UTF-8 TCF UI languages ship, including **Nederlands**. TCF reads the same persisted player preference as STF in `languages.yml`. `/train language` and `/st language` update the same preference, immediately affecting TCF messages and the sidebar. Core STF strings without a Dutch translation fall back to English; TCF's own Dutch messages remain Dutch. Stable diagnostic codes may accompany translated messages.

In TCF mode, `/train drive`, `/st drive` and cab/hotbar entry only display train information; they do not acquire a signalling cab lease or display traction/brake controls. Driver-guide chatter, TIMS acknowledgement chatter and TR/MA recovery prompts are suppressed without clearing protection. Both `/train version` and `/st version` identify TCF mode and STF's physical-execution role.

Destination, tag, route and property administration do not require a gameplay lease. `/train destination <train>` queries the current destination; append a name to set it or `-` to clear it. `/train start <train>` acquires the gameplay lease automatically if fresh standstill and protection checks permit. The explicit claim command remains available.

## Control and recovery / 控制权与恢复

The separate STF-TC build owns entities, physical grouping/motion, region scheduling, chunk management and action execution. TCF owns gameplay decisions. Free registered carts are automatically adopted once physically ready; single vanilla carts are registered after entering the world. A pushed train keeps its momentum in the TCF sign/route execution loop, and a station can take action without a manual claim/start. Destination and switcher decisions do not impose continuous cruise. A temporary route-planning hold remembers the prior rolling speed and relaunches once a valid route is available. Default motion is free rolling. Physical pushes are accepted while resting or rolling; an opposing push reduces momentum before reversal. Station dwell, active launch/braking and routing/physical holds temporarily block pushes. Station and launch actions release their speed controller once the requested speed is reached, so the train coasts again.

Provider loss or callback failure stops the train. Missing/stale/separated carts, unavailable chunks and invalid physical movement targets still block motion. Railway TIMS/MA/TR/PT/cab workflows are absent from the TC execution path. Release requires fresh standstill and retains an opt-out until explicit claim/start or restart. Restart imports vehicle identities/metadata but resets operational state and movement intent; no old lease or movement command resumes. Standard STF retains its ordinary railway protection behaviour.

## Build and validation / 构建与验证

Use `build.ps1` with the two local server roots and JDK 25. The shared build also includes TCF in both core compatibility passes. Source tests cover graph direction/geometry, sign semantics, language resources and provider-loss/restart behavior. `build-probe.ps1` builds an **optional test-only** plugin for an isolated server; never include that probe in a production package.

The validation record is in `VALIDATION.md`. In-game passenger experience, camera motion and sidebar appearance require a real client and are not proven by a headless server startup.

## Credits / 致谢

TrainCarts by bergerkiller and its contributors is the local reference for sign concepts and gameplay semantics. STF supplies the Folia execution implementation. The existing TrainCarts MIT notice is preserved verbatim in `META-INF/NOTICE-TrainCarts.txt`; this is an independent project, not an official TC release or endorsement.

### Free rolling physics / 自由滚行

STF-TC.1 uses the local TC regular-rail defaults for ordinary carts: friction multiplier 0.997, powered horizontal acceleration +0.06 per tick above 0.01 horizontal speed, and unpowered braking by 0.5 (with TC slope correction), stopping below 0.03. At rest, open powered track does not invent a direction; one adjacent full opaque block launches away with 0.02, while blocks on both ends prevent a rest launch. Railed gravity uses TC coefficient 0.015625. Each cart supplies its own region-owned rail sample, with per-cart effects averaged for a rigid consist. No foreign-region blocks are read for follower physics. Prefetch requests do not clear momentum at chunk boundaries: only the actual train footprint gates chunk readiness, while live rail reads and distance limits still guard physical movement.

New trains default to a 0.4 blocks/tick ceiling, configurable by `settings.tc-default-max-speed` and per-train `maxspeed`/`speedlimit`. On first loading an older TC save, an inherited vehicle-profile default ceiling migrates to this TC default; custom ceilings are preserved. The new save format marks the migration complete. Standard STF is unchanged. Unsupported/custom TC rail types, detailed collision parity and passenger camera feel are not covered by this regular-rail implementation.
See [SIGN_COMPATIBILITY.md](SIGN_COMPATIBILITY.md) for the 0.1.6 native-source audit, examples and remaining boundaries.
