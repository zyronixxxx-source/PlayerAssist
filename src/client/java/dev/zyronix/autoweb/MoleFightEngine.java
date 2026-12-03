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
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class MoleFightEngine {
    private static Player pending;
    private static int delay;
    private static int phase;
    private static int plateSlot = -1, webSlot = -1, originalSlot = -1;
    private static BlockPos lockedPlatePos;
    private static float targetYaw, targetPitch, savedYaw, savedPitch;
    private static int restoreTicks;

    private MoleFightEngine() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(MoleFightEngine::tick); }

    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!MoleFightConfig.enabled || mc.player == null || target == null || target == mc.player || !target.isAlive()) return;
        int p = findPlate(mc.player), w = findWeb(mc.player);
        if (p < 0 || w < 0) return;
        pending = target;
        plateSlot = p;
        webSlot = w;
        delay = MoleFightConfig.placementDelay;
        phase = 0;
    }

    private static int findPlate(LocalPlayer p) {
        for (int i=0;i<9;i++) {
            var item=p.getInventory().getItem(i);
            if (item.getItem() instanceof BlockItem bi && bi.getBlock() instanceof PressurePlateBlock) return i;
        }
        return -1;
    }
    private static int findWeb(LocalPlayer p) {
        for (int i=0;i<9;i++) if (p.getInventory().getItem(i).is(Items.COBWEB)) return i;
        return -1;
    }
    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) { reset(); return; }
        if (restoreTicks > 0 && --restoreTicks == 0) restore(mc);
        if (pending == null || mc.gui.screen() != null) return;
        if (delay-- > 0) return;
        if (phase == 0) begin(mc);
        else if (phase == 1) placeWeb(mc);
    }
    private static void begin(Minecraft mc) {
        LocalPlayer p=mc.player;
        if (pending == null || !pending.isAlive() || p.distanceTo(pending)>4.5 || findPlate(p)<0 || findWeb(p)<0) { reset(); return; }
        double lead=MoleFightConfig.predictionMs/1000.0;
        Vec3 predicted=pending.position().add(pending.getDeltaMovement().scale(lead*20.0));
        BlockPos platePos=BlockPos.containing(predicted.x, pending.getBoundingBox().minY, predicted.z);
        BlockPos support=platePos.below();
        if (!mc.level.getBlockState(support).isSolid() || !mc.level.getBlockState(platePos).canBeReplaced()) { reset(); return; }
        lockedPlatePos=platePos;
        Vec3 aim=Vec3.atCenterOf(support).add(0,0.5,0);
        Vec3 d=aim.subtract(p.getEyePosition());
        double h=Math.sqrt(d.x*d.x+d.z*d.z);
        targetYaw=(float)(Math.toDegrees(Math.atan2(d.z,d.x))-90.0);
        targetPitch=(float)-Math.toDegrees(Math.atan2(d.y,h));
        savedYaw=p.getYRot(); savedPitch=p.getXRot(); originalSlot=p.getInventory().getSelectedSlot();
        p.getInventory().setSelectedSlot(plateSlot);
        rotate(p);
        BlockHitResult hit=new BlockHitResult(aim,Direction.UP,support,false);
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit);
        phase=1;
    }
    private static void rotate(LocalPlayer p) {
        float max=MoleFightConfig.rotationSpeed;
        p.setYRot(step(p.getYRot(),targetYaw,max));
        p.setXRot(step(p.getXRot(),targetPitch,max));
    }
    private static float step(float from,float to,float max) {
        float d=((to-from+540f)%360f)-180f;
        return from+Math.max(-max,Math.min(max,d));
    }
    private static void placeWeb(Minecraft mc) {
        LocalPlayer p=mc.player;
        if (p==null || lockedPlatePos==null || findWeb(p)<0) { reset(); return; }
        p.getInventory().setSelectedSlot(webSlot);
        // Click the TOP FACE of the pressure plate. Vanilla's placement context
        // resolves the cobweb into lockedPlatePos.above(), never into the plate cell.
        Vec3 topFace = new Vec3(lockedPlatePos.getX() + 0.5,
                lockedPlatePos.getY() + 1.0,
                lockedPlatePos.getZ() + 0.5);
        BlockHitResult hit = new BlockHitResult(topFace, Direction.UP, lockedPlatePos, false);
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit);
        if (MoleFightConfig.restoreSlot && originalSlot>=0) {
            restoreTicks=2;
        }
        pending=null; phase=0; lockedPlatePos=null;
    }
    private static void restore(Minecraft mc) {
        if (mc.player!=null) {
            if (originalSlot>=0 && originalSlot<9) mc.player.getInventory().setSelectedSlot(originalSlot);
            mc.player.setYRot(savedYaw); mc.player.setXRot(savedPitch);
        }
        originalSlot=-1;
    }
    private static void reset() {
        pending=null; phase=0; delay=0; lockedPlatePos=null;
    }
}
