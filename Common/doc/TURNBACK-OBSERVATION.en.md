# Initial reversal observation ordering and intent stability

**[FIXED / ADDED · 2026-11-29 · STA2.10.3 / STF5.1.10 / SAL0.9.7]** Normal holds brake along the configured curve and retain the previous target. Hard stops synchronize model speed and old motion targets; each member reports real zero velocity. Valid depot returns continue with silent MA renewal when resources permit; real reversals still require standstill. MA, EoA, TIMS, TR/PT and occupancy protection remain. [Details / 详细规则](BRAKING-AND-HARD-STOP.en.md)

**[FIXED · 2026-11-29]** STA2.10.2 / STF5.1.9 / STCS4.4.1 / SAL0.9.6 / PCC2.7.2.

SAL formerly compared a vehicle frame fetched after planning/other work against the earlier cycle-start time. A legitimate newer frame could look future-dated and stall RETURN_RELEASE. Initial reversal uses this gate; a straight return may avoid it. STF body projection had the same capture-before-validation ordering hazard.

Capture immutable observations first, then obtain the validation time. SAL task/restart/competition/override checks use the corresponding frame time; STF leader/body positions come from the same captured member samples. PCC timestamps the assembled response at completion. Actual future/stale data, unknown body, motion, TIMS and TR/PT remain blocked; no freshness tolerance is widened. Old MA still requires acknowledged withdrawal before STA reversal.

SAL now reports the specific blocking condition: future timestamp, age, body/member counts, speed, TIMS or ATP protection. The operating map reuses one observation frame for fleet and intention projection. Intent endpoints interpolate the actual last edge/offset rather than using a potentially empty floating-point total-distance sampling window. PCC hides stale/invalid geometry but explains the condition and shows the last reported task phase/reason as historical text.

The earlier production export revision430 was decoded using the real STCS storage codec, including606 compressed straight paths (960 edges total). At the matched177m edge's23m position, a6-car/1.15-block spacing replay found one initial reversal, new leading offset159.75m on the reverse edge, and approximately129.15m to the displayed depot target. The nearest old-map point is about36m away. Current production revision9431 and live occupancy were not available in that offline replay; it proves only matching historical geometry, not present movement permission.

Acceptance: repeat forward arrival followed by reversal to depot and a straight-return control case. Valid stopped conditions should progress through RELEASE, REVERSING and fresh REVERSED feedback; invalid conditions must still wait with the specific reason. PCC should remain stable under polling and explain unavailable intentions instead of drawing cached geometry. No ledger reset or test-server startup. No new protocol IDs. The separately diagnosed zero-distance braking/physical-speed mismatch remains outside this change.

[中文步骤与生产图核对](TURNBACK-OBSERVATION.md).
