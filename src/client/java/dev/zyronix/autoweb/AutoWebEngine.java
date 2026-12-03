package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class AutoWebEngine {
    private static Player pending;
    private static int wait;
    private static int restore;
    private static int oldSlot = -1;
    private static float oldYaw, oldPitch;

    private AutoWebEngine() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AutoWebEngine::tick);
    }

    /** Called only by the post-attack hook. It never scans for nearby targets. */
    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!AutoWebConfig.enabled || mc.player == null || target == null || target == mc.player || !target.isAlive()) return;
        if (cobwebSlot(mc.player) < 0) return;
        pending = target;
        wait = AutoWebConfig.delayTicks;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            pending = null;
            return;
        }
        if (restore > 0 && --restore == 0) restore(mc);
        if (pending == null || mc.gui.screen() != null) return;
        if (wait-- > 0) return;
        Player target = pending;
        pending = null;
        place(mc, target);
    }

    private static int cobwebSlot(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.COBWEB)) return slot;
        }
        return -1;
    }

    private static void place(Minecraft mc, Player target) {
        LocalPlayer player = mc.player;
        if (player == null || !target.isAlive() || player.distanceTo(target) > AutoWebConfig.range) return;

        int slot = cobwebSlot(player);
        if (slot < 0) return;

        BlockPos placePos = BlockPos.containing(
            target.getX(),
            AutoWebConfig.placement == AutoWebConfig.Placement.FEET
                ? target.getBoundingBox().minY + 0.01 : target.getEyeY(),
            target.getZ()
        );
        BlockPos support = placePos.below();
        if (!mc.level.getBlockState(placePos).canBeReplaced() || mc.level.getBlockState(support).isAir()) return;

        oldSlot = player.getInventory().getSelectedSlot();
        oldYaw = player.getYRot();
        oldPitch = player.getXRot();

        Vec3 hitPoint = Vec3.atCenterOf(support).add(0, 0.5, 0);
        Vec3 delta = hitPoint.subtract(player.getEyePosition());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));

        player.getInventory().setSelectedSlot(slot);
        player.setYRot(yaw);
        player.setXRot(pitch);

        BlockHitResult hit = new BlockHitResult(hitPoint, Direction.UP, support, false);
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        restore = AutoWebConfig.rotation == AutoWebConfig.Rotation.VISIBLE ? 2 : 1;
    }

    private static void restore(Minecraft mc) {
        if (mc.player != null) {
            if (oldSlot >= 0 && oldSlot < 9) mc.player.getInventory().setSelectedSlot(oldSlot);
            mc.player.setYRot(oldYaw);
            mc.player.setXRot(oldPitch);
        }
        oldSlot = -1;
    }
}
