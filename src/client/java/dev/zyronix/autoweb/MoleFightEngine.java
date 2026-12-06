package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class MoleFightEngine {
    private static Player pending;
    // 0 idle, 1 visibly aiming, 2 plate attempt, 3 wait plate confirmation,
    // 4 aim cobweb, 5 place cobweb, 6 confirm cobweb, 7 restore view
    private static int phase, delay, confirmTicks, plateSlot = -1, webSlot = -1, originalSlot = -1;
    private static BlockPos lockedPlatePos;
    private static float targetYaw, targetPitch, savedYaw, savedPitch;
    private static BlockHitResult savedPlateHit, savedWebHit;
    private static boolean viewCaptured;
    private static boolean serverPlateConfirmed, serverPlateRejected;
    private static boolean serverWebConfirmed, serverWebRejected;

    private MoleFightEngine() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(MoleFightEngine::tick); }

    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!MoleFightConfig.enabled || mc.player == null || mc.level == null || target == null
                || target == mc.player || !target.isAlive()
                || !CombatModeController.isMeleeWeapon(mc.player.getMainHandItem())
                || mc.player.distanceTo(target) > 4.5f
                || pending != null || phase != 0) return;
        int ps = findPlate(mc.player), ws = findWeb(mc.player);
        if (ps < 0) { log("activation rejected: pressure plate missing from hotbar"); return; }
        if (ws < 0) { log("activation rejected: cobweb missing from hotbar"); return; }
        if (MoleFightConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) return;
        pending = target;
        plateSlot = ps;
        webSlot = ws;
        delay = MoleFightConfig.placementDelay;
        phase = 0;
        log("target selected; pressure plate and cobweb found");
    }

    private static int findPlate(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            var item = p.getInventory().getItem(i);
            if (item.getItem() instanceof BlockItem bi && bi.getBlock() instanceof PressurePlateBlock) return i;
        }
        return -1;
    }
    private static int findWeb(LocalPlayer p) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(Items.COBWEB)) return i;
        return -1;
    }
    private static boolean isCobwebSlot(LocalPlayer p, int slot) {
        return slot >= 0 && slot < 9 && p.getInventory().getItem(slot).is(Items.COBWEB);
    }
    private static boolean isPressurePlateSlot(LocalPlayer p, int slot) {
        if (slot < 0 || slot >= 9) return false;
        var item = p.getInventory().getItem(slot);
        return item.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof PressurePlateBlock;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) { reset(); return; }
        if (phase == 7) { restoreView(mc); return; }
        if (!MoleFightConfig.enabled || mc.gui.screen() != null) {
            if (pending != null || phase != 0) reset();
            return;
        }
        if (pending == null) return;
        if (phase == 0) {
            if (delay > 0) { delay--; return; }
            prepare(mc);
        } else if (phase == 1) aim(mc);
        else if (phase == 2) placePlate(mc);
        else if (phase == 3) confirmPlate(mc);
        else if (phase == 4) aimWeb(mc);
        else if (phase == 5) placeWeb(mc);
        else if (phase == 6) confirmWeb(mc);
    }

    private static void prepare(Minecraft mc) {
        LocalPlayer p = mc.player;
        Player target = pending;
        if (target == null || !target.isAlive() || p.distanceTo(target) > 4.5) { reset(); return; }
        if (!VisibleCameraRotation.acquire("plateweb")) return;
        plateSlot = findPlate(p);
        webSlot = findWeb(p);
        if (plateSlot < 0 || webSlot < 0) { reset(); return; }
        if (MoleFightConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) { reset(); return; }

        Vec3 predicted = target.position().add(
                target.getDeltaMovement().scale(MoleFightConfig.predictionMs / 1000.0 * 20.0));
        lockedPlatePos = BlockPos.containing(predicted.x, target.getBoundingBox().minY, predicted.z);
        if (!validPlatePosition(mc, lockedPlatePos) && MoleFightConfig.alternativePositionSearch) {
            BlockPos base = lockedPlatePos;
            lockedPlatePos = null;
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos candidate = base.relative(d);
                if (validPlatePosition(mc, candidate)) { lockedPlatePos = candidate; break; }
            }
        }
        if (lockedPlatePos == null || !validPlatePosition(mc, lockedPlatePos)) {
            log("cancelled: no valid pressure-plate position"); reset(); return;
        }

        BlockPos webSpace = lockedPlatePos.above();
        if (MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level, webSpace)) {
            log("cancelled: cobweb position is not replaceable"); reset(); return;
        }
        if (MoleFightConfig.waterDetection && WebPlacementSafety.isWet(mc.level, webSpace)) {
            log("cancelled: cobweb position contains fluid"); reset(); return;
        }
        if (MoleFightConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level, webSpace)) {
            log("cancelled: cobweb already exists"); reset(); return;
        }

        BlockPos support = lockedPlatePos.below();
        Vec3 plateHit = Vec3.atCenterOf(support).add(0, 0.5, 0);
        Vec3 eyePosition = new Vec3(p.getX(), p.getEyeY(), p.getZ());
        if (plateHit.distanceToSqr(eyePosition) > 20.25) {
            log("cancelled: pressure plate support is outside block interaction reach");
            reset();
            return;
        }
        savedPlateHit = new BlockHitResult(plateHit, Direction.UP, support, false);
        Vec3 webHit = new Vec3(lockedPlatePos.getX() + 0.5, lockedPlatePos.getY() + 1.0,
                lockedPlatePos.getZ() + 0.5);
        savedWebHit = new BlockHitResult(webHit, Direction.UP, lockedPlatePos, false);
        if (webHit.distanceToSqr(eyePosition) > 20.25) {
            log("cancelled: cobweb support is outside block interaction reach");
            reset();
            return;
        }

        double dx = plateHit.x - p.getX(), dy = plateHit.y - p.getEyeY(), dz = plateHit.z - p.getZ();
        targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        savedYaw = p.getYRot();
        savedPitch = p.getXRot();
        originalSlot = p.getInventory().getSelectedSlot();
        viewCaptured = true;
        if (!HotbarLeaseManager.acquire(p, "plateweb", plateSlot, 0)) {
            log("cancelled: hotbar is owned by another placement sequence");
            reset();
            return;
        }
        log("placement position selected: " + lockedPlatePos);
        phase = 1;
    }

    private static boolean validPlatePosition(Minecraft mc, BlockPos pos) {
        if (!mc.level.getBlockState(pos).canBeReplaced()) return false;
        if (!mc.level.getBlockState(pos.below()).isSolid()) return false;
        if (MoleFightConfig.waterDetection
                && (WebPlacementSafety.isWet(mc.level, pos) || WebPlacementSafety.isWet(mc.level, pos.below())))
            return false;
        return true;
    }

    private static void aim(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || lockedPlatePos == null || pending == null || !pending.isAlive()) { reset(); return; }
        if (!validPlatePosition(mc, lockedPlatePos) || !targetStillNearPlate(pending, lockedPlatePos)) {
            log("cancelled: target moved away or plate position changed"); reset(); return;
        }
        if (MoleFightConfig.visibleAim) {
            if (!VisibleCameraRotation.rotateToward("plateweb", p, targetYaw, targetPitch,
                    MoleFightConfig.rotationSpeed, MoleFightConfig.smoothRotation)) return;
        } else if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)) {
            log("cancelled: visible aim disabled and camera not aligned"); reset(); return;
        }
        if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)) return;
        if (!crosshairMatches(mc, savedPlateHit)) return;
        if (!validPlatePosition(mc, lockedPlatePos)) { log("cancelled: plate position invalid after aim"); reset(); return; }
        log("rotation completed; aim validated");
        phase = 2;
    }

    private static void placePlate(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || savedPlateHit == null || !isPressurePlateSlot(p, plateSlot)
                || !validPlatePosition(mc, lockedPlatePos) || !targetStillNearPlate(pending, lockedPlatePos)) {
            log("pressure plate placement rejected: preconditions failed or hotbar item changed"); reset(); return;
        }
        if (pending != null && MoleFightConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level, pending)) { reset(); return; }
        if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)
                || !crosshairMatches(mc, savedPlateHit)) {
            log("pressure plate placement cancelled: crosshair no longer aligned"); reset(); return;
        }

        if (!HotbarLeaseManager.ownsAndReady(p, "plateweb", plateSlot)
                || !isPressurePlateSlot(p, plateSlot)) {
            log("pressure plate slot selection failed"); reset(); return;
        }
        log("pressure plate placement attempted");
        serverPlateConfirmed = false;
        serverPlateRejected = false;
        BlockHitResult actualHit = aimedBlockHit(mc);
        if (!matchesCrosshair(actualHit, savedPlateHit)) {
            log("pressure plate placement cancelled: camera ray no longer hits planned face"); reset(); return;
        }
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, actualHit);
        confirmTicks = 0;
        phase = 3;
    }

    /** Called only from inbound server block-update packet handlers. */
    public static void onServerBlockUpdate(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (lockedPlatePos == null || pos == null || state == null) return;
        if (phase == 3 && lockedPlatePos.equals(pos)) {
            serverPlateConfirmed = state.getBlock() instanceof PressurePlateBlock;
            serverPlateRejected = !serverPlateConfirmed;
        } else if (phase == 6 && lockedPlatePos.above().equals(pos)) {
            serverWebConfirmed = state.is(Blocks.COBWEB);
            serverWebRejected = !serverWebConfirmed;
        }
    }

    private static void confirmPlate(Minecraft mc) {
        if (!targetStillNearPlate(pending, lockedPlatePos)) {
            log("pressure plate confirmation arrived too late: target moved away"); reset(); return;
        }
        if (serverPlateConfirmed && mc.level.getBlockState(lockedPlatePos).getBlock() instanceof PressurePlateBlock) {
            log("server confirmed pressure plate; recalculating visible aim for cobweb");
            Vec3 webTop = new Vec3(lockedPlatePos.getX() + 0.5,
                    lockedPlatePos.getY() + 0.0625, lockedPlatePos.getZ() + 0.5);
            savedWebHit = new BlockHitResult(webTop, Direction.UP, lockedPlatePos, false);
            updateAim(mc.player, savedWebHit);
            phase = 4;
            return;
        }
        if (serverPlateRejected || ++confirmTicks >= 20) {
            log("server did not confirm pressure plate; sequence stopped");
            reset();
        }
    }

    private static void aimWeb(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || pending == null || !pending.isAlive() || lockedPlatePos == null
                || !targetStillNearPlate(pending, lockedPlatePos)
                || !(mc.level.getBlockState(lockedPlatePos).getBlock() instanceof PressurePlateBlock)) {
            log("cobweb aim cancelled: target or confirmed plate lost"); reset(); return;
        }
        BlockPos webSpace = lockedPlatePos.above();
        if (!mc.level.getBlockState(webSpace).canBeReplaced()
                || (MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level, webSpace))
                || (MoleFightConfig.waterDetection && WebPlacementSafety.isWet(mc.level, webSpace))) {
            log("cobweb aim cancelled: destination is no longer valid"); reset(); return;
        }
        if (!HotbarLeaseManager.select(p, "plateweb", webSlot, 0)
                || !HotbarLeaseManager.ownsAndReady(p, "plateweb", webSlot)) {
            log("cobweb aim cancelled: hotbar lease lost");
            reset();
            return;
        }
        updateAim(p, savedWebHit);
        if (MoleFightConfig.visibleAim) {
            if (!VisibleCameraRotation.rotateToward("plateweb", p, targetYaw, targetPitch,
                    MoleFightConfig.rotationSpeed, MoleFightConfig.smoothRotation)) return;
        } else if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)) {
            log("cobweb aim cancelled: camera is not aligned"); reset(); return;
        }
        if (!VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)
                || !crosshairMatches(mc, savedWebHit)) return;
        phase = 5;
    }

    private static void placeWeb(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || savedWebHit == null || !isCobwebSlot(p, webSlot)
                || !targetStillNearPlate(pending, lockedPlatePos)) {
            log("cobweb missing or hotbar item changed; sequence stopped"); reset(); return;
        }
        BlockPos webSpace = lockedPlatePos.above();
        if (!(mc.level.getBlockState(lockedPlatePos).getBlock() instanceof PressurePlateBlock)) {
            log("cobweb cancelled: pressure plate confirmation lost"); reset(); return;
        }
        if (!mc.level.getBlockState(webSpace).canBeReplaced()
                || (MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level, webSpace))
                || (MoleFightConfig.waterDetection && WebPlacementSafety.isWet(mc.level, webSpace))
                || (MoleFightConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level, webSpace))) {
            log("cobweb placement rejected: target position invalid"); reset(); return;
        }
        if (!HotbarLeaseManager.ownsAndReady(p, "plateweb", webSlot)
                || !isCobwebSlot(p, webSlot)
                || !VisibleCameraRotation.aligned(p, targetYaw, targetPitch, 1.5f)
                || !crosshairMatches(mc, savedWebHit)) {
            log("cobweb placement cancelled: slot or actual crosshair not valid"); reset(); return;
        }
        log("cobweb placement attempted");
        serverWebConfirmed = false;
        serverWebRejected = false;
        BlockHitResult actualHit = aimedBlockHit(mc);
        if (!matchesCrosshair(actualHit, savedWebHit)) {
            log("cobweb placement cancelled: camera ray no longer hits planned face"); reset(); return;
        }
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, actualHit);
        confirmTicks = 0;
        phase = 6;
    }

    private static void confirmWeb(Minecraft mc) {
        if (serverWebConfirmed && WebPlacementSafety.isCobweb(mc.level, lockedPlatePos.above())) {
            log("server confirmed cobweb");
            pending = null;
            if (MoleFightConfig.restorePreviousView) phase = 7;
            else {
                viewCaptured = false;
                clearState();
            }
            return;
        }
        if (serverWebRejected || ++confirmTicks >= 20) {
            log("server did not confirm cobweb placement");
            reset();
        }
    }

    private static boolean targetStillNearPlate(Player target, BlockPos platePos) {
        if (target == null || !target.isAlive() || target.isRemoved() || platePos == null) return false;
        double dx = target.getX() - (platePos.getX() + 0.5);
        double dz = target.getZ() - (platePos.getZ() + 0.5);
        double dy = target.getBoundingBox().minY - platePos.getY();
        return dx * dx + dz * dz <= 1.75 * 1.75 && Math.abs(dy) <= 1.25;
    }

    /**
     * Raycast the actual camera direction against block outlines only.
     * Entity hitboxes are intentionally excluded: the opponent often covers
     * the exact block beneath them, but must not make that support face unusable.
     */
    private static BlockHitResult aimedBlockHit(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return null;
        Vec3 eye = new Vec3(p.getX(), p.getEyeY(), p.getZ());
        Vec3 end = eye.add(p.getViewVector(1.0f).scale(6.0));
        BlockHitResult result = mc.level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return result.getType() == HitResult.Type.BLOCK ? result : null;
    }

    private static boolean matchesCrosshair(BlockHitResult actual, BlockHitResult expected) {
        return actual != null && expected != null
                && actual.getBlockPos().equals(expected.getBlockPos())
                && actual.getDirection() == expected.getDirection();
    }

    private static boolean crosshairMatches(Minecraft mc, BlockHitResult expected) {
        return matchesCrosshair(aimedBlockHit(mc), expected);
    }

    private static void updateAim(LocalPlayer player, BlockHitResult hit) {
        if (player == null || hit == null) return;
        Vec3 point = hit.getLocation();
        double dx = point.x - player.getX();
        double dy = point.y - player.getEyeY();
        double dz = point.z - player.getZ();
        targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }

    private static void restoreView(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) { viewCaptured = false; clearState(); return; }
        if (viewCaptured && !VisibleCameraRotation.rotateToward("plateweb", p, savedYaw, savedPitch,
                MoleFightConfig.rotationSpeed, true)) return;
        viewCaptured = false;
        clearState();
    }

    private static void log(String message) { System.out.println("[MOLEFIGHT][PlateWeb] " + message); }

    /** Cancel safely: restore the user's slot/view before releasing camera ownership. */
    private static void reset() {
        pending = null;
        delay = 0;
        confirmTicks = 0;
        lockedPlatePos = null;
        savedPlateHit = null;
        savedWebHit = null;
        plateSlot = -1;
        webSlot = -1;
        if (viewCaptured && MoleFightConfig.restorePreviousView && Minecraft.getInstance().player != null) {
            phase = 7;
            return;
        }
        viewCaptured = false;
        clearState();
    }

    private static void clearState() {
        pending = null;
        phase = 0;
        delay = 0;
        confirmTicks = 0;
        lockedPlatePos = null;
        savedPlateHit = null;
        savedWebHit = null;
        plateSlot = -1;
        webSlot = -1;
        originalSlot = -1;
        viewCaptured = false;
        serverPlateConfirmed = false;
        serverPlateRejected = false;
        serverWebConfirmed = false;
        serverWebRejected = false;
        HotbarLeaseManager.release("plateweb", MoleFightConfig.restoreSlot);
        VisibleCameraRotation.release("plateweb");
    }
}
