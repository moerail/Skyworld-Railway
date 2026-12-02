# Enforce handover and SAL restart checks · 2026-11-27

**[ADDED / FIXED · 2026-11-28 · STF 5.1.6 / SAL 0.8.2]** Retain transient TIMS Trip provenance after acknowledgement so CONFIRMED trains can complete automatic recovery from attributable TR. Independent Trips, PT and real faults remain held. A fresh manual desk and withdrawn old SAL permission allow retirement of that train’s stale job and depot prompts. Other trains remain independent. New read-only /sal info inspects registered signs within eight blocks, bindings, nearby trains and handover rejection reasons. [Details / 详细规则](SAL-RECOVERY-DIAGNOSTICS.en.md)

**[ADDED / CHANGED]** Compatible set: STA2.9.3, STF5.1.5, STCS4.3.6, SAL0.8.1, PCC2.6.4. No old MA, driver lease or reversal action is restored.

## Explicit handover

~~Only already-ACTIVE trains can commit depot handover.~~ A manually driven ACTIVE/SHADOW/BYPASS train may now request consent while stopped over a registered depot marker. Confirm the code and explicitly /st release. Under the ownership fence STF rechecks the unconsumed fresh release receipt, full stopped body, position, TIMS, operating mode and dispatcher hold. It then atomically selects ACTIVE/active, installs a parked SAL session and consumes the receipt.

Ordinary release is not consent. ISOLATED/RECOVERING, TIMS holds, TR/PT, moving trains, changed positions and invalid receipts are rejected without mode upgrade. Plain park without a consent receipt cannot upgrade protection. Parking grants no MA.

Driver release/loss still clears old permission and applies braking, but now preserves TR/PT rather than silently resetting them toSB.

## Restart provenance and checks

STF persists SAL management, parked/operating category, target, clean TIMS provenance and TR/PT. Running FS/SH/SR permissions are not loaded; the mode becomesSB except preservedTR/PT. A new one-shot ticket is generated per load. RESTART_CHECK remains P0/B7 without a driver lease.

STF uses the last known position for bounded asynchronous chunk loading (maximum8-chunk radius) through existing region/ticket mechanisms. Missing positions or members outside coverage remain unconfirmed.

Restore requires matching original member UUIDs, fresh stopped body observations, a new complete TIMS assessment followed by2seconds of continuous confirmation; no real persisted TIMS fault, independent TR, PT or dispatcher hold; active protection; fresh STCS AVAILABLE evidence with no old MA or pendingSR; and SAL graph/ownership/manual-reservation checks. Parked trains additionally require the original depot sign, centre and whole-body capacity to be valid.

~~Only a proven synthetic RESTORED_HOLD may be acknowledged.~~ **[CHANGED · 2026-11-28]** Attributable transient TIMS Trips may also recover after fresh checks; independent Trips, PT, genuine composition/member/gap faults and unknown provenance remain blocked.

- Previously parked: restore the same SAL standby berth, without departure.
- Previously normal pickup/running/dwell/return job: install a new owner, discard old paths/futures/MA state, plan RETURN and request new permission to reach the depot first.
- Faulted, paused, SR-recovery and administrator-override jobs remain manual recovery cases.
- Uncommitted calls are cancelled after restart. Explicit manual ownership/reservation prevents automatic recapture.
- Plugin hot reload is not a substitute for this server-start recovery.

Use /sal status for RESTART_CHECK reasons. Successful recovery logs one completion entry.

## First upgrade

Older files did not reliably persist this provenance or TR/PT. They cannot prove the absence of an independent hold. An administrator must check the train and protections and explicitly hand it over once on the new version. Subsequent restarts can use the new proof. Never edit clean-tims or clear ledgers to bypass verification.

## STA contract

Existing v8 Message6508 remains. New private SKY_ATO Packet5119 RESTART_RESTORE carries typed restore requests; it is not a UNISIG wire identifier. Additive restartCandidates()/restoreAfterRestart() expose per-boot tickets, original parked category/target and restoration owner/status. Old providers default to empty candidates/UNSUPPORTED. Same-ticket/same-owner retries are idempotent; wrong tickets, changed owners and manual cancellation cannot reacquire control.

Packet5118 DEPOT_HANDOVER_COMMIT retains its identifier with consent-only SHADOW/BYPASS-to-ACTIVE semantics. STCS remains the sole MA authority; physical actuation stays STA→STF.

Stop/back up and replace STA/STF/SAL together. Preserve state and ledgers. Test parked and running restarts plus negative TIMS/Trip cases; offline tests do not constitute live production acceptance.

[中文](SAL-ENFORCE-AND-RESTART.md)
