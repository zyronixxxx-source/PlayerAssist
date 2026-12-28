# WebMaster (Minecraft 26.2, Fabric, client-side)

**F4** opens the ClickGUI. **F6** toggles HitWeb. Left-click the HitWeb card to toggle it; right-click it (or press +) for settings.
HitWeb starts disabled. Settings are saved to `config/webmaster.json`.

Automated aim and placement is against the rules of most multiplayer servers. Use it in your own
worlds or where it is allowed.

## Status

The project builds with GitHub Actions. The physics and rotation code (`sim/`) has tests;
in-game behaviour has not been tested by the author.

## Build

* PC: install JDK 25, run `./gradlew build`, take `build/libs/webmaster-1.0.0.jar`.
* Phone: create a GitHub repository, upload these files (keep the folders), and make sure
  `.github/workflows/build.yml` exists (some uploaders skip hidden folders; create it by hand).
  Open Actions, wait for the build, download the `WebMaster-jar` artifact.

Put the jar in `mods/` with Fabric Loader and Fabric API for 26.2.

## How a hit is processed

1. `AttackEntityCallback` fires before the attack packet. Guards: cobweb in hotbar, target not
   invulnerable, already in a cobweb, blocking, swimming, riding or gliding.
2. Base knockback 0.4 away from you, plus 0.5 for a charged sprint hit and 0.5 per Knockback level
   along your yaw. Netherite resistance is subtracted.
3. `Ballistics.simulate` steps gravity 0.08, vertical drag 0.98, horizontal drag 0.91 (x block
   friction while grounded), with voxel collision.
4. `PlacementPlanner` picks the landing cell, or a reachable cell on the flight path, plus a
   visible face to click.
5. At each tick start: if your current rotation hits that face, swap and use; otherwise rotate.
   Placing therefore happens at least one tick after the server has the new rotation.
6. Each server position update refits the launch velocity (least squares) and re-simulates from
   that position. The fitted knockback strength is remembered for the next hit until restart.

## 26.x names used

| Older | 26.2 |
|---|---|
| `GuiGraphics`, `render` | `GuiGraphicsExtractor`, `extractRenderState` |
| `drawString` | `text` |
| `mouseClicked(double,double,int)` | `mouseClicked(MouseButtonEvent, boolean)` |
| `keyPressed(int,int,int)` | `keyPressed(KeyEvent)` |
| `KeyBindingHelper` | `KeyMappingHelper`, `KeyMapping.Category` |
| `ResourceLocation` | `Identifier` |
| `client.setScreen`, `client.screen` | `client.gui.setScreen`, `client.gui.screen()` |
| `options.hideGui` | `client.gui.hud.isHidden()` |

No mappings or remapping: 26.x ships unobfuscated names.

Least certain calls (check these first if the build fails): `getPositionCodec().getBase()`,
`Shapes.collide`, `EnchantmentHelper.getItemEnchantmentLevel`, `level.getMinY()`, `player.mayUseItemAt`.

## Testing hit-to-web timing

1. Flat creative superflat world, "Also target mobs" on, **Debug** on. Switch to survival,
   put cobweb in the hotbar, and hit a cow or zombie.
2. White sparks mark the chosen block, crit particles the predicted path.
3. The top-left line reads `placed at X Y Z after Nt`. A grounded, non-sprint hit flies about
   10 ticks, so N should be below that plus your ping in ticks (ping / 50).
4. Slow it down with `/tick rate 5` to watch each step (`/tick rate 20` to reset).
5. For real players, open to LAN or run a local server with a second account.

| Symptom | Change |
|---|---|
| Web lands short of the target | raise Knockback scale |
| Web lands past the target | lower Knockback scale |
| Places too late | raise Rotation speed, lower Smoothness |
| "hit not confirmed" | you hit during invulnerability, or very high ping |
| "no reachable placement" | landing is over 4.5 blocks away or has no block to click |
