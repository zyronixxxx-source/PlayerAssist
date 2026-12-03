# AutoWeb (Minecraft 26.2)

Standalone Fabric client mod. Press **F4** for settings.

- Trigger is attack-hit hook only; no proximity trigger and no hold-to-place.
- Searches only hotbar slots 1–9; does nothing when no cobweb is present.
- Settings: Feet/Head placement, Visible/Silent rotation mode, delay, range.
- Config stored at `config/autoweb.properties`.

Build with Java 25 and Gradle 9.6.1: `gradle clean build`.

Note: the initial implementation is a prototype. Actual successful hit confirmation is client-side attack-hook based; server acceptance, placement geometry, and silent/replay rotation require in-game verification. The Silent option currently uses a short local rotation window and is not yet a packet-silent implementation.


Combined Hit Web build: F4 opens a black two-module menu for Hit Web and Pressure Plate Hit Web. Default toggles: G and H.

Build retry after updating 26.2 input-event handling.

Module toggle keys can be cycled in each module's settings page (G/J/K key codes).
