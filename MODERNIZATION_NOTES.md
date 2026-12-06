# MOLEFIGHT modernization notes

Target: Minecraft Java 26.2, Fabric, Java 25.

This branch focuses the active client on Auto HitWeb and Auto PlateWeb.

## Changes in this pass

- Added exclusive ownership to the shared visible camera controller so the two placement engines cannot rotate the camera against each other.
- Made PlateWeb a strict staged flow: aim at support, place pressure plate, confirm pressure plate, calculate a fresh top-face aim, aim again, place cobweb, confirm cobweb.
- Corrected the PlateWeb cobweb hit point to the actual pressure-plate top surface (0.0625 block units above its base), rather than the full-block top.
- Added cancellation cleanup that restores the previous hotbar slot and, when enabled, the previous camera view.
- Added sword-and-axe activation gates and target range checks to both placement modes.
- Reduced the active MOLEFIGHT dashboard to Auto HitWeb and Auto PlateWeb; legacy TriggerBot and ShieldBreaker engines are no longer registered.

## Verification

GitHub Actions compiles the project. A successful build verifies source compilation and packaging only; live in-game placement and rotation still require testing in Minecraft 26.2.

## Server-authoritative confirmation audit

- Replaced the legacy entity-status hurt hook with the Minecraft 26.2 damage-event packet. Dispatch requires the captured target ID and both direct/cause entity IDs to match the local player.
- HitWeb and PlateWeb now wait for inbound server block-update packets (single-block or section updates) before marking placements confirmed or advancing the PlateWeb sequence.
- Missing or rejected server confirmations fail closed; local client prediction alone is not accepted as proof.
