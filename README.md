# MOLEFIGHT (Minecraft 26.2)

Fabric client mod for two inventory-selected combat placement modes. Press **F4** to open settings.

## Combat behaviour

- One shared enable switch controls both placement engines.
- If a pressure plate is present in hotbar slots 1–9, the controller selects **PlateWeb only**.
- If no pressure plate is present, the controller selects **HitWeb only**.
- The selected engine still requires its own placement items; missing cobwebs or pressure plates cause a safe no-op.
- HitWeb prioritizes a valid visible HeadWeb placement and uses FeetWeb only as fallback.
- PlateWeb waits for client-observed target health/absorption loss or a newly advanced hurt-time state before beginning its sequence.
- Camera movement is visible only. No silent or packet-only rotation is implemented.
- TriggerBot and ShieldBreaker are not registered as active modules.

## Hit confirmation limitation

The confirmation is inferred from client-observed target health/absorption or hurt-time changes after the attack hook. It is not an authoritative server acknowledgement and must be tested on the intended server and Minecraft version.

## Build

Use Java 25 and Gradle 9.6.1:

```sh
gradle --no-daemon clean build
```

The mod targets Fabric for Minecraft 26.2. Compilation does not replace in-game testing of hit timing, raycast geometry, placement acceptance, or camera restoration.
