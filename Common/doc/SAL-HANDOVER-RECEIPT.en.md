# Depot handover receipt race · 2026-11-28

**[FIXED · SAL 0.9.2 · 2026-11-28]** Displayed consent codes survive missing/stale/temporarily unknown-body polls within the original30s deadline; clicking still requires fresh complete standstill proof. Real movement, leaving the position, lease or protection changes cancel. Preserve the original nearby berth while valid. Errors and /sal info distinguish expiry/replacement/movement/lease and show remaining time without exposing codes. Includes0.9.1 receipt-race fixes. Unissued stop timers may reset; issued tokens retain no authority. Current manual-driver, body, TIMS, position and lease checks still precede confirmation. Original-berth geometry uncertainty suspends instead of selecting another berth. [Details / 详细规则](../../SkyATO-Lite/TEST.zh.md)

**[FIXED · SAL 0.9.1]** Compatible: STA2.10.0 / STF5.1.6 / STCS4.4.0 / PCC2.7.0. No sign rebuild or ledger reset is required.

Confirmed depot handover could disappear between separate receipt and manual-driver snapshots: release occurred after receipt polling but before absence cleanup. The following receipt then had no confirmation to match. A poll timestamp older than a newly published receipt could also reject it after prematurely deleting consent.

~~Every missing eligible driver immediately deletes confirmed consent.~~ Confirmed consent now survives a bounded polling interval while awaiting the original train/driver/lease's explicit release receipt. ~~Unconfirmed offers still cancel on absence.~~ Since0.9.2, issued codes survive temporary absence to the original deadline; unissued timers may cancel. Absence, disconnect and seat loss never authorize transfer.

The poll reads drivers before receipts and obtains its validation clock afterward. Future-dated receipts are not marked consumed. Old, pre-consent and foreign-lease receipts cannot delete new consent. Only a matching fresh receipt consumes consent once. An older driver snapshot cannot re-add manual reservation after successful PARKED installation.

The driver must still release within30seconds after confirmation. Polling grace permits delivery of a receipt generated before that deadline; it extends neither the operation deadline nor the1500ms receipt freshness limit. Movement, position/lease changes, TIMS, independent TR/PT and other commit gates remain. STF still atomically rechecks the explicit release receipt and full stopped body before enabling active and installing SAL standby.

Consent already lost by the older version cannot be silently reconstructed. Update, stop at the depot and repeat /st drive → /sal handover → /sal handover <new six-digit code> → /st release. Expect SAL's explicit completion message and PARKED. STF's ordinary driver-release message alone is not handover success.

/sal info now includes runtime-only handover progress: awaiting explicit receipt, PARKED success or rejection/expired receipt. The diagnostic is not persisted authorization.

Regression covers interleaved snapshots, future clocks, old/foreign receipts, one-shot use, deadline-edge delivery, stale receipts, movement and lease fences. No Minecraft test-server startup or production operation.

[中文](SAL-HANDOVER-RECEIPT.md)
