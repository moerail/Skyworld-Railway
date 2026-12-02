# TCF / STF-TC comparison validation — 2026-11-29

Current pair: **SkyTrainFolia 5.1.12TC.2 + TrainCartFolia B5.1.12TC.2-TCF0.1.6**. Standard STF 5.1.12 remains a separate source/build. Times below use Europe/Paris.

## Automated compatibility

- Standard STF/STA: **80 executable checks per core**, against local 26.2 and 26.3 libraries. Log: `../Common/logs/stf-standard-5.1.12-comparison.log`.
- Initial isolated STA/STF-TC/TCF pass: **43 checks per core**. Log: `../Common/logs/stf-tc-physical-build.log`.
- Final STF-TC/TCF physical pass, using the already-built STA compile-time contract JAR: **24 checks per core**. Log: `../Common/logs/stf-tc-physical-final.log`.
- Final TCF-only presentation/status pass: **6 checks per core**. Log: `../Common/logs/tcf-TC-final.log`.
- Counts overlap and must not be added together.
- Physical checks cover rail/sign ownership, movement/display adapters, vehicle profiles, slope launches, switch actuation, passenger recovery and basic pushes. `TcPhysicalBoundaryTest` verifies that railway TIMS/TR cannot gate TC movement, while stale/missing/separated carts and a physical emergency remain blocked. TC restart imports identities/metadata without importing cab or signalling authority.
- TCF checks cover directed graph connectivity/slopes/junctions, bounded search, duplicate destinations, immutable snapshots, header power/edge semantics, speed/delay parsing, command property queries/get/set forms, original TC spawn syntax and seven matching language resources including Dutch.
- Shared STF language tests verify Dutch preference persistence and switching the same preference back to Russian/classical Japanese.

## Live 26.3: push and the user's station layout

**PASS at 02:28:55.** Log: `../Common/logs/tcf-TC-push-station-passed.log`.

A disposable superflat instance used the actual STF-TC entity schedulers, train motion and player-push handler. Test-only reflection and a player-interface stand-in invoked that handler; neither is used by production TCF.

- An ordinary single minecart was registered/adopted without a claim command.
- A three-cart consist received a reverse-direction physical push without `/train claim` or `/train start`.
- Its member UUID list and actual front/back positions stayed in the same order; no formation swap was observed.
- The exact sign `[+train] / station / 10s / continue` stopped the pushed train at x=8.5012 for a target x=8.5.
- A further push during dwell did not reverse the waiting formation.
- It remained stopped for the full ten-second dwell and then relaunched, without MA/TIMS/TR recovery.

The first run exposed registration being attempted before a newly spawned cart had entered the world. Registration now runs after `EntityAddToWorldEvent` and on loaded/unregistered carts; those fixes passed the repeat run.

## Live 26.3: original TC spawn signs and commands

**PASS at 02:32:28.** Log: `../Common/logs/tcf-TC-spawn-passed.log`.

- The exact three-line `[train] / spawn / mmm` did not spawn while unpowered and created a three-cart train when powered.
- `[+train] / spawn 0.4 / mm / m` spawned once, combined both composition lines and launched after physical readiness.
- Destination, property, tag and route administration worked without requiring a user claim; a destination query preserved the destination.
- Both `/train version` and `/st version` reported the TC baseline and STF's physical-only role.
- Earlier normal-STF preview evidence is retained in `tcf-0.1.1-spawn-live.log` and `tcf-smoke-passed.log`; those are historical rather than a claim about the new TC branch.

## User test installation

The original new superflat test installation remains at `Test_Server/TCF_B5.1.11_26.3` (its directory name is historical), listening on **127.0.0.1:25583**. It now installs only the STF-TC/TCF matching pair. No probe plugin is installed there. The world, user signs, player data, shared language preferences, disabled whitelist and Saionji_Rin's OP are retained. Replaced JARs are archived in its backups directory.

Normal STF is not replaced by the TC variant in `Latest/`. TC pair artifacts live in `Latest/TCF` and `TCF/dist/B5.1.12TC.2-TCF0.1.6`.

## Remaining acceptance scope

Headless tests do not prove player camera feel, packet-visible sidebar appearance, or every native collision situation. The actual collision handler and real cart movement were tested, but client feel should still be compared in game. No full TrainCarts statement language, attachment ecosystem, arbitrary shunting or production interlocking claim is made. See `README.md` for supported syntax and exclusions.
## Live 26.3: native operating-sign directions (TCF 0.1.2)

**PASS at 02:48:12.** Log: `../Common/logs/tcf-station-directions-live.log`.

Five independent real-cart cases passed on an isolated fresh superflat world: station `left` and `right` with a north-facing sign, station `forward` and `backward` with a south-facing sign and an eastbound incoming direction, plus native `launch / 0.2 / backward`. All departed in the expected physical direction. No explicit user claim was needed. This verifies connected straight-rail choices; the source tests additionally check curved/sloped ports, back-side orientation and unavailable directions.

The final TCF-only pass runs **8 checks per core** on 26.2 and 26.3, including native launcher field positions and station direction aliases. Log: `../Common/logs/tcf-station-directions-build.log`. Unsupported launcher curve/energy forms are rejected; no full TC launch-profile claim is made.

## Free rolling baseline: STF-TC.1 / TCF 0.1.3

The final build runs **27 executable checks per core** on local 26.2 and 26.3. Log: `../Common/logs/tcf-free-rolling-build.log`. This includes TC powered-rail arithmetic, rest-launch conditions, rail gravity/friction, once-per-tick integration, old inherited speed-ceiling migration and preservation of explicit custom ceilings. Earlier counts above describe earlier builds and overlap.

**PASS at 03:09:21:** all four station directions and native launcher line layout, with an additional check that every action returns to free rolling after reaching its requested speed. Log: `../Common/logs/tcf-free-actions-live.log`.

**PASS at 03:11:24 / 03:11:31:** final isolated real-cart run. Log: `../Common/logs/tcf-free-rolling-station-final.log`.

- A three-cart consist coasts with decreasing speed, accepts another push while moving and loses momentum under an opposing push without instantly reversing member order.
- It continues across a chunk boundary without velocity being cleared. A newly requested prefetch edge no longer inhibits an already-ready train footprint; unavailable actual carts/track remain guarded.
- Powered rails add speed up to the TC default 0.4 cap; unpowered rails brake to rest. A powered rail without an end block remains stationary; either end block launches away from that block.
- One powered cart in a three-cart consist contributes one third of the incremental boost.
- The exact `[+train] / station / 10s / continue` stops a reverse-pushed three-cart train at x=8.5, rejects pushing during the dwell, waits the full ten seconds and departs. Its member UUIDs and physical order remain unchanged. A normally spawned single cart is adopted automatically.

Tests use a player-interface stand-in to invoke the actual push handler, plus test-only reflection to observe internal speed, member IDs and controller release. The production JARs contain no probe or reflection-based test controls. Client-visible camera/collision feel still needs in-game acceptance; no full TC entity or custom rail parity is claimed.

**PASS at 03:13:08:** destination/switcher regression on the final pair. Log: `../Common/logs/tcf-free-routes-live.log`. A three-cart train followed an asynchronously searched route, applied a tag property, stopped/dwelled/relaunched and held at its destination terminal. A second three-cart train selected a vanilla switcher, traversed its curve and held at the branch destination. Both completed on the new free-rolling baseline.

## Destination recovery: TCF 0.1.4 (STF-TC.1 unchanged)

The TCF-only build runs **9 executable checks per core** against local 26.2 and 26.3. Log: `../Common/logs/tcf-destination-recovery-build.log`. The new route-policy regression distinguishes missing-path warnings from physical/turnout holds, and permits background planning on plain track while retaining waits before a junction requiring a decision. These checks overlap the earlier counts.

**PASS at 03:20:11:** four real-cart cases on an isolated new world. Log: `../Common/logs/tcf-destination-recovery-live.log`.

- A native destination sign with a missing fourth-line destination preserves rolling momentum and manual-push permission instead of applying a permanent brake.
- A named destination marker with a blank fourth line retains the current destination and continues moving, matching local TC destination semantics.
- Creating a previously missing destination and running reroute invalidates the cached failure and restores a valid route while the cart remains moving.
- A station hold at a destination remains stationary and rejects pushes, even if the destination is unknown.

Encountered new/changed destination markers also request a region-owned chunk capture, so discovery can update RailGraphLite without a full manual world rescan. Missing destinations and unreachable paths remain visible diagnostics and do not invent a new turnout direction. Actual unavailable track, ambiguous destination names and turnout/physical guards retain their existing hold behavior.

**PASS at 03:21:35:** normal-route regression on TCF 0.1.4. Log: `../Common/logs/tcf-destination-valid-routes-live.log`. Both three-cart fixtures completed: straight destination search with property/tag, station dwell/relaunch and terminal hold; and destination-driven switcher selection, curve traversal and branch-terminal hold. Blank-fourth-line destination retention does not prevent station holds.

## Local switcher routing: TCF 0.1.5 (STF-TC.1 unchanged)

Source review: `TC_REFERENCE.md` records the local TC classes and methods for statement selection, path discovery, local connection lookup, prediction and destroy execution. The TCF-only build passes **9 checks per core** against 26.2 and 26.3: `../Common/logs/tcf-local-switcher-build.log`. These overlap previous checks. Added assertions cover default deferral, native bare tags / t@ / d@, implicit rows, first-exit Connection results and constant always-on branch restrictions without freezing dynamic tags into the graph.

**PASS at 03:35:46:** four independent real-cart networks, each with two switchers. Log: `../Common/logs/tcf-local-switcher-live.log`.

- A matching bare tag overrides both a valid destination and an earlier default row, taking the tag branch. The unrelated second switch stays unchanged.
- With no matching tag, destination routing overrides the default. The second switch stays in its original shape until the train approaches it, then selects its own destination exit. The train reaches its branch station.
- Without a destination or matching tag, the default is used.
- Graph discovery finds a destination beyond an active destroy sign. The real train continues to that destroy rail and is removed there, with the downstream switch untouched; the sign does not impose a premature braking boundary.
- Final-rail stations reach their actual centres and hold. An initial run exposed the generic end-of-track half-block margin stopping before the station centre; a visible station rail centre now remains a safe docking target without bypassing an unresolved junction or another action boundary.

Runtime caches only a Connection (current switcher, entry, exit and selected shape), never a train-owned list of future point commands. Physical point changes are local approach decisions; per-passage protection still prevents a different selection under a passing consist. Unsupported statement combinations and custom TC rail prediction remain outside this bounded implementation.

**Final combined PASS at 03:41:12:** `../Common/logs/tcf-local-routing-final-live.log`. The final JAR passed all four local-switcher fixtures, graph discovery past destroy, all four destination recovery/metadata/station-hold cases, and both existing three-cart normal-route fixtures. Destination recovery includes previously unregistered live switchers: these are discovered and captured before local connection lookup instead of latching TRACK_UNKNOWN. Temporary path-processing waits near a junction remain valid TC behavior; plain track remains free rolling. No probe is installed on the user test server.

## Native operating signs: TCF 0.1.6 / STF-TC.2

Source-by-source scope and remaining limitations: `SIGN_COMPATIBILITY.md`. Earlier sections remain historical evidence for their stated versions.

Final paired build: **30 executable checks per core**, on both local 26.2 and 26.3 libraries. Log: `../Common/logs/tcf-native-signs-final-build.log`. This includes 20 STF-TC checks and 10 TCF checks per core; counts overlap earlier runs and are not cumulative. New coverage includes native linear/Bezier distance sums/calibration, launcher duration/acceleration/speed units and energy, station offsets/configuration/route/max, consist-centre arc distance and full footprint, nested spawn patterns/bracket placement, repeated-destination cursor persistence and eject coordinates.

Real 26.3 checks on disposable superflat worlds:

- `../Common/logs/tcf-native-station-spawn-016.log`: five three-cart native action cases pass: signed station offset and whole-group centre, one-second dwell and 4-block linear departure; route station waiting without destination then reverse departure; one-sided redstone direct launch without stopping; power-off cancels five-second dwell; reverse 20-tick launch with delayed lower speed limit and energy. Original unpowered/powered spawn, split composition and metadata/version commands also pass.
- `../Common/logs/tcf-native-directions-push-spawnmatrix-016.log`: station left/right/forward/backward and native backward launcher all release to free rolling; single-cart automatic adoption and actual push handler invocation preserve the three-cart member order, block pushes during a full ten-second dwell, then depart. Five spawn cases pass: middle/head/tail bracket placement, negative spawn velocity and timer-before-speed half-second occupied-track retry.
- `../Common/logs/tcf-native-rolling-routing-016.log`: all seven free-rolling/powered-rail cases, four destination recovery/hold cases and four local switcher networks pass. Matching tags still override destination/default; distant points stay untouched; destroy remains transparent to discovery and executes on real entry.

The offset-station live test initially exposed re-enqueuing the same station while departing before its physical sign. A per-passage departure suppression now prevents immediate re-centring; subsequent passes become eligible again after the consist clears the station vicinity. The live test passes after the fix. Probe claim/count setup was also corrected to isolate saved trains between disposable worlds and accommodate automatic adoption; these are test-fixture changes.

Broadcast text and extra lines are captured on the sign's owning region before being delivered from a different group member's tick. Explicit eject uses passenger schedulers and bypasses a manual playersExit lock; relative/absolute coordinate math is tested, but actual client teleport/camera acceptance is not claimed. Station direction changes requiring an orthogonal occupied-track transition, custom TC rails, mixed cart types/attachments, remote-control headers and the full TC property/statement catalogue remain outside this release.
Final paired-JAR combined PASS: ../Common/logs/tcf-native-all-final-live-016.log. Both three-cart normal-route fixtures and all native action, spawn matrix, destination and local-switcher fixtures passed together. No probe was installed on the user server.

Deployment verified on 2026-11-29: main port 25583 reports STF 5.1.12TC.2 and B5.1.12TC.2-TCF0.1.6 in both version commands, loads all three saved trains, retains tcf_flat, white-list=false and Saionji_Rin OP level 4. Installed pair hashes match the release JARs. Previous JARs and train data are backed up under the test installation's backups directory. The disposable validation server is stopped.
