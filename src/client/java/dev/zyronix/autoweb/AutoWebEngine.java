package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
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

    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(AutoWebEngine::tick); }

    /** Called only by the post-attack hook. It never scans for nearby targets. */
    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || target == null || target == mc.player || !target.isAlive()) return;
        int slot = cobwebSlot(mc.player);
        if (slot < 0) return; // Absolutely no action without a hotbar cobweb.
        pending = target;
        wait = AutoWebConfig.delayTicks;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) { pending = null; return; }
        if (restore > 0 && --restore == 0) restore(mc);
        if (pending == null || mc.screen != null) return;
        if (wait-- > 0) return;
        Player target = pending;
        pending = null;
        place(mc, target);
    }

    private static int cobwebSlot(Player p) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(Items.COBWEB)) return i;
        return -1;
    }

    private static void place(Minecraft mc, Player target) {
        Player p = mc.player;
        if (p == null || !target.isAlive() || p.distanceTo(target) > AutoWebConfig.range) return;
        int slot = cobwebSlot(p);
        if (slot < 0) return;

        BlockPos targetPos = BlockPos.containing(target.getX(),
            AutoWebConfig.placement == AutoWebConfig.Placement.FEET ? target.getBoundingBox().minY + 0.01 : target.getEyeY(),
            target.getZ());
        BlockPos placePos = targetPos;
        BlockPos support = placePos.below();
        if (!mc.level.getBlockState(placePos).canBeReplaced() || mc.level.getBlockState(support).isAir()) return;

        oldSlot = p.getInventory().getSelectedSlot();
        oldYaw = p.getYRot();
        oldPitch = p.getXRot();
        Vec3 point = Vec3.atCenterOf(support).add(0, 1, 0);
        Vec3 delta = point.subtract(p.getEyePosition());
        double h = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y, h));

        p.getInventory().setSelectedSlot(slot);
        p.setYRot(yaw);
        p.setXRot(pitch);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false);
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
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
