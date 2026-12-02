# Braking, hard stops and continuous depot return

**[ADDED / FIXED · 2026-11-29]** Compatible set: STA 2.10.3, STF 5.1.10, SAL 0.9.7, STCS 4.4.1 and PCC 2.7.2.

~~Temporary holds replace the target with zero distance, freezing entities while model speed decays.~~ Temporary SAL, competition and override holds now request P0/B7 braking using the configured force or kinematic profile. STF retains the previous accepted target and subtracts actual travel. A brake-only request cannot extend that target or establish movement in a new session. Precise zero-distance targets remain physical boundaries.

A valid depot-return plan continues under executable MA and silent renewal, without routine withdrawal/re-request stops for unchanged paths. Changed paths still require acceptance of the latest demand. Actual reversals require verified standstill, old-direction authority withdrawal, whole-tail point clearance and fresh authority. Resource conflicts and real protective conditions still stop the train.

Hard boundaries such as unavailable chunks/path, a blocked point, exhausted target or EoA synchronize model speed to zero and remove old motion targets. A partially clipped frame reports speed consistent with actual displacement. Each owning entity actuator reports its own real zero velocity: model zero does not fabricate whole-consist standstill evidence. `/st info <train-name>` exposes the hard-stop reason. MA, retained EoA, TR/PT, TIMS, occupancy and point locks remain authoritative.

## STA compatibility

`AutomaticTrainService.Intent.brakeToStop(...)` uses existing fields with zero cruise and `stopAtTarget=false`; `brakeOnly()` identifies it. This retains the previous target instead of introducing a zero-distance target. Positive-cruise free running keeps its existing semantics. No new wire fields, Message or Packet are added: `DRIVE_INTENT` remains SUBSET_139 Packet 1031. Update STA/STF/SAL together because execution semantics changed. Physical entities remain behind STA and their owning actuators.

## Verification

Observe a normal stop with ample braking room: physical motion and HMI speed should decrease together. Verify uninterrupted clear return, then a complete standstill at a real reversal. A conflict must still stop admission. In an isolated environment, test exhausted EoA, blocked points and unavailable track/chunks; model and old targets must stop together while member observations remain real. TIMS and TR/PT must remain effective. The regression suite exercises real rail paths, all four bundled profiles, a partial EoA frame, two-member stop evidence and uninterrupted return/MA renewal. Production riding acceptance remains necessary.

[Chinese procedure](BRAKING-AND-HARD-STOP.md)
