package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class AutoWebEngine {
    private static Player pending;
    private static int wait, phase, oldSlot = -1;
    private static float oldYaw, oldPitch, targetYaw, targetPitch;
    private static BlockHitResult savedHit;
    private static int savedWebSlot = -1;

    private AutoWebEngine() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(AutoWebEngine::tick); }

    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!AutoWebConfig.enabled || mc.player == null || mc.level == null || target == null
                || target == mc.player || !target.isAlive()) return;
        if (cobwebSlot(mc.player) < 0) return;
        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) return;
        pending = target;
        wait = AutoWebConfig.delayTicks;
        phase = 0;
        System.out.println("[MOLEFIGHT][HitWeb] target selected");
    }

    private static int cobwebSlot(Player p) {
        for (int i = 0; i < 9; i++)
            if (p.getInventory().getItem(i).is(Items.COBWEB)) return i;
        return -1;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) { clear(); return; }
        if (phase == 3) { restoreView(mc); return; }
        if (pending == null || mc.gui.screen() != null) return;
        if (wait > 0) { wait--; return; }
        if (phase == 0) prepare(mc);
        else if (phase == 1) aimAndPlace(mc);
    }

    private record Candidate(BlockPos pos, BlockHitResult hit) {}

    private static void prepare(Minecraft mc) {
        LocalPlayer p = mc.player;
        Player t = pending;
        if (t == null || !t.isAlive() || p.distanceTo(t) > AutoWebConfig.range) { clear(); return; }
        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, t)) { clear(); return; }
        savedWebSlot = cobwebSlot(p);
        if (savedWebSlot < 0) { clear(); return; }

        BlockPos feet = BlockPos.containing(t.getX(), t.getBoundingBox().minY + 0.01, t.getZ());
        BlockPos head = BlockPos.containing(t.getX(), t.getEyeY(), t.getZ());
        Candidate candidate = null;
        if (AutoWebConfig.smartWebPlacement) {
            if (AutoWebConfig.headWebPriority && AutoWebConfig.headWebDetection)
                candidate = findCandidate(mc.level, head);
            if (candidate == null && AutoWebConfig.feetWebFallback)
                candidate = findCandidate(mc.level, feet);
        } else {
            candidate = findCandidate(mc.level,
                    AutoWebConfig.placement == AutoWebConfig.Placement.HEAD ? head : feet);
        }
        if (candidate == null && AutoWebConfig.alternativePositionSearch) {
            BlockPos base = AutoWebConfig.smartWebPlacement ? feet
                    : (AutoWebConfig.placement == AutoWebConfig.Placement.HEAD ? head : feet);
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                candidate = findCandidate(mc.level, base.relative(d));
                if (candidate != null) break;
            }
        }
        if (candidate == null) { log("no valid placement position"); clear(); return; }

        savedHit = candidate.hit();
        BlockPos placement = candidate.pos();
        System.out.println("[MOLEFIGHT][HitWeb] placement position selected: " + placement);
        Vec3 hit = savedHit.getLocation();
        double dx = hit.x - p.getX(), dy = hit.y - p.getEyeY(), dz = hit.z - p.getZ();
        targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        oldYaw = p.getYRot();
        oldPitch = p.getXRot();
        oldSlot = p.getInventory().getSelectedSlot();
        p.getInventory().setSelectedSlot(savedWebSlot);
        phase = 1;
        log("rotation started");
    }

    private static Candidate findCandidate(Level level, BlockPos pos) {
        if (AutoWebConfig.invalidPlacementProtection) {
            if (!WebPlacementSafety.isReplaceableAndDry(level, pos)) return null;
        } else if (!level.getBlockState(pos).canBeReplaced()) return null;
        if (AutoWebConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(level, pos)) return null;
        if (AutoWebConfig.waterDetection && WebPlacementSafety.isWet(level, pos)) return null;

        BlockPos below = pos.below();
        if (level.getBlockState(below).isSolid()) {
            Vec3 hit = Vec3.atCenterOf(below).add(0, 0.5, 0);
            return new Candidate(pos, new BlockHitResult(hit, Direction.UP, below, false));
        }
        if (AutoWebConfig.wallAwarePlacement) {
            for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos support = pos.relative(direction);
                if (!level.getBlockState(support).isSolid()) continue;
                Vec3 hit = Vec3.atCenterOf(support).add(
                        direction.getOpposite().getStepX() * 0.5,
                        direction.getOpposite().getStepY() * 0.5,
                        direction.getOpposite().getStepZ() * 0.5);
                return new Candidate(pos, new BlockHitResult(hit, direction.getOpposite(), support, false));
            }
        }
        return null;
    }

    private static void aimAndPlace(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || savedHit == null || pending == null || !pending.isAlive()
                || p.distanceTo(pending) > AutoWebConfig.range) { log("cancelled: target invalid"); clear(); return; }

        BlockPos placementPos = savedHit.getBlockPos().relative(savedHit.getDirection());
        if (!placementStillValid(mc, placementPos)) { log("cancelled: placement invalid"); clear(); return; }

        if (AutoWebConfig.visibleAim) {
            if (!VisibleCameraRotation.rotateToward(p, targetYaw, targetPitch,
                    AutoWebConfig.rotationSpeed, AutoWebConfig.smoothRotation)) return;
        } else if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)) {
            log("cancelled: visible aim disabled and camera not aligned");
            clear();
            return;
        }

        if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)) return;
        if (!isActualCrosshairAligned(mc)) return;
        if (!placementStillValid(mc, placementPos)) { log("cancelled: position changed during aim"); clear(); return; }
        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, pending)) {
            log("cancelled: target already trapped"); clear(); return;
        }

        BlockHitResult actualHit = (BlockHitResult) mc.hitResult;
        log("aim validated; placement attempted");
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, actualHit);
        boolean predictedPlaced = WebPlacementSafety.isCobweb(mc.level, placementPos);
        log(predictedPlaced ? "placement confirmed locally" : "placement not confirmed locally");
        pending = null;
        savedHit = null;
        if (AutoWebConfig.restorePreviousView) phase = 3;
        else {
            if (oldSlot >= 0) p.getInventory().setSelectedSlot(oldSlot);
            phase = 0;
            oldSlot = -1;
        }
    }

    private static boolean isActualCrosshairAligned(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult actual) || actual.getType() != HitResult.Type.BLOCK)
            return false;
        return actual.getBlockPos().equals(savedHit.getBlockPos())
                && actual.getDirection() == savedHit.getDirection()
                && actual.getLocation().distanceTo(savedHit.getLocation()) <= 0.35;
    }

    private static boolean placementStillValid(Minecraft mc, BlockPos pos) {
        if (AutoWebConfig.invalidPlacementProtection
                && !WebPlacementSafety.isReplaceableAndDry(mc.level, pos)) return false;
        if (!mc.level.getBlockState(pos).canBeReplaced()) return false;
        if (AutoWebConfig.waterDetection && WebPlacementSafety.isWet(mc.level, pos)) return false;
        return !AutoWebConfig.existingCobwebDetection || !WebPlacementSafety.isCobweb(mc.level, pos);
    }

    private static void restoreView(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) { clear(); return; }
        if (oldSlot >= 0 && oldSlot < 9) p.getInventory().setSelectedSlot(oldSlot);
        if (!VisibleCameraRotation.rotateToward(p, oldYaw, oldPitch, AutoWebConfig.rotationSpeed, true)) return;
        oldSlot = -1;
        phase = 0;
    }

    private static void log(String message) { System.out.println("[MOLEFIGHT][HitWeb] " + message); }
    private static void clear() {
        pending = null;
        savedHit = null;
        phase = 0;
        wait = 0;
        savedWebSlot = -1;
    }
}
