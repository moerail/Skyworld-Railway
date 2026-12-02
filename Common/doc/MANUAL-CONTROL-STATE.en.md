# Manual takeover, orphan automatic state and route diagnostics

**[FIXED / ADDED · 2026-11-28]** STA2.10.1 / STF5.1.7 / STCS4.4.1 / SAL0.9.3 / PCC2.7.0.

~~An SAL task is always required for override.~~ Administrators may now `/sal override test1` when fresh STF state proves residual automatic configuration, a real automatic session or pending restart recovery. A separate persisted recovery queue verifies standstill, withdraws the old authority through STA and hands control back to manual. It creates no synthetic operating-route task. `/sal status` reports progress. Restart requires fresh withdrawal proof again. An already-manual train without automatic provenance is rejected without revoking its valid authority.

After completion, use `/st drive`. Repeating that command as the legitimate current driver also clears stale automatic properties and recovery markers without replacing the driver's lease. It cannot steal an actual automatic session. TIMS faults, TR/PT, isolation and body occupancy remain. Takeover grants no movement authority. Do not repeatedly acknowledge TIMS when it is already CONFIRMED with hold=false.

**[ADDED]** `/sal stop|resume|finish|override <train-name>` accepts current case-insensitive names with prefix Tab completion; UUIDs remain supported. `resume` still requires an existing task and returns to depot after checks. STCS `/stcs automatic <train-name>`, `/stcs occupancy <train-name>`, `/stcs sr <train-name> <device-UUID>` and console `stcs ma clear <train-name> confirm` support names too. Archived clearance retains all existing physical-clearance checks and is not a routine recovery action. Duplicate names are rejected; Tab offers UUIDs for disambiguation. Renaming changes the accepted name, never the internal task/authority identity. `/sal release` still refers to the driver's current train; handover codes, device IDs and competition group IDs are unchanged.

## Short-MA investigation

The production screenshot shows a valid FS MA ending in 1m with ROUTE_END and confirmed TIMS. With no active competition group, this does not establish a competition deadlock. Locally retained body obstacles must not be globally erased.

Run `/stcs automatic test2` and `/sal status` while stopped. STCS reports its accepted path revision, edge count, first edges and last edge, physical position, formal EoA, next misaligned point, lock owners and intersecting body obstacles. SAL reports its planned endpoint and submitted authority path. These commands do not request MA, tick routing, actuate points or clear occupancy. Compare both path endpoints before blaming retained locks. ROUTE_END does not mean the entire operating line has been completed. **The specific production short-MA cause remains unverified without these outputs.**

## Contract and acceptance

The additive v8 `controlState(UUID)` returns `ControlState(train, automaticConfigured, automaticSession, restartPending, owner, observedAt)`, including the owner of parked automatic sessions. Older providers return null, which means unknown and blocks orphan takeover. Both control and train observations must be no more than1000ms old and not future-dated. Existing release/channel-handoff contracts and all Message/Packet numbers remain unchanged. STF rechecks standstill and fresh STCS inactivity at commit, preserving TIMS/TR/PT.

Acceptance: recover an orphan with no task; repeat a legitimate manual acquisition; reject takeover of a real automatic session; preserve TR/PT and real TIMS faults; wait on unavailable STCS; reject ordinary manual override; verify name/prefix completion and duplicate handling; compare path diagnostics without state mutation. [中文操作与测试](MANUAL-CONTROL-STATE.md).
