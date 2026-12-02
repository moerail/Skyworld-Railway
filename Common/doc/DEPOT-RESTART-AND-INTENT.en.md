# Depot restart fitting, bounded routing and PCC intentions

**[ADDED / FIXED · 2026-11-28]** STA2.10.2 / STF5.1.8 / STCS4.4.1 / SAL0.9.5 / PCC2.7.1.

Restart previously checked only the saved berth centre, whereas normal return planning clamps the centre inside the slot's length/tolerance envelope. For48–63m usable range,6.75-block length and0.5-block tolerance at scale1, the maximum target centre is59.125m; the observed saved59.866m target needs approximately0.741m adjustment.

SAL now recomputes fit. A train already within the corrected target tolerance restores standby. Otherwise it persists a depot-only adjustment task, verifies the unchanged saved physical source through STA, restores stopped control without replaying MA/intent, then requests new permission and drives to the corrected centre. If the original slot cannot fit, normal capacity/reachability checks select another slot in the same group. This task publishes no operating line. Unknown source/topology, true TIMS faults, TR/PT and occupied routes remain fenced.

~~Continue enumerating arbitrary intermediate reversals despite finding a usable simple path.~~ Compare the directed shortest route and a safe initial-reversal route, including reversal time; use a usable simple option immediately. Only if neither works, run the bounded intermediate-reversal search. Body geometry uses distance-bounded shortest searches; routing observes deadlines/cancellation and unavailable return plans retry at most once per second. Reachability is still not a movement authority.

The old2-block reversal margin could leave the rear inside the point actuator's local guard. The additive read-only `maneuverClearanceBlocks()` contract defaults to7.5blocks. STF conservatively includes configured approach-lock abandonment/release distances and the diagonal envelope of its4-block local vehicle check plus cart extent. SAL adds0.25block docking slack and checks whole-tail and forward clearance consistently for planning and reversal readiness. Too-short roads require a different reversal location, never an occupancy-lock bypass.

PCC displays selected-train advisory intentions above the inspector: current/total legs, remaining reversals, phase/reason, clearance and each stop. Orange dashed graph-following paths/arrows and explicit reversal markers are separate from actual MA. An optional additive `Train.intention` field carries graph/time provenance and `planningOnly=true`; old providers yield unavailable. Stale/missing/mismatched-graph data hides geometry. Selection clearing and live-layer toggling remove the corresponding overlay. The view sends no control writes.

The infrastructure master layer now also hides engineering track polylines and infrastructure selection highlights, independently of SAL devices, published routes and live trains/MA. Polling retains the chosen visibility.

Acceptance: test restored-but-misaligned parked trains, alternate/oversize slots, direct and initial/intermediate reversals, single/double entrances, short point clearances, real blocking trains and true protection holds. Check planned versus actual MA, intent progress, stale removal and all independent layer toggles. Refresh PCC after upgrading. No ledger clearing or test-server startup is required.

No protocol IDs change: existing private Packet5119 restart restoration may restore previously parked control into a stopped adjustment session only with unchanged saved-source proof; Packets5110/5115 retain request/renew semantics. [中文诊断与测试](DEPOT-RESTART-AND-INTENT.md).
