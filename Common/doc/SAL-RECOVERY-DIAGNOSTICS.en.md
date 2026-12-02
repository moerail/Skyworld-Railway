# SAL recovery and sign diagnostics · 2026-11-28

**[ADDED / FIXED]** STA 2.9.3, STF 5.1.6, STCS 4.3.6, SAL 0.8.2, PCC 2.6.4.

TIMS acknowledgement, ATP Trip recovery and STCS MA acknowledgement are distinct. COMPLETE/CONFIRMED with hold=false can coexist with TR. The vehicle now retains the origin of its own TIMS Trip even after manual TIMS acknowledgement.

~~Every TR blocks restart recovery.~~ Proven SAL restart candidates and parked sessions may automatically recover an attributable transient TIMS Trip: TIMS_STALE, MEMBER_UNAVAILABLE, SAMPLING_SKEW or PATH_UNAVAILABLE. Restoration requires original manifest, fresh complete observations, standstill and two seconds of continuous checks, active protection and fresh STCS evidence of withdrawn permissions/SR. Commit rechecks the evidence, acknowledges TIMS and performs TR→PT→SB while keeping braking. Previously operating jobs obtain new permission and return to depot first. Active SAL tasks retain the existing old-MA release handshake.

Independent ATP/dispatcher Trips, PT, permanent faults, missing/changed composition, GAP_EXCEEDED and isolation are never cleared this way. Only attributable transient Trips persist sal.tims-trip-reason together with clean-state proof. A legacy TR without provenance remains blocked. This does not remove the [first-upgrade limitation](SAL-ENFORCE-AND-RESTART.en.md).

Depot handover previously skipped any train with a remaining SAL job record. A stale job can now be retired only when STF proves a fresh live MANUAL_DRIVER desk and STCS proves that old SAL owner's MA and SR are absent. Administrator override jobs are excluded. Other trains and the actual manual driver's permission are independent; occupancy ledgers remain untouched. Normal three-second stop, code confirmation and explicit /st release are still mandatory.

## Read-only /sal info

Players with skyatolite.driver or skyatolite.admin may inspect up to four registered signs within eight blocks, sorted by distance. Move closer when several signs are nearby. No console position is assumed.

- Common: action, sign values/coordinates, bound rail coordinates, registration and physical-verification age, STA and graph service status.
- depot: up to eight observed trains within 32 blocks, marker overlap, known body, TIMS, ATP, job/reason, home, manual reservation, restart wait and handover rejection reason.
- station: unique name, dwell time and referencing route publications.
- awake: route/start stop, disabled legacy syntax, publication/validation/version, queued calls and recent dispatch history.

No scan/registration, chunk loading, authority request, TIMS acknowledgement, dispatch or task write occurs. Unobserved trains are not treated as absent. Unknown graph geometry is not reported as marker coverage. Verification age describes the last physical check, not a fault duration.

Acceptance: inspect the failing depot, test stale-job handover with and without old MA/SR, check that an unrelated train is unaffected, test fresh restart recovery and transient TIMS Trip both before and after manual acknowledgement. Independent Trip and real-fault negative cases must remain held. Offline tests are not live production acceptance.

[中文](SAL-RECOVERY-DIAGNOSTICS.md)
