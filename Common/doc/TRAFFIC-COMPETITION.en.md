# STCS competition batches and sequential admission · 2026-11-28

**[ADDED / FIXED]** STA 2.10.0 / STF 5.1.6 / STCS 4.4.0 / SAL 0.9.0 / PCC 2.7.0.

STCS detects wait-for cycles between automatic trains' requested physical cells and other trains' reservations. Ordinary queues, station dwell, ROUTE_END, ROUTE_POINT_UNCONFIRMED or an executable short MA are not sufficient deadlock evidence.

## Ownership and protocol

STCS owns groups, resource gates, continuous-stop timing and whole-body clearance. SAL brakes its own train through STA, releases old MA through the existing authority interface and acknowledges only after RELEASED. STF remains the physical actuator. PCC only displays immutable STA snapshots.

New service: net.skyworld.sta.api.v11.TrafficCompetitionService. Snapshot carries session, sequence, observedAt, status and groups. Group carries id, generation, graphRevision, phase/reason, stop timer/requirement, active train and batch progress. Members carry train/lease/name/order, action, release/clearance state and late flag.

The release acknowledgement uses existing v8 ATO envelope **Message6508 / private SKY_ATO Packet5120 COMPETITION_RELEASE_ACK**. Service v11 is distinct from envelope v8; this is not an official UNISIG identifier or an MA. Group/generation/train/lease and current stopped release evidence are checked. Old intents, executable route leases, grants, reservations and pending point operations must be absent.

## Configuration and operation

```yaml
ma:
  competition:
    stop-seconds: 5.0
```

Default five seconds, finite numeric range 1–60, fractions permitted. Invalid types/values reject configuration. Apply with a complete restart. Existing MA distance, point eligibility and exit-capacity limits remain unchanged.

STOPPING fixes the detected batch and continuously verifies all original members stopped, complete and freshly observed. Movement or unavailable evidence resets the timer. New arrivals are late waiters, never inserted into the current batch.

RELEASING starts only after the delay and confirmation that no body occupies the shared region. Every batch member and late waiter must stop and release old authority. Body occupancy is retained. Older asynchronous requests cannot cross the release sequence fence; queued retries cannot resurrect a released route.

RUNNING admits one original member at a time in earliest confirmed-stop order, with UUID tie-breaking. The head must have a known complete route, sufficient whole-train exit space and no obstructing body or reservation. It must still obtain a fresh formal MA. STCS protects the shared region and the admitted train's required path from other new permissions; existing manual authorities remain obstacles, not forcibly withdrawn.

The admitted train must actually enter the shared region and subsequently clear it with **its entire body and reservations** before the next member is considered. MA receipt, front-end exit and zero speed are not clearance. COMPLETE releases the late-arrival gate only after the original batch clears. Late waiters are excluded from the batch denominator.

## Faults, intervention and restart

BODY_IN_ZONE is BLOCKED: cancelling reservations cannot remove physical trains. Unknown position/body, TIMS, independent TR/PT, protection or ownership problems hold the batch. Missing telemetry is not destruction. Only the existing STCS confirmed-destruction or explicit safe-clearance proof can clear a removed member; no ledger reset occurs. Renaming keeps UUID identity.

A graph revision change blocks the batch for inspection. `/stcs competition` displays groups; `/stcs competition cancel <UUID>` requires stcs.admin and fresh stopped/released proof for every uncleared member and late waiter. Usually complete the existing `/sal override <train>` manual handoff first; `/sal stop` alone does not withdraw authority. Cancellation never clears bodies or grants movement.

Restart does not replay group admission or old MA. Occupancy persists; new provider session, group identity and fresh permissions are required, together with SAL's existing restart/self-check/return-first policy. During a running process, a participating SAL train holds if the provider session changes or group data disappears; disappearance does not imply clearance.

The in-JVM coordinator is bounded to 64 new candidates per pass and 32 active batches with bounded history. It does not implement unrestricted shunting or solve every network-wide physical deadlock.

## Retained point-lock correction

A train's historical point lock after graph refresh could be independent of its current short MA. Automatic alignment previously counted only current owners and could never pass the retained-lock precheck. Current and historical owners are now combined and deduplicated. Only the same automatic train as unique owner may perform the existing confirmed-stop/withdrawal handshake, with occupancy and actuation rechecks. Another train's current or historical lock cannot be withdrawn automatically. Explicit protection-channel changes discard old automatic paths.

This fixes a reproduced cause of single-train ROUTE_POINT_UNCONFIRMED; the exact production location still needs acceptance testing.

## PCC and acceptance

The top-left competition panel supports Chinese, English, French and Japanese. It shows phase, timer, FIFO order, current admitted train, late waiters, progress and reason. SSE/poll payloads carry trafficCompetition; GET `/api/v11/traffic-competition` is read-only. Stale data shows a hold, not implicit admission. Names render as escaped text.

Test two trains before a shared region, full five-second stop, all-release barrier, third-train late arrival, one-at-a-time fresh MA, tail-and-reservation clearance, blocked exits, real faults, destruction versus missing evidence, graph change/restart and own versus foreign retained point locks. Offline Java and temporary web fixtures do not constitute live production acceptance. No Minecraft test server is started.

[中文规则与步骤](TRAFFIC-COMPETITION.md)
