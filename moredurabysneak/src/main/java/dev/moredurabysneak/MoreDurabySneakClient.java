package dev.moredurabysneak;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.world.phys.EntityHitResult;

/** Local-only target-detection test; it never automates attacks. */
public final class MoreDurabySneakClient implements ClientModInitializer {
    private boolean wasAimingAtEntity;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Multiplayer and menus are intentionally excluded.
            if (client == null || !client.hasSingleplayerServer()
                    || client.player == null || client.level == null) {
                wasAimingAtEntity = false;
                return;
            }

            boolean aimingAtEntity = client.hitResult instanceof EntityHitResult;
            if (aimingAtEntity && !wasAimingAtEntity) {
                client.player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("[moredurabysneak] Local target detected"), true);
            }
            wasAimingAtEntity = aimingAtEntity;
        });
    }
}
