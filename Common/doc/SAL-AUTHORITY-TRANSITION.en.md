# SAL route transitions and heartbeat starvation

**[FIXED · SAL0.9.4 · 2026-11-28]** Compatible STA2.10.1 / STF5.1.7 / STCS4.4.1 / PCC2.7.0. No new protocol Message or Packet IDs.

Production diagnostics show a new20-edge SAL plan beginning at the last edge of the old17-edge request. STCS still receives that old demand and correctly limits MA to its endpoint,1m ahead. Tracking and TIMS are valid. This identifies a plan/submission mismatch, not evidence for clearing retained body occupancy.

~~Heartbeats and changed-path requests share a first-come500ms throttle.~~ The early heartbeat pass continually advances that timer before the later changed-path call, starving the new route. A pending asynchronous heartbeat also previously discarded the changed demand.

**[CHANGED]** Cache the latest validated demand by graph revision and ordered edges. A changed demand gets one priority attempt ahead of heartbeat throttling. Only one operation is in flight per train; queue changes while an earlier operation runs, then submit the latest demand before another heartbeat. Old replies acknowledge only their actual submitted path and do not erase newer demand. Failed renewals invalidate acceptance without deleting queued demand. Identical requests remain silent renewals; rejected demand retries at500ms, not every tick. Graph changes require newly validated demand. Explicit release/reversal/competition resets discard pending demand.

STCS still decides executable MA, occupancy conflicts and point alignment through the existing STA contracts. This fix does not clear occupancy, force EoA extension, approve SR or acknowledge TIMS/TR/PT.

Regression covers the old17/new20 transition, synchronous and delayed heartbeat ordering, newer demand during an older request, failed renewal, throttled rejection retries, unchanged renewals and graph/reset fences. After updating SAL, repeat the trip and compare `/stcs automatic test2` with `/sal status`; accepted demand should advance to the current leg. The authority demand may include extra body-clearance edges, so exact equality with the raw plan's edge count is not required. Continued physical conflicts must still stop the train.

The separate test1 restart failure is a berth-fit issue at its recorded centre and remains protected. [中文现场分析与复测](SAL-AUTHORITY-TRANSITION.md).
