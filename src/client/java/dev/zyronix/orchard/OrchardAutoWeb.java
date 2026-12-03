package dev.zyronix.orchard;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Visible-rotation AutoWeb prototype.
 *
 * Triggers on a fresh attack-button press while the crosshair is over another
 * player. It selects a cobweb from hotbar slots 1-9, aims at the target's feet,
 * attempts a normal block interaction on the supporting block, then restores
 * the previous slot and view rotation. Server reach/line-of-sight and block
 * placement rules still apply.
 *
 * Silent rotation and head placement are intentionally not claimed here.
 */
public final class OrchardAutoWeb {
    private static boolean wasAttackDown;
    private static Player queuedTarget;
    private static int queuedTicks;
    private static int restoreTicks;
    private static int previousSlot = -1;
    private static float previousYaw;
    private static float previousPitch;

    private OrchardAutoWeb() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(OrchardAutoWeb::tick);
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            clearPending();
            wasAttackDown = false;
            return;
        }

        if (restoreTicks > 0) {
            restoreTicks--;
            if (restoreTicks == 0) restore(client);
        }

        boolean attackDown = client.options.keyAttack.isDown();
        boolean pressed = attackDown && !wasAttackDown;
        wasAttackDown = attackDown;

        OrchardModules.Module module = OrchardModules.find("Auto Web");
        if (module == null || !module.enabled() || client.screen != null) {
            queuedTarget = null;
            queuedTicks = 0;
            return;
        }

        if (pressed && restoreTicks == 0 && queuedTarget == null
                && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof Player target
                && target != client.player
                && target.isAlive()
                && client.player.distanceTo(target) <= 4.5) {
            queuedTarget = target;
            queuedTicks = 1;
        }

        if (queuedTarget != null) {
            if (queuedTicks > 0) {
                queuedTicks--;
                return;
            }
            Player target = queuedTarget;
            queuedTarget = null;
            placeWeb(client, target);
        }
    }

    private static void placeWeb(Minecraft client, Player target) {
        var player = client.player;
        if (player == null || !target.isAlive() || player.distanceTo(target) > 4.5) return;

        int cobwebSlot = findCobweb(player);
        if (cobwebSlot < 0) return;

        BlockPos feetPos = BlockPos.containing(
            target.getX(), target.getBoundingBox().minY + 0.01, target.getZ()
        );
        BlockPos supportPos = feetPos.below();
        if (!client.level.getBlockState(feetPos).canBeReplaced()) return;
        if (client.level.getBlockState(supportPos).isAir()) return;

        previousSlot = player.getInventory().getSelectedSlot();
        previousYaw = player.getYRot();
        previousPitch = player.getXRot();

        Vec3 aimPoint = Vec3.atCenterOf(supportPos).add(0.0, 1.0, 0.0);
        Vec3 eye = player.getEyePosition();
        Vec3 delta = aimPoint.subtract(eye);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));

        player.getInventory().setSelectedSlot(cobwebSlot);
        player.setYRot(yaw);
        player.setXRot(pitch);

        BlockHitResult hit = new BlockHitResult(
            Vec3.atCenterOf(supportPos).add(0.0, 0.5, 0.0),
            Direction.UP,
            supportPos,
            false
        );
        client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        restoreTicks = 2;
    }

    private static int findCobweb(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.COBWEB)) return slot;
        }
        return -1;
    }

    private static void restore(Minecraft client) {
        if (client.player != null) {
            if (previousSlot >= 0 && previousSlot < 9) {
                client.player.getInventory().setSelectedSlot(previousSlot);
            }
            client.player.setYRot(previousYaw);
            client.player.setXRot(previousPitch);
        }
        previousSlot = -1;
    }

    private static void clearPending() {
        queuedTarget = null;
        queuedTicks = 0;
        restoreTicks = 0;
        previousSlot = -1;
    }
}
