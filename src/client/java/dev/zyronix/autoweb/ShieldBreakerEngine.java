package dev.zyronix.autoweb;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Client-side best-effort shield watcher. It only reacts to shield-use state
 * replicated to this client; it never fabricates packets or bypasses cooldowns.
 */
public final class ShieldBreakerEngine {
    private static Player pendingTarget, queuedTarget;
    private static int originalSlot = -1, axeSlot = -1, confirmTicks = 0;
    private static boolean waitingForConfirmation;
    private static final Set<Integer> seenActivations = new HashSet<>();
    private ShieldBreakerEngine() {}

    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(ShieldBreakerEngine::tick); }

    private static void tick(Minecraft mc) {
        LocalPlayer self = mc.player;
        if (!ShieldBreakerConfig.enabled || self == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null) {
            if (self == null || !ShieldBreakerConfig.enabled) reset(self);
            return;
        }
        if (waitingForConfirmation) {
            confirmTicks--;
            if (pendingTarget == null || !pendingTarget.isAlive()) { finish(mc, false, "Target lost"); return; }
            if (ShieldBreakerConfig.breakConfirmation && !isShieldRaised(pendingTarget)) {
                finish(mc, true, "Shield use ended (observed)");
                return;
            }
            if (confirmTicks <= 0) finish(mc, false, "No shield-disable confirmation");
            return;
        }
        pruneReleasedActivations(mc);
        Player target = findShieldTarget(mc, self);
        if (target == null) { seenActivations.clear(); queuedTarget = null; return; }
        int id = target.getId();
        if (!seenActivations.contains(id)) {
            seenActivations.add(id);
            queuedTarget = target;
        }
        // Keep this activation queued until vanilla cooldown permits one attack.
        if (queuedTarget != target) return;
        int slot = findAxe(self);
        if (slot < 0) { notify(mc, "Shield detected: no hotbar axe"); queuedTarget = null; return; }
        if (!ShieldBreakerConfig.autoAttack) { notify(mc, "Shield detected"); queuedTarget = null; return; }
        if (self.distanceTo(target) > ShieldBreakerConfig.targetRange || self.getAttackStrengthScale(0.0F) < 1.0F) return;
        pendingTarget = target;
        queuedTarget = null;
        originalSlot = self.getInventory().getSelectedSlot();
        axeSlot = slot;
        if (ShieldBreakerConfig.autoAxeSwitch && ShieldBreakerConfig.visibleSlotSwitching) self.getInventory().setSelectedSlot(axeSlot);
        else if (!self.getMainHandItem().is(Items.IRON_AXE) && !self.getMainHandItem().is(Items.DIAMOND_AXE)
                && !self.getMainHandItem().is(Items.NETHERITE_AXE) && !self.getMainHandItem().is(Items.GOLDEN_AXE)
                && !self.getMainHandItem().is(Items.STONE_AXE) && !self.getMainHandItem().is(Items.WOODEN_AXE)) {
            finish(mc, false, "Axe switch disabled or axe not selected"); return;
        }
        // A normal client attack: vanilla validates reach, cooldown and server-side shield rules.
        mc.gameMode.attack(self, target);
        self.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        waitingForConfirmation = true;
        confirmTicks = 8;
    }

    private static void pruneReleasedActivations(Minecraft mc) {
        Iterator<Integer> it = seenActivations.iterator();
        while (it.hasNext()) {
            Entity entity = mc.level.getEntity(it.next());
            if (!(entity instanceof Player player) || !isShieldRaised(player)) it.remove();
        }
    }

    private static Player findShieldTarget(Minecraft mc, LocalPlayer self) {
        if (!ShieldBreakerConfig.instantDetection && !ShieldBreakerConfig.flickDetection) return null;
        if (ShieldBreakerConfig.flickDetection && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player p
                && p != self && p.isAlive() && isShieldRaised(p) && self.distanceTo(p) <= ShieldBreakerConfig.targetRange) return p;
        if (!ShieldBreakerConfig.instantDetection) return null;
        Player nearest = null;
        double effectiveRange = ShieldBreakerConfig.targetRange * (0.5 + ShieldBreakerConfig.sensitivity / 20.0);
        double best = effectiveRange * effectiveRange;
        for (Player p : mc.level.players()) {
            if (p == self || !p.isAlive() || !isShieldRaised(p)) continue;
            double d = self.distanceToSqr(p);
            if (d < best) { best = d; nearest = p; }
        }
        return nearest;
    }

    private static boolean isShieldRaised(Player p) {
        if (!p.isUsingItem()) return false;
        ItemStack use = p.getUseItem();
        return use.is(Items.SHIELD);
    }

    private static int findAxe(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            var item = p.getInventory().getItem(i).getItem();
            if (item == Items.WOODEN_AXE || item == Items.STONE_AXE || item == Items.IRON_AXE
                    || item == Items.GOLDEN_AXE || item == Items.DIAMOND_AXE || item == Items.NETHERITE_AXE) return i;
        }
        return -1;
    }

    private static void finish(Minecraft mc, boolean confirmed, String message) {
        if (mc.player != null && ShieldBreakerConfig.restorePreviousWeapon && originalSlot >= 0 && originalSlot < 9)
            mc.player.getInventory().setSelectedSlot(originalSlot);
        if (confirmed) notify(mc, "§a" + message);
        else if (ShieldBreakerConfig.notifications) notify(mc, "§e" + message);
        waitingForConfirmation = false; pendingTarget = null; queuedTarget = null; originalSlot = -1; axeSlot = -1; confirmTicks = 0;
    }
    private static void notify(Minecraft mc, String message) {
        if (ShieldBreakerConfig.notifications && mc.player != null) mc.player.displayClientMessage(Component.literal("§5[MoleFight] §f" + message), true);
    }
    private static void reset(LocalPlayer self) {
        if (self != null && waitingForConfirmation && ShieldBreakerConfig.restorePreviousWeapon && originalSlot >= 0 && originalSlot < 9)
            self.getInventory().setSelectedSlot(originalSlot);
        waitingForConfirmation = false; pendingTarget = null; queuedTarget = null; originalSlot = -1; axeSlot = -1; confirmTicks = 0; seenActivations.clear();
    }
}
