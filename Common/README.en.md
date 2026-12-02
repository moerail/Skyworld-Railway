# SkyRail Suite — Detailed English manual

**Licensing (2026-12-02): STF/STA — MIT; STCS/SAL/SkyPCC — AGPL-3.0-only.** [Scope / 许可范围](../LICENSES.md).

**[2026-12-01 · STCS 4.4.4 / STF 5.1.14]** Use `/stcs admin active true|false`; `enforce` remains a compatibility alias. `false` enters RECOVERING; stop before enabling a target channel. Persisted `ACTIVE` is unchanged.

**[FIXED · 2026-11-30 · STCS 4.4.3 / STF 5.1.13 / SAL 0.9.8]** Breaks and repairs require two consistent physical observations. Published graph versions count topology edits independently of scan attempts. STCS and onboard STF preserve unaffected MA dependencies during graph handoff without restoring consumed distance. Update standard STF and STCS together; retain STA 2.10.3. [Rules and acceptance](doc/SCOPED-GRAPH-UPDATES.en.md)

**[FIXED · STCS4.4.2 · 2026-11-29]** Scan loaded chunks only; unloaded boundaries and scan limits retain known connections with separate diagnostics, without revision churn. Graph edits preserve unrelated trains’ MA demand, reservations and direction after complete path checks. Real breaks and all protective conditions remain effective. [Details / 详细规则](doc/SCOPED-GRAPH-UPDATES.en.md)

**[FIXED / ADDED · 2026-11-29 · STA2.10.3 / STF5.1.10 / SAL0.9.7]** Normal holds brake along the configured curve and retain the previous target. Hard stops synchronize model speed and old motion targets; each member reports real zero velocity. Valid depot returns continue with silent MA renewal when resources permit; real reversals still require standstill. MA, EoA, TIMS, TR/PT and occupancy protection remain. [Details / 详细规则](doc/BRAKING-AND-HARD-STOP.en.md)

**[FIXED / ADDED · 2026-11-29 · STF5.1.9 / SAL0.9.6 / PCC2.7.2]** Capture vehicle frames before checking the clock, avoiding false future-frame holds during initial station reversal; reuse coherent body/intent observations. Interpolate the final edge endpoint to avoid empty fractional sampling. Reversal and unavailable-intent diagnostics expose specific conditions; genuine stop, TIMS, TR/PT and MA gates remain. [Details / 详细规则](doc/TURNBACK-OBSERVATION.en.md)

**[ADDED / FIXED · 2026-11-28 · SAL0.9.5 / STF5.1.8 / STA2.10.2 / PCC2.7.1]** Refit depot centres after restart; adjustment requires self-checks and fresh MA, with alternate fitting slots when needed. Prefer simple shortest routes; use STA-reported whole-tail point clearance for reversals. PCC adds read-only driving intentions, directed legs and reversal markers, hides stale data, and hides engineering track lines with the infrastructure layer. TR/PT, TIMS and occupancy protection remain. [Details / 详细规则](doc/DEPOT-RESTART-AND-INTENT.en.md)

**[FIXED · SAL0.9.4 · 2026-11-28]** Changed route demand no longer starves behind the old heartbeat throttle. Queue the latest validated path during asynchronous replies, then submit it before renewing again. One operation remains in flight; unchanged paths renew silently, rejected demand remains rate-limited. STCS/STA, graph/reset fences, occupancy and protection remain authoritative. [Details / 详细规则](doc/SAL-AUTHORITY-TRANSITION.en.md)

**[FIXED / ADDED · 2026-11-28 · STF 5.1.7 / SAL 0.9.3 / STCS 4.4.1 / STA 2.10.1]** Manual takeover clears stale automatic properties. Administrators can override orphan automatic state without an SAL task, after verified standstill and old-authority withdrawal; TIMS and TR/PT remain. SAL stop/resume/finish/override accept train names with prefix Tab completion and retain UUID compatibility; STCS train selectors also accept names. Device/group IDs are unchanged. Read-only /stcs automatic <train-name> and SAL path-end diagnostics help investigate short MA. [Details / 详细规则](doc/MANUAL-CONTROL-STATE.en.md)

**[FIXED · SAL 0.9.2 · 2026-11-28]** Displayed consent codes survive missing/stale/temporarily unknown-body polls within the original30s deadline; clicking still requires fresh complete standstill proof. Real movement, leaving the position, lease or protection changes cancel. Preserve the original nearby berth while valid. Errors and /sal info distinguish expiry/replacement/movement/lease and show remaining time without exposing codes. Includes0.9.1 receipt-race fixes. [Details / 详细规则](doc/SAL-HANDOVER-RECEIPT.en.md)

**[FIXED · SAL 0.9.1 · 2026-11-28]** Fix the receipt/driver snapshot race leaving confirmed /st release handovers IDLE. Confirmed consent awaits the original lease’s fresh explicit receipt; future or pre-consent receipts do not consume it. The30s operation deadline and1500ms receipt freshness remain. Driver absence is not consent; real protections remain. /sal info adds handover progress. [Details / 详细规则](doc/SAL-HANDOVER-RECEIPT.en.md)

**[ADDED / FIXED · 2026-11-28 · STA 2.10.0 / STCS 4.4.0 / SAL 0.9.0 / PCC 2.7.0]** STCS detects automatic reservation wait cycles. After a configurable continuous five-second batch stop, SAL releases old MA through STA and STCS admits one train at a time. Late arrivals wait for the next batch; the entire preceding body and reservations must clear. Bodies already in the zone, real faults and graph changes hold. PCC displays progress. Own historical point locks use guarded stop/withdrawal; foreign locks remain protected. [Details / 详细规则](doc/TRAFFIC-COMPETITION.en.md)

**[ADDED / FIXED · 2026-11-28 · STF 5.1.6 / SAL 0.8.2]** Retain transient TIMS Trip provenance after acknowledgement so CONFIRMED trains can complete automatic recovery from attributable TR. Independent Trips, PT and real faults remain held. A fresh manual desk and withdrawn old SAL permission allow retirement of that train’s stale job and depot prompts. Other trains remain independent. New read-only /sal info inspects registered signs within eight blocks, bindings, nearby trains and handover rejection reasons. [Details / 详细规则](doc/SAL-RECOVERY-DIAGNOSTICS.en.md)

**[ADDED / CHANGED · 2026-11-27 · STA 2.9.3 / STF 5.1.5 / SAL 0.8.1]** SHADOW/BYPASS manual trains may request depot handover. Driver consent followed by explicit `/st release` atomically enables ACTIVE (active) and SAL standby. Real TIMS faults, TR/PT, dispatcher holds and isolation are never cleared automatically. After restart, proven SAL ownership needs two seconds of fresh self-checks and withdrawn old permissions: parked trains resume standby; previously operating jobs request new permission and return to depot before standby. Old MA/reversals are not replayed. Legacy files need one inspected manual handover after upgrading. [Details / 详细规则](doc/SAL-ENFORCE-AND-RESTART.en.md)

**[ADDED / FIXED · SAL 0.8.0 / STF 5.1.4 · 2026-11-26]** Depot prompts retry and refresh expired consent with the STF stop threshold. Pickup and return share segmented intermediate-reversal routing through STCS release and STA reversal. Chunk-loading holds retain manual hotbar power selection while inhibiting actual traction. [Details](doc/SAL-MANEUVERS-AND-HANDOVER.en.md)

**[FIX · SAL 0.7.7 / STCS 4.3.6 · 2026-11-26]** Concurrent returns retain their selected path and berth; STCS handles temporary throat traffic by limiting/extending MA. Automatic point alignment cannot withdraw another train’s MA. Destination clearance, stored-train obstacles and real-fault checks remain. [Concurrent returns](doc/SAL-RETURN-TRAFFIC.en.md)

**[CHANGED · STF 5.1.3 · 2026-11-26]** Automatic driving replaces fixed P2/B4 with P4 departure, tapered traction near cruise, B6 service braking and B7 hold. Handle ceilings are configurable; MA, ATP, TIMS and vehicle limits remain effective. [Automatic cab handles](doc/AUTOMATIC-DRIVING-HANDLES.en.md)

**[FIX · SAL0.7.6 · 2026-11-26]** Return berth/obstacle/reselection holds renew the already accepted route lease, avoiding1500ms heartbeat starvation. A default2s recheck retains the target; transient body uncertainty is not labelled topology change. Persistent unknown geometry faults; true berth/space changes reselect only after stopping. Detailed reasons and explicit dispatch-history labels are added. [Return rechecks](doc/SAL-RETURN-RECHECK.en.md)

**[ADDED / FIXED · 2026-11-26 · SAL0.7.6 / PCC2.6.4]** Rail coordinates and heading now come from one STF telemetry frame. Uncertainty brakes immediately with a default2s recheck; bounded endpoint tolerance0.75blocks and projection tolerance1.5blocks are configurable. Independent wrong-branch confirmation recovers earlier. No new/extended MA is granted. Original failures persist in /sal status and are visible in PCC event text. [Localisation policy](doc/SAL-LOCALISATION-TOLERANCE.en.md)

**[ADDED / FIXED · 2026-11-26]** STA2.9.2 / STF5.1.2 / SAL0.7.6: admin /sal override <train name or UUID> brakes, confirms MA withdrawal, releases SAL and reserves manual control; use /st drive after completion. Body occupancy, TIMS and TR/PT remain, with no movement authority granted. Slope localisation uses STF-observed railXYZ through existing STA telemetry instead of flooring entity coordinates. [Override/slope contract](doc/SAL-OVERRIDE-AND-SLOPES.en.md)

**[ADDED · SAL0.7.6 · 2026-11-26]** Pending/expired calls explain each vehicle’s eligibility, forward/reverse path attempts, pickup estimate cap, other trains with stale/unknown/off-graph bodies, obstructed edges and stale computation/graph results. Existing safety gates remain; another train’s TIMS hold alone does not globally block routing. Reports are bounded, not exhaustive network analysis. Existing PCC displays the reason field without an API change.

**[CHANGED · SAL0.7.6 / PCC2.6.4 · 2026-11-26]** Ordered visits select the shortest legal directed track path; longer alternatives no longer cause ambiguity rejection. Explicit devices/edges constrain the choice. Direction, graph faults, closure and MA checks remain. PCC follows actual rail geometry, including confirmed prefixes of unfinished drafts; only unconfirmed connections are estimated. [Path policy](doc/SAL-ROUTE-PATHS.en.md)

**[ADDED / CHANGED · 2026-11-26]** PCC2.6.4 / SAL0.7.6 / STA2.9.2: validation identifies the first failing directed visit pair by index, device label and ID. Both list endpoints are marked; click the diagnostic to jump there. Fix it and validate again rather than guessing later arrival directions. Reorder with the right-hand ≡ grip using mouse/touch; release submits once, cancellation submits nothing. Focus the grip and use arrow keys for keyboard sorting. Visit UUID, dwell and reversal stay attached. Reordering is staged; Save→Validate→Publish remains explicit.

**[FIX · PCC2.6.4 · 2026-11-26]** Polling preserves unchanged SAL click targets and route-list buttons. The narrow-screen editor stays visible without a selected train. SAL clicks bypass map drag capture; previews do not intercept stop selection. Temporary catalog failure preserves staged work and typed input while stale data disables writes. Actual cross-editor conflicts still require manual resolution. After replacing PCC, refresh with Ctrl+F5.

## **[BREAKING CHANGE · 2026-11-26] Public stops and shared dispatch**

STA2.9.2 / STF5.1.4 / STCS4.3.6 / SAL0.8.0 / PCC2.6.4.

station line4 is now a unique stop name; placing a sign never appends a route. awake line3 is operating route and line4 is departure stop. Legacy awake signs are disabled until rewritten; legacy stations migrate to unique names: inspect /sal station list first. Depot signs and existing vehicle homes are retained.

New routes default to GLOBAL with optional preferred groups. RESTRICTED requires at least one permitted group. Legacy routes retain restricted supply. PCC exposes public stops, supply mode, preference seconds, pickup cap and queued/recent decisions.

Historical instructions about station ownership, mandatory depot binding or depot/route awake syntax are superseded by this section. [§8](#section-8). [Shared-dispatch contract](doc/SAL-SHARED-DISPATCH.en.md) · [Chinese production test guide](../SkyATO-Lite/TEST.zh.md)


**[FIX · 2026-11-25]** STF5.1.2 / SAL0.7.6: default manual FS/MA request waits for forward/reverse selection, not neutral driver acquisition. A stopped train overlapping a depot marker receives a random six-digit handover code after3seconds. `/sal handover` requests one immediately while stopped over the marker; `/sal handover <code>` confirms, then `/st release` commits. Automatic return still uses centre alignment.


**[BREAKING · 2026-11-25]** Depot stops now align the consist middle. Clamp the planned centre inside its own berth; reject an oversized train and consider another berth. Neighbouring markers split along-track space with a net gap. Single-ended roads fill deep first; double-ended roads consider both legal approaches. Body obstructions exclude blocked departures and arrivals. PCC displays capacity, access type, boundaries and target offset. Manually reposition old front-aligned trains; station semantics stay unchanged.

STA2.9.2 / STF5.1.4 / STCS4.3.6 / SAL0.8.0 / PCC2.6.4. [中文契约](doc/SAL-CENTRE-STABLING.md) · [English contract](doc/SAL-CENTRE-STABLING.en.md)


## **[2026-11-24] Added / fixed: PCC 2.4.1 map display**

~~Browser-native focus outlines around selected track or devices.~~ Selection now follows the actual track polyline or a small device ring with screen-sized strokes. Map zoom cannot inflate the outline; mouse selection and keyboard focus retain visible feedback.

Beside the A− / A+ text controls, **H− / H+** adjusts highlight size (50%–250%). Click its percentage to reset to100%; use the colour swatch to change colour. Size and colour are stored in this browser; controls still work if storage is unavailable.

Infrastructure devices has **Balise, END, ORIGIN and Switch** children. The parent selects or clears all; children can be toggled independently, with an indeterminate parent for a partial selection. Markers, labels and switch-direction arrows are filtered together. Base track and SAL layers remain independent.

These are display settings only: they do not edit RailGraph, devices, routes, MA or occupancy. Use Ctrl+F5 when updating an old browser page.


## **[ADDED / CHANGED · 2026-11-24] Unified PCC map and route editing**

~~One RailGraph canvas has independent infrastructure, SAL, operating-route and live layers. Enter the route editor with the existing switch-control token; select a route and Edit selected route, or select at least one registered depot and create a draft.~~

~~Register depot first. Pick balises, points, directed graph edges and matching station signs; reorder visits and set dwell/reversal without rewriting signs. Save, validate and publish separately. Existing jobs retain their own published version.~~

Concurrent in-game/PCC editing freezes both parties and rejects saving, validation, publication and deletion, including after restart. An administrator must discard or adopt a proposal, then save/publish explicitly. Finish game editing with `/sal route close <line>`; successful publish closes its game session.

`/sal route create Line1 maintown` · `/sal route depot Line1 maintown,otherdepot` · `/sal route resolve Line1 DISCARD`

[Unified PCC map and route editing](doc/PCC-ROUTE-EDITING.en.md)


[中文详细手册](README.zh.md) · [Detailed English manual](README.en.md) · [Manuel détaillé français](README.fr.md) · [Uitgebreide Nederlandse handleiding](README.nl.md) · [日本語詳細マニュアル](README.ja.md) · [Подробное руководство на русском](README.ru.md) · [文語體鐵道運轉詳細規程](README.ja.classical.md)

Distribution dated 2026-11-24, consolidated from the previous detailed Manuel and the final implementation of this development round. Unchanged driving, vehicle, infrastructure and sound explanations are retained. Bold labels identify additions, changes, removals and query changes; strikethrough preserves superseded instructions. The previous manual is historical only.

## Read these breaking changes first

- The legacy STF automatic station/cruise/start/stop/spawn/destroy/property execution chain and sign poller are removed, with no compatibility switch to reactivate them. Existing signs and files remain but no longer execute automation.
- ~~`/st property demo mode auto` / `mode automatic`~~ is removed. SAL owns automatic operation; STF retains manual driving, vehicle actuation and infrastructure equipment.
- ~~Running `/st release` alone consents to automatic takeover~~: the driver must first confirm SAL handover at a berth, then explicitly release the same driving lease.
- ~~Shadow MA by default; no ATP intervention~~: new driving sessions request FS by default with executable protection; SAL uses the same MA/ATP protection. Brakes remain held until a valid authority is granted. Explicit shadow testing remains available.
- ~~`scan.only-loaded-chunks: false` loads chunks while building the graph~~: topology maintenance now scans loaded areas only and migrates that value to true. Unloading proves neither disconnection nor clearance.
- Replace the five plugins as one compatible set. Preserve worlds, consists, RailGraph, SAL state, confirmed destruction receipts and every occupancy ledger. Roll back binaries and data together from the same backup.

**[ADDED · 2026-11-21]** This release delivers SAL preset routes and depot movements, bidirectional manual/automatic handover, incremental RailGraph maintenance, executable MA/ATP presentation, an independent PCC operating map and themed commands. SAL uses a blue `[SkyATO-Lite]` prefix; STF is grey and STCS yellow. Legacy default prefixes migrate; custom prefixes remain. Version output includes SAL and no longer claims ATP is inactive.

| File / component | Version | Responsibility |
| --- | --- | --- |
| SkyworldTrainAPI / STA | **2.10.4** | Typed contracts, telemetry and driving/dispatch services; not a server core |
| SkyTrainFolia / STF | **5.1.17** | Consists, entity physics, chunk tickets, manual driving, TIMS, ATP and actuation |
| STCS | **4.4.6** | Infrastructure, RailGraph, localisation, occupancy, reservations, MA and route/point arbitration |
| SkyATO-Lite / SAL | **0.9.9** | Operating plans, calls, dwell, passenger titles, depot return and handover; no direct entity manipulation |
| SkyPCC / PCC | **2.7.3** | Infrastructure/operating web maps, depot lists and controlled dispatch actions |

## Contents

1. [Purpose, components and final deliverables](#section-1)
2. [Installation, migration and rollback](#section-2)
3. [Permissions and languages](#section-3)
4. [Your first manually driven train](#section-4)
5. [Command reference](#section-5)
6. [Vehicle profiles and properties](#section-6)
7. [Building lines and turnouts](#section-7)
8. [SAL routes, signs and driving-control transfer](#section-8)
9. [Executable MA, default FS and ATP](#section-9)
10. [SkyPCC infrastructure and operating maps](#section-10)
11. [Sounds and HMI](#section-11)
12. [STA contracts and HTTP endpoints](#section-12)
13. [Persistence and troubleshooting](#section-13)
14. [Acceptance checklist and limits](#section-14)
15. [Development, source and distribution](#section-15)

<a id="section-1"></a>

## 1. Purpose, components and final deliverables

**[CHANGED · 2026-11-21]** A SAL operating route is an ordered service/stop plan. A STCS infrastructure line provides attribution and mileage. They are different concepts. SAL consumes RailGraph; STCS arbitrates routes and authority, using STA/STF for physical execution. Executable game ATP is not a certified ETCS product.

| File / component | Version | Responsibility |
| --- | --- | --- |
| SkyworldTrainAPI / STA | **2.10.4** | Typed contracts, telemetry and driving/dispatch services; not a server core |
| SkyTrainFolia / STF | **5.1.17** | Consists, entity physics, chunk tickets, manual driving, TIMS, ATP and actuation |
| STCS | **4.4.6** | Infrastructure, RailGraph, localisation, occupancy, reservations, MA and route/point arbitration |
| SkyATO-Lite / SAL | **0.9.9** | Operating plans, calls, dwell, passenger titles, depot return and handover; no direct entity manipulation |
| SkyPCC / PCC | **2.7.3** | Infrastructure/operating web maps, depot lists and controlled dispatch actions |

**[ADDED · 2026-11-21]** This release delivers SAL preset routes and depot movements, bidirectional manual/automatic handover, incremental RailGraph maintenance, executable MA/ATP presentation, an independent PCC operating map and themed commands. SAL uses a blue `[SkyATO-Lite]` prefix; STF is grey and STCS yellow. Legacy default prefixes migrate; custom prefixes remain. Version output includes SAL and no longer claims ATP is inactive.

~~**[CHANGED · 2026-11-21]** Directional preferences from `<line>:up|down`, whole single-track-section reservations, general routing with multiple intermediate reversals, and the Python computation daemon remain design proposals. Existing depot routing can evaluate both departure directions at standstill; it does not promise arbitrary multi-reversal shunting.~~

**[UPDATED · SAL 0.8.0]** Bounded pickup/return routing with up to4 reversals is implemented. Up/down preferences, whole single-track reservations, unbounded general shunting and a Python planning daemon remain proposals; arbitrary layouts are not guaranteed solvable. [Details](doc/SAL-MANEUVERS-AND-HANDOVER.en.md)

[TRAFFIC-PLANNING-DAEMON-DESIGN](doc/TRAFFIC-PLANNING-DAEMON-DESIGN.md)

<a id="section-2"></a>

## 2. Installation, migration and rollback

**[CHANGED · 2026-11-21]** Requirements: Java25 and the adapted Shiroha/Folia26.2 or26.3. PCC needs a normal browser, not a client mod or TrainCarts/BKCommonLib. This does not guarantee every Folia fork/version.

1. Extract the complete ZIP. Back up worlds and plugins, stop the server, then copy the five JARs from the distribution plugins/ into the server plugins/. Remove older copies of the same modules; do not install the documentation folder as a plugin.
2. Start to generate defaults and verify all five plugins enable. Stop, merge configuration, and restart fully. Do not hot-unload the suite. Not every missing setting is automatically written into older files.
3. Check `/st version en`, `/stcs status` and `/sal help`. Open http://127.0.0.1:8765/ on the server machine and hard-refresh after web updates. Remote publishing needs administrator-managed proxy/authentication.
~~4. `/st reload` also reloads train data: stop every train first. STCS/PCC configuration requires a restart. Persisted SAL jobs restart as RECOVERY_REQUIRED; inspect them and resume by returning to the depot, not by blindly continuing.~~ **[2026-11-27]** See the conditional RESTART_CHECK policy above.
5. Never clear ledgers as an upgrade step. SHA256 lists identify files, not compatibility of arbitrary world/data combinations. Source is archived under Source; linked contracts and images are included.

```text
SkyworldTrainAPI-2.9.2.jar
SkyTrainFolia-5.1.4.jar
STCS-4.3.6.jar
SkyATO-Lite-0.8.0.jar
SkyPCC-2.6.4.jar
```

[SHA256](../Latest/SHA256.json) · [Component licenses](../LICENSES.md) · [ASSET-LICENSE](ASSET-LICENSE.md)

<a id="section-3"></a>

## 3. Permissions and languages

**[ADDED · 2026-11-21]** Release without prior confirmation, leaving, disconnecting, movement, another driver, leaving the berth or expiration cannot complete handover. Manual state persists. Drivers need skyatolite.driver and skytrain.use; route/home administration needs skyatolite.admin.

| Permission | Default | Purpose |
| --- | --- | --- |
| `skytrain.use` | Everyone | Basic queries, personal language/units and normal driving commands |
| `skytrain.admin` | OP | Consists, properties, templates, remote control, turnout management, save/reload |
| `stcs.use` | Everyone | Nearby infrastructure and graph status |
| `stcs.ma` | Everyone | Driver MA demand/release; valid driving control and an allowed mode are also required |
| `stcs.admin` | OP | Infrastructure registration, rebuild/export, occupancy/MA diagnostics, protection modes and turnout management |

Permission is not a driving-control lease. `stcs.ma` does not allow one player to request authority for another driver. Protection-mode administration requires the administrator to be seated in the target train. Location-dependent commands are not all usable from the console.

PCC write access uses a separate token plus loopback and same-origin checks; it does not inherit Minecraft OP permissions. Do not distribute the control token to ordinary passengers.

```text
/st lang en
/st lang zh
/st lang fr
/st lang jp
/st help 2 en
/stcs help 1 fr
/sta version ja
/skypcc help
```

Both `ja` and `jp` select Japanese. All four roots provide `help` and `version`. HMI/protection/MA text follows the player's STF language preference. Some older administrative diagnostics remain in fixed Chinese or English. **Dutch documentation does not add a Dutch in-game language.**

PCC stores its language selection separately in the browser.

<a id="section-4"></a>

## 4. Your first manually driven train

**[CHANGED · 2026-11-21]** Default FS request does not mean FS has already been granted. Manual driving explicitly acquires a driving lease; SAL also needs executable authority. SB, recovery or unavailable authority keeps brakes held.

Place several minecarts on a straight, loaded test track with no other trains nearby. Use a small scan radius to avoid including a cart on an adjacent track.

As administrator:

```text
/st scan 6
/st create demo 6
/st info demo
/st property demo trainnumber T001
/st property demo mode manual
```

Board a cart, then:

```text
/st lang en
/st drive
/st forward
/p1
/n
/b3
/b7
```

- `P1..P4`: power notches; `B1..B7`: service-brake notches; `EB`: emergency brake.
- `/n` is neutral on the master controller; `/st neutral` is neutral on the reverser.
- Reversing is subject to a low-speed/standstill check. It is not a substitute for braking.
- Claim control with `/st drive` after every boarding. Other driving commands do not claim it implicitly.
- Leaving, disconnecting, dying, changing trains or losing the driving-seat entity revokes the driver's control, removes traction and applies EB. Control is not handed to another passenger automatically.
- `/st release` explicitly releases control and holds the brakes. Automatic handover requires prior SAL consent at a depot berth.

### Hotbar Control

Select **slot 5** before enabling `/st hotbar`. Enabling it does not input N or release an existing brake application. Subsequent slot changes select notches:

| Slot | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Notch | B7 | B5 | B3 | B1 | N | P1 | P2 | P3 | P4 |

Disabling with `/st hotbar` does not require slot 5. `/st cab` opens the graphical cab. Both require driving control first.

<a id="section-5"></a>

## 5. Command reference

`<...>` is required and `[...]` optional. These are the recommended forms, not every legacy alias.

### Driver and Query Commands

| Command | Purpose |
| --- | --- |
| `/st help [page] [language]`, `/st version [language]` | Help and installed versions |
| `/st list`, `/st info [train]` | Trains, state and automatic-sign blocking reasons |
| `/st scan [radius]` | Find nearby minecarts |
| `/st drive`, `/st release` | Claim/release driving control |
| `/st cab`, `/st hotbar` | Cab/hotbar interface |
| `/st forward`, `/st neutral`, `/st backward` | Reverser |
| `/st p1` through `/st p4`, `/st n`, `/st b1` through `/st b7`, `/st eb` | Master controller; root shortcuts such as `/p1`, `/n`, `/b7` also exist |
| `/st horn`, `/st bell` | Horn/bell |
| `/st lang zh\|en\|fr\|jp\|ru` | Player language |
| `/st speedunit kph\|mph\|block/tick` | Display units, alias `/st unit`; does not change numeric management-command units |
| `/st balise [info]`, `/st origin [info]`, `/st end [info]` | Nearby infrastructure |
| `/st mileage [train]` | Mileage; naming a specific train requires admin permission |

### STF Administration

| Command | Purpose |
| --- | --- |
| `/st connect [radius]` | Couple nearby carts |
| `/st create <name> [radius]` | Create a consist |
| `/st append <train> [radius]` | Add members; use fixed consists for initial train-control tests |
| `/st unlink` | Unbind the nearest cart |
| `/st remove <train>` | Remove the train definition, not a shortcut for clearing STCS blockers |
| `/st start <train> [speed]`, `/st stop <train>` | Legacy target-speed control/stop, not MA approval |
| `/st reverse <train>` | Reverse, subject to standstill checks |
| `/st speed <train> <speed>`, `/st maxspeed <train> <speed>` | Target/cap in blocks per tick |
| `/st spacing <train> <spacing>` | Member spacing, subject to global tight-spacing settings |
| `/st property <train> <key> [value]` | Read without a value; write with a value |
| `/st tag <train> add\|remove\|list [tag]` | Tags |
| `/st owner <train> add\|remove\|list [player]` | Owner metadata |
| `/st route <train> set\|add\|clear\|list [destination...]` | Destination list, not complete automatic route setting |
| `/st savedtrain list` | List templates |
| `/st savedtrain save <train> <template>` | Save a template |
| `/st savedtrain spawn <template> [train]` | Spawn near the player |
| `/st switch list`, `/st switch scan [radius]` | Registered turnouts/loaded-area scan; default 32, maximum 128 blocks |
| `/st switch info`, `/st switch set straight\|diverging` | Query/request a state for the nearest turnout within 8 blocks |
| `/st switch remove`, `/st switch cleanup` | Remove nearest definition/clean invalid registrations; remove leaves world blocks intact |
| `/st balise list`, `/st origin list`, `/st end list` | Infrastructure lists |
| `/st clearkm <line>` | Clear mileage calibration, not occupancy |
| `/st admin release\|p1..p4\|b1..b7\|n\|eb <train>` | Explicit remote administration |
| `/st syncstatus` | Display-synchronisation diagnostics |
| `/st save`, `/st reload` | Save/reload; stop all trains before reload |

Property syntax also accepts `property <train> get <key>` and `property <train> set <key> <value>`. Examples use the shorter form.

### STCS

| Command | Permission / meaning |
| --- | --- |
| `/stcs help [page] [language]`, `/stcs version [language]` | Help/version |
| `/stcs inspect` | `stcs.use`; marker within 3 blocks |
| `/stcs status` | `stcs.use`; graph nodes/edges/revision, not the train's ATP mode |
| `/stcs ma fs` | **[CHANGED]** Default FS request does not mean FS has already been granted. Manual driving explicitly acquires a driving lease; SAL also needs executable authority. SB, recovery or unavailable authority keeps brakes held. |
| `/stcs ma sh` | Request bounded SH permission after stopping |
| `/stcs ma sr` | Request SR after stopping; dispatcher approval is required |
| `/stcs ma ack` | At standstill, acknowledge TR and enter PT |
| `/stcs ma release` | `stcs.ma` and current driver; release forward reservations, not body occupancy |
| `/stcs ma status` | `stcs.admin`; authority/blocker diagnostics |
| `/stcs admin status` | `stcs.admin`; protection state of the train being ridden |
| `/stcs admin isolate true\|false` | Train-control isolation |
| `/stcs admin bypass true\|false` | Supervision bypass |
| `/stcs admin shadow true\|false` | Shadow testing |
| `/stcs admin active true\|false` | Explicit experimental active channel; `false` returns to RECOVERING |
| `/stcs sr <train-name> <target-device-uuid>` | `stcs.admin`; approve pending SR to a reachable infrastructure node |
| `/stcs occupancy [train-name\|uuid]` | `stcs.admin`; retained occupancy/member observations |
| `/stcs rebuild` | **[CHANGED]** STCS owns the physical graph. Equipment/track edits trigger local updates; point setting alone is not topology. rebuild prioritises loaded sources near the administrator, then other loaded sources, stopping at unloaded boundaries. |
| `/stcs export` | `stcs.admin`; export current graph, not a rescan |
| `/stcs switch info` | `stcs.use`; nearest turnout within 8 blocks |
| `/stcs switch change` | `stcs.admin`; change nearby turnout |

~~The player command is **`demand`, not `request`**. Internal events may still be named `MA_REQUESTED`. `/sta` and `/skypcc` primarily expose help/version, not a second set of driving controls.~~

**[CHANGED · 2026-11-21]** `/stcs ma fs` · `/stcs ma demand` (alias)

**[QUERY · 2026-11-21]** `/sal help` · `/sal status` · `/sal route list Line1` · `/sal train home`

Release without prior confirmation, leaving, disconnecting, movement, another driver, leaving the berth or expiration cannot complete handover. Manual state persists. Drivers need skyatolite.driver and skytrain.use; route/home administration needs skyatolite.admin.

<a id="section-6"></a>

## 6. Vehicle profiles and properties

### Server-wide Profile

In `plugins/SkyTrainFolia/config.yml`:

```yaml
settings:
  default-vehicle-profile: minecraft-comfort
  server-speed-limit-kmh: 420.0
```

Files live in `plugins/SkyTrainFolia/vehicles/<id>.yml`:

| ID | Reference |
| --- | --- |
| `crh380b` | CRH380B |
| `cr400bf` | CR400BF |
| `keikyu-n1000` | Keikyu New 1000 series |
| `minecraft-comfort` | Fictional game-oriented profile |

Real-world profiles are tuning approximations, not certified performance data. The current selection is **server-wide**; there is no per-train `/st property <train> profile ...` command.

A profile represents a complete reference train. Minecraft cart count does not automatically scale its reference mass/performance. Actual consist length still matters for occupancy, station stopping and the capacity needed beyond a junction.

| Profile field | Effect |
| --- | --- |
| `physics-mode` | Physics model; bundled profiles use `force` |
| `mass-tonnes` | Complete reference-train mass |
| `max-speed-kmh` | Vehicle cap, not a guarantee that traction can reach it |
| `traction.acceleration-mps2.p1` through `p4` | Low-speed gross traction acceleration before resistance |
| `traction.base-speed-kmh` | Base speed of the traction curve |
| `traction.field-weakening-speed-kmh`, `minimum-ratio` | High-speed traction reduction/minimum ratio |
| `brake.deceleration-mps2.b1` through `b7` | Gross service-brake deceleration |
| `brake.emergency-mps2` | Emergency-brake contribution |
| `resistance.rolling-mps2` | Rolling resistance |
| `resistance.air-mps2-at-100-kmh` | Air-resistance reference at 100 km/h, scaling with speed squared |
| `resistance.grade-mps2` | Gradient acceleration factor |
| `control.direction-change-speed-kmh` | Low-speed threshold for reversing |
| `automatic.*` | **[CHANGED]** Consists, entity physics, chunk tickets, manual driving, TIMS, ATP and actuation / V_target |


Old scattered keys such as `drive-power-acceleration-p1` are not the current profile-editing interface. Back up before editing and stop all trains before reloading, or edit while stopped and restart.

### Why a Train May Still Be Limited to 130 km/h

The vehicle cap, server cap and persisted per-train `maxspeed` can all limit speed. Changing the default profile does not erase an existing train cap.

At the nominal 1 block = 1 metre and 20 TPS scale, `km/h = blocks/tick × 72`:

```text
/st property demo maxspeed
/st maxspeed demo 5
```

Here `5` means 360 km/h, not 5 km/h or the string `5kmh`. Lower vehicle/server caps still apply, and traction/resistance balance may prevent reaching the cap. Personal display units do not change command parsing.

### Train Identity and Service Number

```text
/st property demo name test01
/st property test01 displayname Test Train
/st property test01 trainnumber G001
/st property test01 trainnumber
/st property test01 trainnumber clear
/sal release
/st property test01 pushable true
```

- `name` identifies the managed train in commands. Use the new name after renaming.
- `trainnumber` is a separate service/run number. Leading zeros are preserved; maximum 32 characters; no control characters or `|`; uniqueness is not enforced. `clear` or `-` removes it.
- `displayname` is presentation metadata, not the internal UUID.
- Other properties include `destination`, `collision`, `playersenter`, `playersexit`, `pickupitems`, `invincible`, `allowplayertake`, `requirepoweredcart`, `sound`, `keepchunksloaded`, `gravity`, `friction`, `waitticks`, `speed`, `maxspeed`, `spacing`.
- `pushable=true` is not sufficient on its own: driver ownership, an unreleased manual takeover or running state can still block pushing. Inspect `/st info`.
- Owner/tag/route metadata does not imply complete routing, dispatching or owner-based access isolation.

<a id="section-7"></a>

## 7. Building lines and turnouts

**[CHANGED · 2026-11-21]** STCS owns the physical graph. Equipment/track edits trigger local updates; point setting alone is not topology. rebuild prioritises loaded sources near the administrator, then other loaded sources, stopping at unloaded boundaries.

### Physical Topology vs Line Attribution

RailGraph stores nodes, ports, legal transitions, directed edges and geometry. Line names/mileage are annotations, not information that may spread arbitrarily through every connected turnout.

- Use unique line names, such as `test_up` and `test_down`, consistently on the relevant balises.
- Origin/End delimit line attribution; they need not be physical track ends. Track beyond them should retain its physical connection.
- An unlabelled siding balise marks the siding without propagating the main-line identity indefinitely.
- If several paths connect the same line-labelled anchors, add a labelled balise on the intended main-line branch. Current turnout position is not permanent line attribution.
- Unknown mileage remains unknown; proximity to another marker is not enough to invent it.

### Four-line STCS Signs

Place signs where association with the intended rail is unambiguous, especially near parallel tracks.

Origin:

```text
[STCS]
origin
test_up
right
```

Main-line balise:

```text
[STCS]
balise
test_up
0010
```

End:

```text
[STCS]
end
test_up
right
```

Siding balise, with line 3 blank:

```text
[STCS]
balise

5010
```

Origin line 4 points into the line: mileage starts at zero towards that side. End line 4 points towards the side from which it receives mileage; it explicitly ends this line's attribution, not the physical track. Both use `left`/`right`, never a name. Relative directions are interpreted against the sign face, not the left/right of the PCC screen. `signal` can be registered as a node, but does not imply implemented signal-based ATP.

### STF Turnout Signs

STCS imports registered STF turnouts, not every curved rail. Registration recognises `[stf]`, `[+stf]`, `[SkyTrain]`, `[+SkyTrain]` case-insensitively. Redstone activation and infrastructure existence are separate: adding `+` is not a general missing-edge fix.

Example using an existing front-mounted layout:

```text
[SkyTrain]
switch
fl
S01
```

Line 4 names the turnout; the UUID remains its identity. **STF `switch` is not TC `switcher`.**

Wall signs support the existing side/below-track layouts. The `fl/fr` front layout expects the pivot rail two blocks above the sign's backing block. A ceiling-hanging sign supports sign → support block above → pivot rail above that, aligned to a cardinal direction rather than diagonally. Use normal switchable rail for the pivot. A bound lever follows turnout changes and notifies neighbouring redstone blocks; validate complex circuits in-game.

After construction:

```text
/st switch scan 32
/st switch list
/stcs inspect
/stcs rebuild
/stcs status
/stcs export
```

Rebuild starts from registered infrastructure; it is not an unlimited world scan. Confirm registration after WorldEdit. By default only loaded chunks are scanned, retaining existing topology where scanning is incomplete. Previously unobserved track cannot be reconstructed from nothing.

```yaml
scan:
  max-distance-meters: 256.0
  blocks-per-meter: 1.0
  marker-rail-search-radius: 3.0
  only-loaded-chunks: true
graph:
  file: railgraph.json
  pretty-print: true
```

This scan distance is not the MA look-ahead distance. Long sections need appropriate anchors or a larger scan bound. Keep STF/STCS distance scales consistent, normally 1 block per metre.

<a id="section-8"></a>

## 8. SAL — Public stops and shared dispatch

**[BREAKING CHANGE · 2026-11-26]** station line4 is now a unique stop name; placing a sign never appends a route. awake line3 is operating route and line4 is departure stop. Legacy awake signs are disabled until rewritten; legacy stations migrate to unique names: inspect /sal station list first. Depot signs and existing vehicle homes are retained.

New routes default to GLOBAL with optional preferred groups. RESTRICTED requires at least one permitted group. Legacy routes retain restricted supply. PCC exposes public stops, supply mode, preference seconds, pickup cap and queued/recent decisions.

Register public station/depot signs, authenticate with the existing PCC control token, pick devices and direction/visit order, then Save→Validate→Publish. GLOBAL may omit preferred groups; RESTRICTED requires them. Concurrent game/PCC editing still freezes both sides until manual resolution.

| Sign | 1 | 2 | 3 | 4 |
| --- | --- | --- | --- | --- |
| Depot | [SAL] | depot | maintown | L5-1 |
| Public stop | [SAL] | station | 15 | MainStart |
| Call | [SAL] | awake | MainTour | MainStart |
| Title | [SAL] | message | Welcome | 5 |
| Cruise | [SAL] | property | v_target | 40kmh |

`[SkyATOL]` = `[SAL]`.

Removed old syntax: ~~station: 15 / Line1 (route ownership)~~; ~~awake: maintown / Line1~~; ~~/sal awake maintown Line1~~.

Any published circular stop can be the departure: calling B rotates A→B→C→A into B→C→A→B, then depot return. Repeated visits require name@visitUUID copied from PCC; the final duplicate first stop is a closure alias. Running tasks retain their published snapshot.

```text
/sal station list
/sal route create MainTour
/sal route direction MainTour east
/sal route bind MainTour <deviceUUID>
/sal route choose 1
/sal route list MainTour
/sal route remove MainTour 3
/sal route supply MainTour global 30 120
/sal route depot MainTour maintown
/sal route depot MainTour none
/sal route preview MainTour
/sal route validate MainTour
/sal route publish MainTour
/sal route close MainTour
/sal route resolve MainTour DISCARD
/sal route retire MainTour
/sal route delete MainTour
/sal train home maintown
/sal awake MainTour MainStart
/sal status
/sal stop <train-name>
/sal resume <train-name>
/sal finish <train-name>
```

After a default500ms batch window, reuse a matching published-version/entry pickup, otherwise maximum-cardinality minimum-cost matching assigns SAL parked vehicles. Legal paths, body obstacles, fresh complete observations, ownership and existing tasks are hard filters. Cost is approximate pickup seconds plus nonpreferred penalty (default30s) and optional stock penalty; pickup cap120s. Age influences priority; requests expire after120s with reasons.

A dedicated JVM worker computes immutable snapshots only. SAL rechecks graph/publication versions, request lifetime, body position/direction/members, home and ownership before committing. STCS alone grants MA and routes, STA carries intentions, STF actuates entities. No external Python daemon is delivered.

Existing SAL parked stock needs no new consent. A stopped manual train overlapping depot gets a six-digit code after3s, or request it immediately with /sal handover. Confirm /sal handover <code>, then the driver executes /st release. Release alone is not consent. /sal release releases returned standby stock, then /st drive takes manual control.

~~Restart cancels uncommitted requests; existing tasks remain RECOVERY_REQUIRED. Storage, localisation or MA failures cannot be overridden by a low dispatch cost. GLOBAL return considers any suitable group; RESTRICTED stays within permitted groups. Centre parking and whole-body space checks remain. ETA omits full congestion/acceleration modelling; no proactive redistribution or arbitrary multi-reversal is included.~~ **[2026-11-27]** See the conditional RESTART_CHECK policy above.

[Shared-dispatch contract](doc/SAL-SHARED-DISPATCH.en.md) · [Chinese production test guide](../SkyATO-Lite/TEST.zh.md)

<a id="section-9"></a>

## 9. Executable MA, default FS and ATP

**[CHANGED · 2026-11-21]** Default FS request does not mean FS has already been granted. Manual driving explicitly acquires a driving lease; SAL also needs executable authority. SB, recovery or unavailable authority keeps brakes held.

FS supervises speed/EoA against the granted curve. SH/SR default to40km/h, subject to any lower curve. After a TR stop: ack→PT, release→SB, inspect and request again. TIMS holds first require genuine integrity restoration and acknowledgment.

After the initial path submission, silent renewal keeps the route lease while STCS extends MA. Do not submit a new visible request every half-second. Changed path/version, lost control or expired lease needs a new valid request; a late heartbeat cannot revive it.

Explicit shadow testing remains simulationOnly=true/executable=false and cannot stand in for executable authority. BYPASS, ISOLATED and RECOVERING retain their separate interlocks.

MA release keeps body occupancy and releases only eligible forward reservations. Unloading, timeout and disconnection do not prove clearance. Explicit train removal needs complete STF destruction receipts and virtual-driver cleanup before scoped evidence release; other trains remain protected.

```text
/stcs ma fs
/stcs ma status
/stcs ma ack
/stcs ma release
```

### Configuration and local graph updates

STCS owns the physical graph. Equipment/track edits trigger local updates; point setting alone is not topology. rebuild prioritises loaded sources near the administrator, then other loaded sources, stopping at unloaded boundaries.

Previously confirmed unloaded connections remain available for static planning. Never-observed directions remain unknown; an observed broken rail stays broken after unloading. Occupancy, physical point confirmation and authority are checked separately.

Loaded-track review defaults to60seconds, configurable1–86400; batch size1–64sources. Healthy review does not increment structural revision. SAL rechecks only changed dependencies; executable MA still has global graph-version fencing.

```yaml
graph:
  review-interval-seconds: 60
  sources-per-tick: 4
ma:
  enabled: true
  look-ahead-meters: 600.0
  lock-distance-meters: 150.0
  max-authority-distance-meters: 300.0
  check-exit-capacity: true
```

`look-ahead` ≠ `lock-distance` ≠ `max-authority-distance`

`FS lock = max(lock-distance, v²/(2a) + v×lead + buffer)`

`a = 1 m/s²; lead = 5 s; buffer = 25 m; v = m/s`

[RAILGRAPH-INCREMENTAL](doc/RAILGRAPH-INCREMENTAL.md) · [STCS-DYNAMIC-SWITCH-LOCK](doc/STCS-DYNAMIC-SWITCH-LOCK.zh.md) · [CONFIGURATION-SWITCHES](doc/CONFIGURATION-SWITCHES.md)

<a id="section-10"></a>

## 10. SkyPCC infrastructure and operating maps

~~**[ADDED · 2026-11-21]** Infrastructure mode keeps devices, infrastructure lines, occupancy, MA and dispatch controls. Map layer→Operating routes opens an independent canvas/camera without balise, turnout or origin devices. Filter all routes or one SAL route.~~

**[ADDED / CHANGED]** One RailGraph canvas has independent infrastructure, SAL, operating-route and live layers. Enter the route editor with the existing switch-control token; select a route and Edit selected route, or select at least one registered depot and create a draft.

DRAFT=dotted; VALIDATED=long dash after validation with current dependencies; PUBLISHED=solid after publication with current dependencies. Estimated draft connectors explicitly say the track path is unconfirmed.

Selecting a depot highlights every registered berth. Total includes flagged-invalid registrations. Parked requires a fresh complete train without TIMS hold at exactly one valid berth. Operating means a SAL job, including dwell, pause and recovery, even at zero speed.

Other/unknown lists manual trains, idle trains elsewhere and missing observations. An empty outline is not free-space authority. Stale/missing providers show unknown/unavailable; old positions are not drawn as current and missing data is not treated as zero trains.

Click a berth to locate it or a train name for its inspector. Independent pan/zoom, labels, themes and world selection are supported. PCC has Chinese/English/French/Japanese; STF also has Russian. Dutch/classical-Japanese documentation does not add game locales.

Write actions still require web.control-enabled and a Bearer token. web.require-https-for-control defaults true; false relaxes HTTPS only, never authentication. No deployment token is bundled.

```yaml
web:
  enabled: true
  bind-address: 127.0.0.1
  port: 8765
  require-https-for-control: true
```

[PCC-OPERATING-MAP](doc/PCC-OPERATING-MAP.md)

<a id="section-11"></a>

## 11. Sounds and HMI

~~The driver-only BossBar shows `Shadow MA | information | ATP limit: xx km/h`; the same shadow limit is on sidebar line two. Invalid curves show `--`. `settings.cab-ma-bar-range-meters` defaults to 300 m and changes only the bar scale.~~

**[CHANGED]** Default FS request does not mean FS has already been granted. Manual driving explicitly acquires a driving lease; SAL also needs executable authority. SB, recovery or unavailable authority keeps brakes held. FS supervises speed/EoA against the granted curve. SH/SR default to40km/h, subject to any lower curve. After a TR stop: ack→PT, release→SB, inspect and request again. TIMS holds first require genuine integrity restoration and acknowledgment.

### MA Audio Configuration

At the **top level** of STF configuration, not under `settings`:

```yaml
ma-sounds:
  enabled: true
  granted:
    enabled: true
    sound: minecraft:block.anvil.land
    category: MASTER
    volume: 1.0
    pitch: 2.0
    count: 2
    interval-ticks: 5
```

`changed`, `released`, `shrinking`, `low` support the same fields. Merge into the existing section; do not introduce duplicate YAML keys.

| Cue | Default sound | Behaviour |
| --- | --- | --- |
| granted | `minecraft:block.anvil.land` | Requested authority granted; pitch 2, twice |
| changed | `minecraft:block.anvil.land` | Significant jump; pitch 2, once |
| released | `minecraft:block.iron_trapdoor.close` | Release |
| shrinking | `minecraft:block.note_block.bit` | Remaining rolling MA starts shrinking while moving |
| low | `minecraft:block.note_block.pling` | Low remaining distance |

Use Java Edition `namespace:path` IDs; omitted namespace defaults to minecraft. Custom IDs need a client resource pack. Ranges: volume 0..4, pitch 0.5..2, count 1..16, interval-ticks 1..200.

STCS trigger settings:

```yaml
ma:
  sound:
    enabled: true
    jump-threshold-meters: 20.0
    cooldown-ms: 1500
    low-remaining-meters: 50.0
```

Zero disables the low-distance threshold. Hysteresis prevents repeated warnings at the boundary. Normal smooth extension should not repeatedly produce the jump cue. Delayed cues recheck driving control rather than continuing to address a former driver.

### Rolling and Brake Sounds

Rolling volume/pitch vary with speed: by default silent below 10 km/h, reaching the configured cap at 120 km/h. See `settings.trackside-running-sound-*`.

Increasing braking or entering braking from N/power produces an application sound; leaving braking completely produces a release sound. Partial brake reduction does not produce a release sound at every notch. See `settings.brake-sound-*`. No traction-motor sound is currently included.

Stop all trains before `/st reload`; this reloads data, not just audio.

<a id="section-12"></a>

## 12. STA contracts and HTTP endpoints

**[CHANGED · 2026-11-21]** STA is an in-process Java contract, not a deployed Python/TCP RBC. Message, Packet and interface family are distinct; validate session, sequence, version and freshness.

ATO uses private Message6508. SUBSET_139 Packet1031/1032 honour31/32+1000. Private Packet5115–5118 cover route renewal, parking and handover; they are not official ATO numbers. MA retains Message1003/Packet1015; telemetry Message1136.

v8 OperatingNetworkService is a read-only display snapshot (schemaVersion1), not authority. v9 TopologyDependency checks edge dependencies. SAL publishes; PCC refreshes a background cache, and HTTP threads never inspect entities. Endpoint, DTO and JAR versions are independent.

```text
GET /api/v5/graph
GET /api/v5/trains
GET /api/v5/messages
GET /api/v5/railway-events
GET /api/v5/shadow-ma
GET /api/v5/config
GET /api/v5/events
GET /api/v6/operational-ma
GET /api/v7/station-areas
GET /api/v8/operating-network
POST /api/v5/switch
POST /api/v6/sr
POST /api/v6/ma/revoke
```

[STA-V8-ATO-PROTOCOL](doc/STA-V8-ATO-PROTOCOL.md) · [STA-V5-MIGRATION](doc/STA-V5-MIGRATION.md)

<a id="section-13"></a>

## 13. Persistence and troubleshooting

**[CHANGED · 2026-11-21]** SAL state.json stores signs, routes, homes, manual standby and jobs, with a .bak backup. Uncompleted handover consent does not survive restart. Failed writes block new dispatch. occupancy-ledger.json and legacy shadow-occupancy.json are different ledgers; deleting one is not a valid bypass. Preserve confirmed-destructions.json receipts on upgrade.

Paths relative to the server directory:

| Path | Data |
| --- | --- |
| `plugins/SkyTrainFolia/config.yml`, `plugins/SkyTrainFolia/vehicles/` | Global/audio/profile configuration |
| `plugins/SkyTrainFolia/trains.yml` | Consists, properties, protection modes |
| `plugins/SkyTrainFolia/savedtrains.yml` | Templates |
| `plugins/SkyTrainFolia/switches.yml` | Turnout registrations |
| `plugins/SkyTrainFolia/infrastructure.yml` | STF infrastructure/calibration |
| `plugins/SkyTrainFolia/stations.yml` (display metadata; legacy automatic-signs.yml is no longer read) | Station/sign records |
| `plugins/STCS/markers.yml` | STCS registrations |
| `plugins/STCS/railgraph.json` | Graph snapshot, not occupancy ledger |
| `plugins/STCS/occupancy-ledger.json` | Retained evidence; never delete just to force MA allocation |
| `plugins/SkyPCC/config.yml` | Web settings/private credentials |

The graph is still a single logical graph/JSON export, not a production one-file-per-line sharded store. Do not sever cross-line physical connections based on line names. Analyse exported copies rather than editing live graph/ledger files.

| Symptom | Check first |
| --- | --- |
| ~~auto shown but station inactive~~ | ~~Driver, explicit release, protection mode, redstone, sign-column association and blocking reason~~ |
| Request accepted but no HMI authority | `/stcs ma status` and PCC reason; acceptance is not allocation |
| SWITCH_UNKNOWN | Physical turnout validation, loaded/owned region, registration and location; graph existence is insufficient |
| FLEET_UNCERTAIN / unlocated retained train | Ledger/UUID; absence of a plotted train does not remove its evidence |
| NO_EXIT_CAPACITY | Complete-train exit space, MA cap, missing/incorrect path |
| Parallel routes block each other | Actual path, spatial intervals, older retained resources, fresh full-consist observations |
| Missing/incorrect mileage | Origin/End directions, named balises, siding boundaries, path ambiguity; load and rebuild |
| PCC INVALID_REQUEST | Format/revision/expected state/location and frontend/backend version, not necessarily token |
| PCC writes disabled | Enable flag, token length, loopback, origin, dependencies and exact rejection |
| Persistent PENDING | Async loading and physical revalidation/logs, not success |
| High-speed cart problems | Server adaptation, region movement, other entity controllers/removal, not just the speed cap |

Unloading is not tail clearance; restored evidence is not a fresh position. The ledger's RECOVERING quality is also distinct from the onboard RECOVERING mode.

Reports should include all plugin/server versions, time, train name/UUID, equipment IDs, reproduction steps, logs, exported graph and occupancy diagnostics. Remove tokens before sharing configuration.

- No call: check publication, the awake rising edge, depot/route names, manual standby, freshness, TIMS and existing jobs. Opposite train orientation alone should not require manually turning the train.
- Disconnected stop: inspect RailGraph/routingIssues and locally rescan new loaded track. A chunk_not_loaded entry in unresolved alone is not a broken route.
- Depot hold: check available berth, whole-train space, path, physical point confirmation and MA reason; do not spam awake or clear ledgers.
- Occupancy after removal: verify the removed UUID, full destruction receipt and virtual-driver cleanup. A missing/unknown entity is not proof of safe deletion.
- Operating display unavailable: check SAL/STA services, graph revision and freshness; hard-refresh scripts. Infrastructure and operational display have distinct semantics.

<a id="section-14"></a>

## 14. Acceptance checklist and limits

**[CHANGED · 2026-11-21]** Build and Java regressions run independently against26.2 and26.3. This patch checks version/protection wording, command themes and SAL help. Recorded results are included in the distribution.

Completed earlier: one empty-train pickup→loop→depot on26.3; real26.2 PCC displayed published line1 and two maintown berths. Operating browser regression covers styles, filters, counts and stale data; all363four-language keys pass. This is not acceptance of every layout, multiple trains or passenger service.

Recipients should test reverse-facing dispatch, turnout movements, first-stop reuse, L1/L2 competition, whole-train turnout clearance/reversal, empty-server loading, Title replacement, TIMS/disconnection/restart, two-step handover and scoped train removal.

[VALIDATION](../VALIDATION.md)

<a id="section-15"></a>

## 15. Development, source and distribution

**[CHANGED · 2026-11-21]** The source archive contains all five modules, shared code, defaults and tests. Extract it and run Common/build.ps1 with two prepared test-server roots and JavaHome. Latest is published only after both version passes. This ZIP contains no Minecraft server core, world, private deployment configuration, token or certificate.

```powershell
./Common/build.ps1 -ServerRoot <server26.2> -ServerRoot26_3 <server26.3> -JavaHome <jdk25>
node SkyPCC/tests/edge-line.cjs
node SkyPCC/tests/i18n.cjs
node SkyPCC/tests/operating-map-browser.cjs
./Common/package-source.ps1
```

Component licenses (STF/STA MIT; STCS/SAL/SkyPCC AGPL-3.0-only) and separate image permissions are included. The new command presentation does not alter STA contracts, SAL actions, entity-thread ownership or STCS authority decisions.

[Component licenses](../LICENSES.md) · [ASSET-LICENSE](ASSET-LICENSE.md) · [TrainCarts](https://github.com/bergerhealer/TrainCarts) · [BKCommonLib](https://github.com/bergerhealer/BKCommonLib)

## Previous manual and removed instructions

**[REMOVED · 2026-11-21]** These are removed legacy STF sign instructions, preserved with strikethrough: do not follow them. The complete old manual is linked separately.

~~[+stf]~~
~~station~~
~~5~~
~~continue 40kmh~~

~~/st property demo mode auto~~

~~[+stf]~~
~~spawn~~

~~[+stf]~~
~~destroy~~

[Complete previous manual (historical baseline, not current instructions)](doc/manual-baseline-20261120/README.en.md)

## Operation notes · SAL 0.8.0 / STF 5.1.4

Stop with any body part covering depot for3seconds, or use /sal handover immediately. Confirm within30seconds using /sal handover CODE, then explicitly /st release. Release alone is not consent. Undelivered prompts retry; expired codes refresh. Pickup/return allow up to4 reversals with whole-body clearance; short/occupied roads and protection holds remain blocking. Restarted tasks need administrator recovery. Chunk waits keep handles but inhibit actual traction; newer neutral/brake input wins.
