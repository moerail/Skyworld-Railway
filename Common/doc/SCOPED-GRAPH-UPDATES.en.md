# STCS 4.4.3 / STF 5.1.13: local scans and MA continuity

## 2026-11-30: confirmed review and onboard handoff

Rail review uses two region-owned observations two ticks apart, accepting only matching per-position results. An unload, failed pass or changing shape confirms neither break nor repair; partial passes are discarded. A successful route scan alone cannot clear a review-confirmed fault. Reintroduced geometry triggers another review. Published topology versions now advance by one only for actual changes, independently of scan cancellation tokens; existing high versions are not reset.

STF retains dependency proof for an accepted MA's complete edge path. While a new graph precedes STCS's next MA snapshot, it can bridge the same fresh, still-published grant only with STCS proof that all those edges are unchanged. Identity, driver/session and consumed distance remain fenced. Missing/withdrawn grants, stale snapshots, unavailable proof and faults anywhere on the current MA still stop the train. Checking only the edge beneath the leader is insufficient when the authorised route ahead changes.

Update **standard STF 5.1.13 and STCS 4.4.3 together**, retaining STA 2.10.3. SAL 0.9.8 resets TIMS retries per incident and ships with the same set. The isolated TC build is unchanged. Check transient shapes/unloads, confirmed break and repair, no-op scan version stability, and manual/automatic graph-before-MA handoff without restoring consumed distance.

**[FIXED · 2026-11-29]** A new global RailGraph revision no longer clears every train's demand, direction and acknowledgement.

Scanning visits loaded chunks only. On an unloaded boundary it stops that branch and records `chunk_not_loaded`. Incomplete observations, including scan scheduling failure and `distance_limit`, retain existing port connections without inventing missing ones or clearing confirmed faults. Latest diagnostics remain separate in exported `scanDiagnostics` / `lastCheckedMillis`. Diagnostic changes and scan-budget settings alone do not change topology revision. Connections, geometry, allowed transitions, scale and confirmed faults still do.

The runtime verifies the complete automatic path or the manual train's issued MA path against the updated graph. Unchanged dependencies preserve demand, reservations, direction and acknowledgement; automatic routes migrate and MA is recalculated with current obstacles and guards. Equivalent grants retain identity. In-flight old-revision requests/renewals require unchanged complete edge dependencies. Bridged position reports must remain fresh and VALID with unchanged edge geometry. A bounded 16-revision history supplies evidence; unknown versions fail safe. Identity, lease, scale, TIMS, occupancy, points and EoA checks remain.

A competition batch migrates only if its entire region's edge set and dependencies are unchanged; its generation, order and release barrier remain. A changed region still blocks admission. No occupancy cleanup is performed.

The historical 4.4.2 change was STCS-only; the current onboard handoff change requires both STF and STCS as described above. No new wire fields, Message or Packet. Stop normally before replacement; do not hot-reload. No server was started or modified for this release.

Acceptance: an unrelated edit or incomplete scan should not withdraw a running train's valid MA. Diagnostic-only changes should not increment graph revision. A real break on its path must still invalidate permission. An unrelated edit preserves competition progress; an edit to the competition region blocks admission. [Chinese procedure](SCOPED-GRAPH-UPDATES.md).
