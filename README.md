# MOLEFIGHT (Minecraft 26.2)

Fabric client mod for two inventory-selected combat placement modes. Press **F4** to open settings.

## Combat behaviour

- One shared enable switch controls both placement engines.
- If a pressure plate is present in hotbar slots 1–9, the controller selects **PlateWeb only**.
- If no pressure plate is present, the controller selects **HitWeb only**.
- The selected engine still requires its own placement items; missing cobwebs or pressure plates cause a safe no-op.
- HitWeb prioritizes a valid visible HeadWeb placement and uses FeetWeb only as fallback.
- Both modes wait for a server damage-event packet whose damaged entity, causing entity, and direct entity match the captured target and local player. This confirms a direct melee hit rather than an unrelated hurt animation or projectile. Sword and axe attacks are accepted. A newer attack on a different target replaces an older unconfirmed target.
- Camera movement is visible only. No silent or packet-only rotation is implemented.
- TriggerBot and ShieldBreaker are not registered as active modules.

## Server confirmation

Combat activation uses Minecraft's server damage-event packet and requires both the causing and direct entity IDs to identify the local player. Block placement advances only after an inbound server block update confirms the expected cobweb or pressure plate at the exact position. If the server does not send a matching update, the sequence fails closed rather than treating client-side prediction as success. Test on the intended server and Minecraft version.

## Build

Use Java 25 and Gradle 9.6.1:

```sh
gradle --no-daemon clean build
```

The mod targets Fabric for Minecraft 26.2. Compilation does not replace in-game testing of hit timing, raycast geometry, placement acceptance, or camera restoration.
