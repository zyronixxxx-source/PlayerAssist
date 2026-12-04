package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class AutoWebEngine {
    private static Player pending;
    private static int wait, phase, restoreTicks, oldSlot = -1;
    private static float oldYaw, oldPitch, targetYaw, targetPitch;
    private static BlockHitResult savedHit;
    private static int savedWebSlot = -1;

    private AutoWebEngine() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(AutoWebEngine::tick); }

    public static void onPlayerHit(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!AutoWebConfig.enabled || mc.player == null || target == null || target == mc.player || !target.isAlive()) return;
        if (cobwebSlot(mc.player) < 0) return;
        if (AutoWebConfig.alreadyTrappedTargetProtection && WebPlacementSafety.targetAlreadyTrapped(mc.level, target)) return;
        pending = target;
        wait = AutoWebConfig.delayTicks;
        phase = 0;
    }
    private static int cobwebSlot(Player p) {
        for (int i=0;i<9;i++) if (p.getInventory().getItem(i).is(Items.COBWEB)) return i;
        return -1;
    }
    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) { clear(); return; }
        if (phase == 3) { restoreView(mc); return; }
        if (pending == null || mc.gui.screen() != null) return;
        if (wait-- > 0) return;
        if (phase == 0) prepare(mc);
        else if (phase == 1) aimAndPlace(mc);
    }
    private record Candidate(BlockPos pos, BlockHitResult hit) {}

    private static void prepare(Minecraft mc) {
        LocalPlayer p=mc.player;
        Player t=pending;
        if (t==null || !t.isAlive() || p.distanceTo(t)>AutoWebConfig.range) { clear(); return; }
        if (AutoWebConfig.alreadyTrappedTargetProtection && WebPlacementSafety.targetAlreadyTrapped(mc.level,t)) { clear(); return; }
        savedWebSlot=cobwebSlot(p);
        if(savedWebSlot<0){clear();return;}

        BlockPos feet=BlockPos.containing(t.getX(),t.getBoundingBox().minY+0.01,t.getZ());
        BlockPos head=BlockPos.containing(t.getX(),t.getEyeY(),t.getZ());
        Candidate candidate=null;
        if (AutoWebConfig.smartWebPlacement) {
            if (AutoWebConfig.headWebPriority && AutoWebConfig.headWebDetection)
                candidate=findCandidate(mc.level,head);
            if (candidate==null && AutoWebConfig.feetWebFallback)
                candidate=findCandidate(mc.level,feet);
        } else {
            candidate=findCandidate(mc.level,AutoWebConfig.placement==AutoWebConfig.Placement.HEAD?head:feet);
        }
        if (candidate==null && AutoWebConfig.alternativePositionSearch) {
            BlockPos base=AutoWebConfig.smartWebPlacement?feet:(AutoWebConfig.placement==AutoWebConfig.Placement.HEAD?head:feet);
            for (Direction d : new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}) {
                candidate=findCandidate(mc.level,base.relative(d));
                if(candidate!=null)break;
            }
        }
        if(candidate==null){clear();return;}
        BlockPos pos=candidate.pos();
        savedHit=candidate.hit();
        Vec3 hit=savedHit.getLocation();
        double dx=hit.x-p.getX(), dy=hit.y-p.getEyeY(), dz=hit.z-p.getZ();
        targetYaw=(float)(Math.toDegrees(Math.atan2(dz,dx))-90.0);
        targetPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));
        oldYaw=p.getYRot(); oldPitch=p.getXRot(); oldSlot=p.getInventory().getSelectedSlot();
        p.getInventory().setSelectedSlot(savedWebSlot);
        phase=1;
    }

    private static Candidate findCandidate(Level level, BlockPos pos) {
        if (AutoWebConfig.invalidPlacementProtection) {
            if (!WebPlacementSafety.isReplaceableAndDry(level,pos)) return null;
        } else if (!level.getBlockState(pos).canBeReplaced()) return null;
        if (AutoWebConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(level,pos)) return null;
        if (AutoWebConfig.waterDetection && WebPlacementSafety.isWet(level,pos)) return null;

        BlockPos below=pos.below();
        if (level.getBlockState(below).isSolid()) {
            Vec3 hit=Vec3.atCenterOf(below).add(0,0.5,0);
            return new Candidate(pos,new BlockHitResult(hit,Direction.UP,below,false));
        }
        if (AutoWebConfig.wallAwarePlacement) {
            for (Direction direction : new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}) {
                BlockPos support=pos.relative(direction);
                if (!level.getBlockState(support).isSolid()) continue;
                Vec3 hit=Vec3.atCenterOf(support).add(direction.getOpposite().getStepX()*0.5,
                    direction.getOpposite().getStepY()*0.5,direction.getOpposite().getStepZ()*0.5);
                return new Candidate(pos,new BlockHitResult(hit,direction.getOpposite(),support,false));
            }
        }
        return null;
    }

    private static void aimAndPlace(Minecraft mc) {
        LocalPlayer p=mc.player;
        if(p==null||savedHit==null){clear();return;}
        if(AutoWebConfig.visibleAim) {
            if(!rotateToward(p,targetYaw,targetPitch,AutoWebConfig.rotationSpeed,AutoWebConfig.smoothRotation)) return;
        } else if(!isAligned(p,targetYaw,targetPitch,1.5f)) { clear(); return; }
        BlockPos placementPos=savedHit.getBlockPos().relative(savedHit.getDirection());
        if (AutoWebConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level,placementPos)) { clear(); return; }
        if (AutoWebConfig.waterDetection && WebPlacementSafety.isWet(mc.level,placementPos)) { clear(); return; }
        if (AutoWebConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level,placementPos)) { clear(); return; }
        if (pending!=null && AutoWebConfig.alreadyTrappedTargetProtection
                && WebPlacementSafety.targetAlreadyTrapped(mc.level,pending)) { clear(); return; }
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,savedHit);
        pending=null; savedHit=null;
        if(AutoWebConfig.restorePreviousView) phase=3;
        else { if(oldSlot>=0)p.getInventory().setSelectedSlot(oldSlot); phase=0; oldSlot=-1; }
    }
    private static boolean rotateToward(LocalPlayer p,float yaw,float pitch,int speed,boolean smooth) {
        return VisibleCameraRotation.rotateToward(p,yaw,pitch,speed,smooth);
    }
    private static boolean isAligned(LocalPlayer p,float yaw,float pitch,float tolerance) {
        return VisibleCameraRotation.aligned(p,yaw,pitch,tolerance);
    }
    private static void restoreView(Minecraft mc) {
        LocalPlayer p=mc.player;
        if(p==null){clear();return;}
        if(oldSlot>=0&&oldSlot<9)p.getInventory().setSelectedSlot(oldSlot);
        if(!rotateToward(p,oldYaw,oldPitch,AutoWebConfig.rotationSpeed,true)) return;
        oldSlot=-1; phase=0;
    }
    private static void clear(){pending=null;savedHit=null;phase=0;wait=0;}
}
