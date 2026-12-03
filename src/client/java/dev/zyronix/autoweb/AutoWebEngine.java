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
    private static void prepare(Minecraft mc) {
        LocalPlayer p=mc.player;
        Player t=pending;
        if (t==null || !t.isAlive() || p.distanceTo(t)>AutoWebConfig.range) { clear(); return; }
        savedWebSlot=cobwebSlot(p);
        if(savedWebSlot<0){clear();return;}
        BlockPos pos=BlockPos.containing(t.getX(),AutoWebConfig.placement==AutoWebConfig.Placement.FEET?t.getBoundingBox().minY+0.01:t.getEyeY(),t.getZ());
        BlockPos support=pos.below();
        if(!mc.level.getBlockState(pos).canBeReplaced()||mc.level.getBlockState(support).isAir()){clear();return;}
        Vec3 hit=Vec3.atCenterOf(support).add(0,0.5,0);
        double dx=hit.x-p.getX(), dy=hit.y-p.getEyeY(), dz=hit.z-p.getZ();
        targetYaw=(float)(Math.toDegrees(Math.atan2(dz,dx))-90.0);
        targetPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));
        oldYaw=p.getYRot(); oldPitch=p.getXRot(); oldSlot=p.getInventory().getSelectedSlot();
        savedHit=new BlockHitResult(hit,Direction.UP,support,false);
        p.getInventory().setSelectedSlot(savedWebSlot);
        phase=1;
    }
    private static void aimAndPlace(Minecraft mc) {
        LocalPlayer p=mc.player;
        if(p==null||savedHit==null){clear();return;}
        if(AutoWebConfig.visibleAim) {
            if(!rotateToward(p,targetYaw,targetPitch,AutoWebConfig.rotationSpeed,AutoWebConfig.smoothRotation)) return;
        } else if(!isAligned(p,targetYaw,targetPitch,1.5f)) { clear(); return; }
        mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,savedHit);
        pending=null; savedHit=null;
        if(AutoWebConfig.restorePreviousView) phase=3;
        else { if(oldSlot>=0)p.getInventory().setSelectedSlot(oldSlot); phase=0; oldSlot=-1; }
    }
    private static boolean rotateToward(LocalPlayer p,float yaw,float pitch,int speed,boolean smooth) {
        float step=smooth?speed:180f;
        p.setYRot(stepAngle(p.getYRot(),yaw,step));
        p.setXRot(Math.max(-90f,Math.min(90f,stepAngle(p.getXRot(),pitch,step))));
        return isAligned(p,yaw,pitch,2.0f);
    }
    private static float stepAngle(float from,float to,float max) {
        float d=((to-from+540f)%360f)-180f;
        return from+Math.max(-max,Math.min(max,d));
    }
    private static boolean isAligned(LocalPlayer p,float yaw,float pitch,float tolerance) {
        return Math.abs(stepAngle(p.getYRot(),yaw,180f)-p.getYRot())<=tolerance
            && Math.abs(p.getXRot()-pitch)<=tolerance;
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
