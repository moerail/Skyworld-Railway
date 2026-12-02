# Local TrainCarts routing reference

Reviewed against the local `Github_TrainCarts/TrainCarts` source, 2026-11-29. This records the relevant native behavior, not a full compatibility claim.

## Statement priority and point actuation

`SignActionSwitcher.SwitcherLogic.run()` first calls `selectStatement(false, true)`. A matching **non-default** statement switches the current rails and returns before destination handling. Defaults are collected separately rather than matching at their row position. `handlePathFinding()` queries `PathNode.findConnection(destination)` and uses only the returned `PathConnection.junctionName` to select the local exit. A failed lookup emits the missing-path diagnostic and still counts as handled: it does not fall through to the default. Defaults apply only when destination handling did not apply. Native defaults are `onlyPoweredSwitchersDoPathFinding=true` and `onlyEmptySwitchersDoPathFinding=false`.

The destination lookup still examines downstream graph connectivity. “Local decision” does not mean the graph search ignores the rest of the network; it means the physical result is the exit of the current switcher, not a command to throw every switch along a train-owned route.

`parseDirectionStatements()` supplies implicit left/right for rows without a direction prefix. `StatementTag` is the low-priority fallback matcher for ordinary tag text; `StatementDestination` uses `d@...` for named destination conditions. TCF supports these bounded forms plus the earlier explicit `tag = ...` / `destination = ...` extensions. Counters, arbitrary statement combinations, from/to clauses are not implemented; same-facing extra text signs support explicitly directed bounded statements. Switcher forward/backward follow modern TC sign-facing semantics; station forward/backward retain TC station legacy incoming-motion semantics.

## Discovery and prediction

`SwitcherLogic.route()` handles constant statements during graph discovery; `selectStatement(true, false)` defers when a train-dependent statement occurs. Otherwise the rail is marked switchable and potential connections are explored. `predict()` separately predicts the train's forthcoming selection. This is distinct from physically throwing all downstream points.

TCF Lite keeps immutable directed rail snapshots and asynchronous searches, with a cache keyed by the current switcher, incoming face, destination and graph revision. Runtime receives only a `Connection` for that switcher. A following switcher is queried independently. Physical actuation is restricted to the approaching switcher, with a short per-passage lock. Undecided junctions bound action lookahead so an old branch cannot prematurely claim a station beyond it. TCF currently discovers constant branch restrictions for always-on switcher clauses; power-dependent clauses remain live decisions. It does not implement all TC prediction/custom-rail behavior.

## Destroy signs

`SignActionDestroy.execute()` destroys the arriving train/cart on the relevant powered enter or redstone event. It does not override `route()`, `isRailSwitcher()`, `getRailDestinationName()` or `isPathFindingBlocked()`. The default `SignAction.route()` therefore neither creates a path node nor blocks discovery for this sign.

Consequently, a graph may find a destination beyond an active `destroy` sign even though a real train will be destroyed before reaching that destination. TCF follows that distinction: destroy is transparent to graph discovery and does not impose a predicted movement boundary, but still executes when the real train enters. The canonical sign keyword is `destroy`.

## Local sources

- `signactions/SignActionSwitcher.java`: `parseDirectionStatements`, `SwitcherLogic.run`, `handlePathFinding`, `selectStatement`, `route`, `predict`.
- `pathfinding/PathNode.java`: `findConnection`; `pathfinding/PathConnection.java`: local `junctionName` plus destination/distance.
- `signactions/SignActionDestroy.java`: powered enter/redstone destruction.
- `signactions/SignAction.java`: default routing and default nonblocking behavior.
- `statements/StatementTag.java`, `statements/StatementDestination.java`, `DirectionStatement.java`, `Direction.java`.

See `VALIDATION.md` for executable and real-cart checks. The local TC MIT notice is retained in the plugin resources.

## Operating signs audit (0.1.6)

The audit now also covers station/StationConfig, launcher/LaunchFunction, spawn/TrainSpawnPattern, destination route cursors, announce, eject and railway property aliases. Exact scope and examples are in [SIGN_COMPATIBILITY.md](SIGN_COMPATIBILITY.md). The pure mathematical LaunchFunction is adapted with the original MIT notice; entity/world ownership remains STF-TC.
