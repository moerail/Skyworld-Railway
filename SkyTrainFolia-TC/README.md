# SkyTrainFolia 5.1.12TC.2 — isolated comparison build

This source tree is deliberately separate from `../SkyTrainFolia` for the current comparison. Both JARs retain the Bukkit plugin name `SkyTrainFolia`; **install only one of them in a server**.

| Build | Responsibility |
| --- | --- |
| Standard STF 5.1.12 | Full SkyRail vehicle execution, cab, TIMS/ATP and STA integration |
| STF 5.1.12TC.2 | Entity grouping, track motion, physical switch actuation, chunk/region coordination and the TCF gameplay API |

TCF's matching baseline is **B5.1.12TC.2-TCF0.1.6**. It rejects standard 5.1.12, so the two modes cannot be mixed accidentally. The ordinary source retains the versioned gameplay API for future integration; this comparison does not merge the TC tick policy into the normal railway build.

## TC execution boundary

- No STA railway/ATO services or signalling telemetry sink are registered by this build.
- MA, EoA, TR/PT, cab-driver leases and latched railway TIMS do not gate TC movement. The physical tick does not evaluate those workflows.
- Actual carts must still exist, report fresh positions in the same world and remain within a reasonable consist spacing. Missing/stale/separated members stop movement. Chunk readiness, track boundaries and physical actuator checks remain.
- Saved cart identities, formation direction, destination, route and tags are imported. Railway driving/authority state is not imported, and trains restart stationary.
- Free single minecarts are registered after they enter the world and are automatically offered to TCF. An explicit release opts a train out until the next explicit claim/start or server restart.
- A physical push is applied once to the train model. Vanilla per-cart player collision pushing is cancelled to avoid competing impulses. Direction changes preserve member UUID order, fresh observations and the existing consist rail geometry.
- TCF controls signs, station dwell/departure, route search and operating decisions. A station can act on a pushed train without an explicit claim command.

## Build

Run `../TCF/build.ps1` with the 26.2/26.3 server roots and JDK 25. It selects `STA,SkyTrainFolia-TC,TCF` for compilation; STA is a compile-time contract dependency, not a required installed plugin. The TC source ships its own physical regression tests and the `TcPhysicalBoundaryTest` that distinguishes this build from railway behaviour.

Standard STF comparison is built separately with `../Common/build.ps1 -Modules STA,SkyTrainFolia -SkipLatest`. TC builds must not replace the standard STF entry in `Latest/`; the pair is distributed in `Latest/TCF` and TCF's own `dist` folder.

See [TCF validation](../TCF/VALIDATION.md) for the original sign syntax, single-cart, reverse-push and 10-second station live tests. Passenger camera feel and general network behaviour still require client acceptance.

## Free rolling in TC.1

The new baseline adds `Context.coast()` and `speedLimit()` while retaining gameplay callbacks and hard distance boundaries. Idle/rolling trains use TC regular-rail friction, gravity and powered/unpowered rail behavior. Member rail inputs are captured on their owning regions and averaged for the consist. Station/launch speed control is temporary. Default new-train speed limit is 0.4 blocks/tick; the old inherited railway default migrates once, with custom values preserved. Prefetch expansion is separated from actual footprint readiness to avoid resetting speed at each chunk boundary. See TCF validation for the live tests.
TC.2 adds exact per-tick launch velocity/energy, centre/arc-distance queries, complete-consist sign contacts captured on each owning region, native directional sign power, shared repeated-destination route indices, station output/target geometry and passenger-relative/absolute eject actions. See TCF/SIGN_COMPATIBILITY.md.
