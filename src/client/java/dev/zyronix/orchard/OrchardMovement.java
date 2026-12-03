package dev.zyronix.orchard;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * First behaviour port for movement modules.
 *
 * Keep Sprint is deliberately input-driven: it only restores sprint while the
 * user is actively holding the vanilla sprint + forward controls, is grounded,
 * is not sneaking, and has enough hunger. It does not send packets or alter
 * server-side movement rules.
 */
public final class OrchardMovement {
    private OrchardMovement() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(OrchardMovement::tick);
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.screen != null) return;

        OrchardModules.Module keepSprint = OrchardModules.find("Keep Sprint");
        if (keepSprint == null || !keepSprint.enabled()) return;

        var player = client.player;
        boolean sprintRequested = client.options.keySprint.isDown()
            && client.options.keyUp.isDown()
            && !client.options.keyShift.isDown()
            && player.onGround()
            && player.getFoodData().getFoodLevel() > 6;

        if (sprintRequested && !player.isSprinting()) {
            player.setSprinting(true);
        }
    }
}
