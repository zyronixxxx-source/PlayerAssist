# MOLEFIGHT (Minecraft 26.2)

Fabric client mod for two inventory-selected combat placement modes. Press **F4** to open settings.

## Combat behaviour

- One shared enable switch controls both placement engines.
- If a pressure plate is present in hotbar slots 1–9, the controller selects **PlateWeb only**.
- If no pressure plate is present, the controller selects **HitWeb only**.
- The selected engine still requires its own placement items; missing cobwebs or pressure plates cause a safe no-op.
- HitWeb prioritizes a valid visible HeadWeb placement and uses FeetWeb only as fallback.
- Both modes wait for the captured target's replicated hurt-animation event (entity status 2) before beginning their sequence. Sword and axe attacks are accepted. A newer attack on a different target replaces an older unconfirmed target.
- Camera movement is visible only. No silent or packet-only rotation is implemented.
- TriggerBot and ShieldBreaker are not registered as active modules.

## Hit confirmation limitation

The confirmation uses the server-replicated hurt-animation event for the captured target. It is stronger than a local swing/click check, but it is not proof that a particular attacker's hit was accepted by every server implementation. Test on the intended server and Minecraft version.

## Build

Use Java 25 and Gradle 9.6.1:

```sh
gradle --no-daemon clean build
```

The mod targets Fabric for Minecraft 26.2. Compilation does not replace in-game testing of hit timing, raycast geometry, placement acceptance, or camera restoration.
