package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Attack-triggered cobweb placement.
 *
 * The engine deliberately separates planning, visible aiming, placement and
 * server-state confirmation. A placement is never attempted from a planned
 * rotation alone: the live crosshair must hit the exact planned support face.
 */
public final class AutoWebEngine {
    private static final int IDLE = 0;
    private static final int AIMING = 1;
    private static final int CONFIRMING = 2;
    private static final int RESTORING = 3;
    private static final int CONFIRMATION_TIMEOUT_TICKS = 20;
    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private static Player pending;
    private static int phase = IDLE;
    private static int waitTicks;
    private static int confirmationTicks;
    private static int oldSlot = -1;
    private static int webSlot = -1;
    private static boolean viewCaptured;
    private static float oldYaw, oldPitch, targetYaw, targetPitch;
    private static BlockHitResult plannedHit;
    private static BlockPos plannedPlacement;
    private static BlockPos plannedFeetCell;
    private static BlockPos plannedHeadCell;
    private static boolean serverPlacementConfirmed;
    private static boolean serverPlacementRejected;

    private AutoWebEngine() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AutoWebEngine::tick);
    }

    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!AutoWebConfig.enabled || mc.player == null || mc.level == null
                || target == null || target == mc.player || !target.isAlive()
                || !CombatModeController.isMeleeWeapon(mc.player.getMainHandItem())) return;
        if (phase != IDLE || pending != null) return;
        if (mc.player.distanceTo(target) > AutoWebConfig.range) return;
        if (cobwebSlot(mc.player) < 0) return;
        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) return;

        pending = target;
        // Combat HitWeb must start in the very first client tick after the hit.
        // Never spend the opponent's escape window on a configurable placement delay.
        waitTicks = 0;
        phase = IDLE;
        log("target acquired; zero-delay combat placement armed");
    }

    private static int cobwebSlot(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.COBWEB)) return slot;
        }
        return -1;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            resetWithoutPlayer();
            return;
        }

        if (phase == RESTORING) {
            restoreView(mc);
            return;
        }

        if (!AutoWebConfig.enabled || mc.gui.screen() != null) {
            if (pending != null || phase != IDLE) finish(mc, "cancelled: module disabled or screen opened");
            return;
        }

        if (phase == CONFIRMING) {
            confirmPlacement(mc);
            return;
        }

        if (pending == null) return;
        if (!pending.isAlive() || pending.isRemoved()
                || mc.player.distanceTo(pending) > AutoWebConfig.range) {
            finish(mc, "cancelled: target invalid or out of range");
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (phase == IDLE) prepare(mc);
        else if (phase == AIMING) aimAndPlace(mc);
    }

    private record Candidate(BlockPos placement, BlockHitResult supportHit) {}

    private static void prepare(Minecraft mc) {
        // Wait for PlateWeb to release the shared camera instead of fighting it.
        if (!VisibleCameraRotation.acquire("hitweb")) return;
        LocalPlayer player = mc.player;
        Player target = pending;
        if (target == null || !target.isAlive()) {
            finish(mc, "cancelled: target unavailable");
            return;
        }

        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) {
            finish(mc, "cancelled: target already webbed");
            return;
        }

        webSlot = cobwebSlot(player);
        if (webSlot < 0) {
            finish(mc, "cancelled: no cobweb in hotbar");
            return;
        }

        oldSlot = player.getInventory().getSelectedSlot();
        oldYaw = player.getYRot();
        oldPitch = player.getXRot();
        viewCaptured = true;

        if (!replan(mc, true)) {
            finish(mc, "cancelled: no valid head/feet placement");
            return;
        }

        if (!HotbarLeaseManager.acquire(player, "hitweb", webSlot, 0)
                || !HotbarLeaseManager.ownsAndReady(player, "hitweb", webSlot)
                || !player.getMainHandItem().is(Items.COBWEB)) {
            finish(mc, "cancelled: cobweb slot selection failed");
            return;
        }

        phase = AIMING;
        log("plan locked; visible aim started");
    }

    /**
     * Head-first smart placement. Head placement is selected only when the
     * target's head cell has a replaceable, dry space and a valid support face.
     * Otherwise feet placement is tried, followed by optional side positions.
     */
    private static boolean replan(Minecraft mc, boolean initial) {
        Player target = pending;
        if (target == null) return false;

        BlockPos feet = BlockPos.containing(
                target.getX(), target.getBoundingBox().minY + 0.05, target.getZ());
        BlockPos head = BlockPos.containing(
                target.getX(), target.getBoundingBox().maxY - 0.05, target.getZ());

        Candidate candidate = chooseCandidate(mc.level, mc.player, feet, head);
        if (candidate == null) return false;

        plannedFeetCell = feet;
        plannedHeadCell = head;
        plannedPlacement = candidate.placement();
        plannedHit = candidate.supportHit();
        updateAim(playerOf(mc), plannedHit);
        if (!initial) log("target moved; placement plan refreshed");
        return true;
    }

    private static Candidate chooseCandidate(Level level, LocalPlayer player, BlockPos feet, BlockPos head) {
        Candidate candidate = null;
        BlockPos base = feet;

        if (AutoWebConfig.smartWebPlacement) {
            if (AutoWebConfig.headWebPriority && AutoWebConfig.headWebDetection) {
                candidate = findCandidate(level, player, head);
                if (candidate != null) base = head;
            }
            if (candidate == null && AutoWebConfig.feetWebFallback) {
                candidate = findCandidate(level, player, feet);
                if (candidate != null) base = feet;
            }
        } else {
            base = AutoWebConfig.placement == AutoWebConfig.Placement.HEAD ? head : feet;
            candidate = findCandidate(level, player, base);
        }

        if (candidate == null && AutoWebConfig.alternativePositionSearch) {
            for (Direction direction : HORIZONTAL) {
                Candidate option = findCandidate(level, player, base.relative(direction));
                if (option != null && (candidate == null
                        || candidateScore(player, option) < candidateScore(player, candidate))) {
                    candidate = option;
                }
            }
        }
        return candidate;
    }

    /**
     * Pick the support face closest to the player's current viewing direction.
     * The previous fixed NORTH/SOUTH/EAST/WEST first-match search could choose
     * a wall on the far side of the target, making the camera turn away from
     * the placement the player was trying to make.
     */
    private static Candidate findCandidate(Level level, LocalPlayer player, BlockPos placement) {
        if (!isReplaceablePlacement(level, placement)) return null;

        Candidate best = null;
        BlockPos below = placement.below();
        if (level.getBlockState(below).isSolid()) {
            best = visibleFaceCandidate(level, player, placement, below, Direction.UP);
        }

        if (AutoWebConfig.wallAwarePlacement) {
            for (Direction direction : HORIZONTAL) {
                BlockPos support = placement.relative(direction);
                if (!level.getBlockState(support).isSolid()) continue;

                Direction face = direction.getOpposite();
                Candidate option = visibleFaceCandidate(level, player, placement, support, face);
                if (option != null && (best == null
                        || candidateScore(player, option) < candidateScore(player, best))) {
                    best = option;
                }
            }
        }
        return best;
    }

    /**
     * A support face is eligible only if it is genuinely visible from the
     * player's eye position. The previous planner could select a geometrically
     * valid face on the far side of a block or target, then rotate toward that
     * hidden face. Ray-casting each candidate prevents that opposite-side aim.
     * The endpoint is inset slightly into the support block so the ray cast
     * returns a stable block-face hit instead of grazing the block boundary.
     */
    private static Candidate visibleFaceCandidate(Level level, LocalPlayer player,
                                                   BlockPos placement, BlockPos support,
                                                   Direction face) {
        Vec3 point = new Vec3(
                support.getX() + 0.5 + face.getStepX() * 0.499,
                support.getY() + 0.5 + face.getStepY() * 0.499,
                support.getZ() + 0.5 + face.getStepZ() * 0.499);
        Vec3 eye = new Vec3(player.getX(), player.getEyeY(), player.getZ());
        if (point.distanceToSqr(eye) > 20.25) return null;
        BlockHitResult visible = level.clip(new ClipContext(
                eye, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (visible.getType() != HitResult.Type.BLOCK
                || !visible.getBlockPos().equals(support)
                || visible.getDirection() != face) {
            return null;
        }
        return new Candidate(placement, visible);
    }

    private static double candidateScore(LocalPlayer player, Candidate candidate) {
        Vec3 point = candidate.supportHit().getLocation();
        double dx = point.x - player.getX();
        double dy = point.y - player.getEyeY();
        double dz = point.z - player.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(
                Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        double yawError = wrapDegrees(yaw - player.getYRot());
        double pitchError = pitch - player.getXRot();
        // Prefer the face already in front of the player; distance is only a
        // small tie-breaker so a slightly closer face cannot win from behind.
        return yawError * yawError + pitchError * pitchError
                + Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.05;
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;
        return angle;
    }

    private static boolean isReplaceablePlacement(Level level, BlockPos pos) {
        if (AutoWebConfig.invalidPlacementProtection) {
            if (!WebPlacementSafety.isReplaceableAndDry(level, pos)) return false;
        } else if (!level.getBlockState(pos).canBeReplaced()) {
            return false;
        }
        if (AutoWebConfig.waterDetection && WebPlacementSafety.isWet(level, pos)) return false;
        return !AutoWebConfig.existingCobwebDetection || !WebPlacementSafety.isCobweb(level, pos);
    }

    private static void aimAndPlace(Minecraft mc) {
        LocalPlayer player = mc.player;
        Player target = pending;
        if (player == null || target == null || plannedHit == null
                || !target.isAlive() || target.isRemoved()
                || player.distanceTo(target) > AutoWebConfig.range) {
            finish(mc, "cancelled: target lost during aim");
            return;
        }

        if (AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) {
            finish(mc, "cancelled: target became webbed");
            return;
        }

        BlockPos feetNow = BlockPos.containing(
                target.getX(), target.getBoundingBox().minY + 0.05, target.getZ());
        BlockPos headNow = BlockPos.containing(
                target.getX(), target.getBoundingBox().maxY - 0.05, target.getZ());
        if (!feetNow.equals(plannedFeetCell) || !headNow.equals(plannedHeadCell)) {
            if (!replan(mc, false)) {
                finish(mc, "cancelled: no valid placement after target movement");
                return;
            }
        }

        if (!placementStillValid(mc)) {
            finish(mc, "cancelled: placement or support changed");
            return;
        }

        if (!HotbarLeaseManager.ownsAndReady(player, "hitweb", webSlot)
                || !player.getMainHandItem().is(Items.COBWEB)) {
            finish(mc, "cancelled: selected item changed");
            return;
        }

        updateAim(player, plannedHit);
        if (AutoWebConfig.visibleAim) {
            // Use the controller's maximum bounded turn rate during the post-hit
            // window so placement normally completes before the next sword swing.
            if (!VisibleCameraRotation.rotateToward("hitweb", player, targetYaw, targetPitch,
                    AutoWebConfig.rotationSpeed, AutoWebConfig.smoothRotation)) return;
        } else if (!VisibleCameraRotation.aligned(player, targetYaw, targetPitch, 1.5f)) {
            finish(mc, "cancelled: camera is not aligned");
            return;
        }

        if (!VisibleCameraRotation.aligned(player, targetYaw, targetPitch, 1.5f)) return;
        BlockHitResult actualHit = aimedBlockHit(mc);
        if (!matchesPlannedFace(actualHit)) return;
        if (!placementStillValid(mc)) {
            finish(mc, "cancelled: final placement validation failed");
            return;
        }

        // Use the live camera-direction block ray. Entity hitboxes are ignored
        // so a target standing inside the intended web cell cannot mask the block.
        log("aim validated; sending cobweb placement");
        serverPlacementConfirmed = false;
        serverPlacementRejected = false;
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, actualHit);
        confirmationTicks = 0;
        phase = CONFIRMING;
    }

    /** Called only from the inbound server block-update packet handlers. */
    public static void onServerBlockUpdate(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (phase != CONFIRMING || plannedPlacement == null || !plannedPlacement.equals(pos)) return;
        serverPlacementConfirmed = state.is(Blocks.COBWEB);
        serverPlacementRejected = !serverPlacementConfirmed;
    }

    private static void confirmPlacement(Minecraft mc) {
        if (serverPlacementConfirmed && plannedPlacement != null
                && WebPlacementSafety.isCobweb(mc.level, plannedPlacement)) {
            log("cobweb placement confirmed by server block update");
            finish(mc, "completed");
            return;
        }
        if (serverPlacementRejected || ++confirmationTicks >= CONFIRMATION_TIMEOUT_TICKS) {
            finish(mc, "server did not confirm cobweb placement; no retry sent");
        }
    }

    private static boolean placementStillValid(Minecraft mc) {
        if (plannedPlacement == null || plannedHit == null) return false;
        if (!isReplaceablePlacement(mc.level, plannedPlacement)) return false;

        BlockPos support = plannedHit.getBlockPos();
        if (!mc.level.getBlockState(support).isSolid()) return false;
        return support.relative(plannedHit.getDirection()).equals(plannedPlacement);
    }

    private static BlockHitResult aimedBlockHit(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) return null;
        Vec3 eye = new Vec3(player.getX(), player.getEyeY(), player.getZ());
        Vec3 end = eye.add(player.getViewVector(1.0f).scale(6.0));
        var result = mc.level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return result.getType() == HitResult.Type.BLOCK ? result : null;
    }

    private static boolean matchesPlannedFace(BlockHitResult actual) {
        return actual != null && plannedHit != null
                && actual.getBlockPos().equals(plannedHit.getBlockPos())
                && actual.getDirection() == plannedHit.getDirection();
    }

    private static void updateAim(LocalPlayer player, BlockHitResult hit) {
        if (player == null || hit == null) return;
        Vec3 point = hit.getLocation();
        double dx = point.x - player.getX();
        double dy = point.y - player.getEyeY();
        double dz = point.z - player.getZ();
        targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        targetPitch = (float) -Math.toDegrees(
                Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }

    private static LocalPlayer playerOf(Minecraft mc) {
        return mc.player;
    }

    private static void finish(Minecraft mc, String reason) {
        if (reason != null) log(reason);
        pending = null;
        plannedHit = null;
        plannedPlacement = null;
        waitTicks = 0;
        confirmationTicks = 0;
        webSlot = -1;
        serverPlacementConfirmed = false;
        serverPlacementRejected = false;

        LocalPlayer player = mc.player;
        if (player == null) {
            resetWithoutPlayer();
            return;
        }

        HotbarLeaseManager.release("hitweb", true);
        if (viewCaptured && AutoWebConfig.restorePreviousView) {
            phase = RESTORING;
        } else {
            oldSlot = -1;
            viewCaptured = false;
            phase = IDLE;
            VisibleCameraRotation.release("hitweb");
        }
    }

    private static void restoreView(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            resetWithoutPlayer();
            return;
        }
        if (!viewCaptured || !VisibleCameraRotation.rotateToward(
                "hitweb", player, oldYaw, oldPitch, AutoWebConfig.rotationSpeed, true)) return;

        oldSlot = -1;
        viewCaptured = false;
        phase = IDLE;
        VisibleCameraRotation.release("hitweb");
    }

    private static void resetWithoutPlayer() {
        HotbarLeaseManager.release("hitweb", false);
        VisibleCameraRotation.release("hitweb");
        pending = null;
        phase = IDLE;
        waitTicks = 0;
        confirmationTicks = 0;
        oldSlot = -1;
        webSlot = -1;
        serverPlacementConfirmed = false;
        serverPlacementRejected = false;
        viewCaptured = false;
        plannedHit = null;
        plannedPlacement = null;
        plannedFeetCell = null;
        plannedHeadCell = null;
    }

    private static void log(String message) {
        System.out.println("[MOLEFIGHT][HitWeb] " + message);
    }
}
