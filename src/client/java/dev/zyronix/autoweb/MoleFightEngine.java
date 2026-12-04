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
    // 0 idle, 1 visibly aiming, 2 place plate, 3 place web, 4 restore view
    private static int phase, delay, plateSlot=-1, webSlot=-1, originalSlot=-1;
    private static BlockPos lockedPlatePos;
    private static float targetYaw,targetPitch,savedYaw,savedPitch;
    private static BlockHitResult savedPlateHit,savedWebHit;

    private MoleFightEngine() {}
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(MoleFightEngine::tick);}
    public static void onPlayerHit(Player target){
        Minecraft mc=Minecraft.getInstance();
        if(!MoleFightConfig.enabled||mc.player==null||target==null||target==mc.player||!target.isAlive())return;
        int ps=findPlate(mc.player),ws=findWeb(mc.player);
        if(ps<0||ws<0)return;
        if(MoleFightConfig.alreadyTrappedTargetProtection && WebPlacementSafety.targetAlreadyTrapped(mc.level,target))return;
        pending=target;plateSlot=ps;webSlot=ws;delay=MoleFightConfig.placementDelay;phase=0;
    }
    private static int findPlate(LocalPlayer p){
        for(int i=0;i<9;i++){var it=p.getInventory().getItem(i);if(it.getItem() instanceof BlockItem bi&&bi.getBlock() instanceof PressurePlateBlock)return i;}
        return -1;
    }
    private static int findWeb(LocalPlayer p){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(Items.COBWEB))return i;return -1;}
    private static void tick(Minecraft mc){
        if(mc.player==null||mc.level==null||mc.gameMode==null){reset();return;}
        if(phase==4){restoreView(mc);return;}
        if(phase==0&&pending!=null&&mc.gui.screen()==null){if(delay-->0)return;prepare(mc);}
        else if(phase==1&&mc.gui.screen()==null)aim(mc);
        else if(phase==2)placePlate(mc);
        else if(phase==3)placeWeb(mc);
    }
    private static void prepare(Minecraft mc){
        LocalPlayer p=mc.player;Player t=pending;
        if(t==null||!t.isAlive()||p.distanceTo(t)>4.5||findPlate(p)<0||findWeb(p)<0){reset();return;}
        if(MoleFightConfig.alreadyTrappedTargetProtection && WebPlacementSafety.targetAlreadyTrapped(mc.level,t)){reset();return;}
        Vec3 predicted=t.position().add(t.getDeltaMovement().scale(MoleFightConfig.predictionMs/1000.0*20.0));
        lockedPlatePos=BlockPos.containing(predicted.x,t.getBoundingBox().minY,predicted.z);
        if (!validPlatePosition(mc,lockedPlatePos) && MoleFightConfig.alternativePositionSearch) {
            BlockPos base=lockedPlatePos;
            lockedPlatePos=null;
            for(Direction d:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}) {
                BlockPos candidate=base.relative(d);
                if(validPlatePosition(mc,candidate)){lockedPlatePos=candidate;break;}
            }
        }
        if(lockedPlatePos==null || !validPlatePosition(mc,lockedPlatePos)){reset();return;}
        if(!(mc.level.getBlockState(lockedPlatePos).getBlock() instanceof PressurePlateBlock)){reset();return;}
        BlockPos webSpace=lockedPlatePos.above();
        if(MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level,webSpace)){reset();return;}
        if(MoleFightConfig.waterDetection && WebPlacementSafety.isWet(mc.level,webSpace)){reset();return;}
        if(MoleFightConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level,webSpace)){reset();return;}
        // Save the exact block and both click contexts once. Never recompute between phases.
        BlockPos support=lockedPlatePos.below();
        Vec3 plateHit=Vec3.atCenterOf(support).add(0,0.5,0);
        savedPlateHit=new BlockHitResult(plateHit,Direction.UP,support,false);
        Vec3 webHit=new Vec3(lockedPlatePos.getX()+0.5,lockedPlatePos.getY()+1.0,lockedPlatePos.getZ()+0.5);
        savedWebHit=new BlockHitResult(webHit,Direction.UP,lockedPlatePos,false);
        double dx=plateHit.x-p.getX(),dy=plateHit.y-p.getEyeY(),dz=plateHit.z-p.getZ();
        targetYaw=(float)(Math.toDegrees(Math.atan2(dz,dx))-90.0);
        targetPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));
        savedYaw=p.getYRot();savedPitch=p.getXRot();originalSlot=p.getInventory().getSelectedSlot();
        phase=1;
    }
    private static boolean validPlatePosition(Minecraft mc,BlockPos pos) {
        BlockPos support=pos.below();
        boolean replaceable=mc.level.getBlockState(pos).canBeReplaced();
        if(!replaceable || !mc.level.getBlockState(support).isSolid())return false;
        if(MoleFightConfig.waterDetection && (WebPlacementSafety.isWet(mc.level,pos)||WebPlacementSafety.isWet(mc.level,support)))return false;
        return true;
    }
    private static void aim(Minecraft mc){
        LocalPlayer p=mc.player;
        if(p==null||lockedPlatePos==null){reset();return;}
        if(MoleFightConfig.visibleAim){
            if(!rotateToward(p,targetYaw,targetPitch,MoleFightConfig.rotationSpeed,MoleFightConfig.smoothRotation))return;
        }else if(!aligned(p,targetYaw,targetPitch,1.5f)){reset();return;}
        phase=2;
    }
    private static void placePlate(Minecraft mc){
        LocalPlayer p=mc.player;
        if(p==null||findPlate(p)<0||savedPlateHit==null){reset();return;}
        if(pending!=null && MoleFightConfig.alreadyTrappedTargetProtection && WebPlacementSafety.targetAlreadyTrapped(mc.level,pending)){reset();return;}
        BlockPos webSpace=lockedPlatePos.above();
        if(MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level,lockedPlatePos)){reset();return;}
        if(MoleFightConfig.waterDetection && (WebPlacementSafety.isWet(mc.level,lockedPlatePos)||WebPlacementSafety.isWet(mc.level,webSpace))){reset();return;}
        if(MoleFightConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level,webSpace)){reset();return;}
        p.getInventory().setSelectedSlot(plateSlot);
        if(!validPlatePosition(mc,lockedPlatePos)){reset();return;}
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,savedPlateHit);
        // Recheck the locally predicted placement before proceeding to the web step.
        phase=3;
    }
    private static void placeWeb(Minecraft mc){
        LocalPlayer p=mc.player;
        if(p==null||findWeb(p)<0||savedWebHit==null){reset();return;}
        BlockPos webSpace=lockedPlatePos.above();
        if(MoleFightConfig.invalidPlacementProtection && !WebPlacementSafety.isReplaceableAndDry(mc.level,webSpace)){reset();return;}
        if(MoleFightConfig.waterDetection && WebPlacementSafety.isWet(mc.level,webSpace)){reset();return;}
        if(MoleFightConfig.existingCobwebDetection && WebPlacementSafety.isCobweb(mc.level,webSpace)){reset();return;}
        p.getInventory().setSelectedSlot(webSlot);
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,savedWebHit);
        pending=null;savedPlateHit=null;savedWebHit=null;
        if(MoleFightConfig.restorePreviousView)phase=4;
        else {if(MoleFightConfig.restoreSlot&&originalSlot>=0)p.getInventory().setSelectedSlot(originalSlot);reset();}
    }
    private static boolean rotateToward(LocalPlayer p,float yaw,float pitch,int speed,boolean smooth){
        return VisibleCameraRotation.rotateToward(p,yaw,pitch,speed,smooth);
    }
    private static boolean aligned(LocalPlayer p,float yaw,float pitch,float tol){
        return VisibleCameraRotation.aligned(p,yaw,pitch,tol);
    }
    private static void restoreView(Minecraft mc){
        LocalPlayer p=mc.player;if(p==null){reset();return;}
        if(MoleFightConfig.restoreSlot&&originalSlot>=0&&originalSlot<9)p.getInventory().setSelectedSlot(originalSlot);
        if(!rotateToward(p,savedYaw,savedPitch,MoleFightConfig.rotationSpeed,true))return;
        reset();
    }
    private static void reset(){pending=null;phase=0;delay=0;lockedPlatePos=null;savedPlateHit=null;savedWebHit=null;plateSlot=-1;webSlot=-1;originalSlot=-1;}
}
