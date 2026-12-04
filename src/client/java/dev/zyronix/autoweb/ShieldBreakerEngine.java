package dev.zyronix.autoweb;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Client-side best-effort shield watcher. Detection is limited to shield-use
 * state replicated to this client; server-side shield-break confirmation is
 * not exposed authoritatively by vanilla client state.
 */
public final class ShieldBreakerEngine {
    private static Player pendingTarget, queuedTarget;
    private static int originalSlot = -1, axeSlot = -1, queuedAxeSlot = -1;
    private static boolean waitingForConfirmation, axeResolved;
    private static long activationDetectedAtNanos, confirmationDeadlineNanos;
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
            if (pendingTarget == null || !pendingTarget.isAlive()) { finish(mc, false, "Target lost"); return; }
            if (ShieldBreakerConfig.breakConfirmation && !isShieldRaised(pendingTarget)) {
                finish(mc, true, "Shield use ended; server-side break unverified");
                return;
            }
            if (System.nanoTime() >= confirmationDeadlineNanos) finish(mc, false, "No observable shield-use end");
            return;
        }

        pruneReleasedActivations(mc);
        Player target = findShieldTarget(mc, self);
        if (target == null) {
            seenActivations.clear(); queuedTarget = null; queuedAxeSlot = -1; axeResolved = false;
            activationDetectedAtNanos = 0L;
            return;
        }
        int id = target.getId();
        if (!seenActivations.contains(id)) {
            seenActivations.add(id);
            queuedTarget = target;
            queuedAxeSlot = -1;
            axeResolved = false;
            activationDetectedAtNanos = System.nanoTime();
            ShieldBreakerConfig.lastDetectionMs = 0;
            ShieldBreakerConfig.lastAxeSelectionMs = 0;
            ShieldBreakerConfig.lastEligibilityMs = 0;
            ShieldBreakerConfig.lastAttackExecutionMs = 0;
            ShieldBreakerConfig.lastConfirmationMs = 0;
            setDelayReason("Detected; processing client tick");
        }
        if (queuedTarget != target) return;

        long now = System.nanoTime();
        long elapsedMs = (now - activationDetectedAtNanos) / 1_000_000L;
        if (elapsedMs < ShieldBreakerConfig.delayMs) {
            setDelayReason("Configured delay");
            return;
        }
        if (!axeResolved) {
            long scanStart = System.nanoTime();
            queuedAxeSlot = findAxe(self);
            ShieldBreakerConfig.lastAxeSelectionMs = (System.nanoTime() - scanStart) / 1_000_000L;
            axeResolved = true;
        }
        if (queuedAxeSlot < 0) {
            setDelayReason("No hotbar axe");
            notify(mc, "Shield detected: no hotbar axe");
            queuedTarget = null;
            return;
        }
        if (!ShieldBreakerConfig.autoAttack) {
            setDelayReason("Auto Attack disabled");
            notify(mc, "Shield detected");
            queuedTarget = null;
            return;
        }
        if (self.distanceTo(target) > ShieldBreakerConfig.targetRange) {
            setDelayReason("Target outside configured range");
            return;
        }
        if (self.getAttackStrengthScale(0.0F) < 1.0F) {
            setDelayReason("Waiting for vanilla attack cooldown");
            return;
        }
        ShieldBreakerConfig.lastEligibilityMs = elapsedMs;
        setDelayReason("Attack eligible");

        originalSlot = self.getInventory().getSelectedSlot();
        axeSlot = queuedAxeSlot;
        if (ShieldBreakerConfig.autoAxeSwitch && ShieldBreakerConfig.visibleSlotSwitching)
            self.getInventory().setSelectedSlot(axeSlot);
        if (!isAxe(self.getMainHandItem())) {
            setDelayReason("Axe not selected; attack cancelled");
            queuedTarget = null;
            return;
        }

        pendingTarget = target;
        queuedTarget = null;
        long attackStart = System.nanoTime();
        VanillaAttack.attack(mc, self, target);
        ShieldBreakerConfig.lastAttackExecutionMs = (System.nanoTime() - attackStart) / 1_000_000L;
        waitingForConfirmation = true;
        confirmationDeadlineNanos = System.nanoTime() + 400_000_000L;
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

    private static boolean isAxe(ItemStack stack) {
        return stack.is(Items.WOODEN_AXE) || stack.is(Items.STONE_AXE) || stack.is(Items.IRON_AXE)
                || stack.is(Items.GOLDEN_AXE) || stack.is(Items.DIAMOND_AXE) || stack.is(Items.NETHERITE_AXE);
    }

    private static int findAxe(LocalPlayer p) {
        for (int i = 0; i < 9; i++) if (isAxe(p.getInventory().getItem(i))) return i;
        return -1;
    }

    private static void finish(Minecraft mc, boolean observed, String message) {
        if (mc.player != null && ShieldBreakerConfig.restorePreviousWeapon && originalSlot >= 0 && originalSlot < 9)
            mc.player.getInventory().setSelectedSlot(originalSlot);
        if (activationDetectedAtNanos != 0L)
            ShieldBreakerConfig.lastConfirmationMs = (System.nanoTime() - activationDetectedAtNanos) / 1_000_000L;
        if (ShieldBreakerConfig.diagnostics) {
            System.out.println("[MOLEFIGHT timing] detection=" + ShieldBreakerConfig.lastDetectionMs
                + "ms axe=" + ShieldBreakerConfig.lastAxeSelectionMs + "ms eligible="
                + ShieldBreakerConfig.lastEligibilityMs + "ms attack="
                + ShieldBreakerConfig.lastAttackExecutionMs + "ms confirmation="
                + ShieldBreakerConfig.lastConfirmationMs + "ms");
        }
        if (observed) notify(mc, "§e" + message);
        else if (ShieldBreakerConfig.notifications) notify(mc, "§e" + message);
        waitingForConfirmation = false; pendingTarget = null; queuedTarget = null;
        originalSlot = -1; axeSlot = -1; queuedAxeSlot = -1; axeResolved = false;
        activationDetectedAtNanos = 0L; confirmationDeadlineNanos = 0L;
    }

    private static void setDelayReason(String reason) {
        if (!reason.equals(ShieldBreakerConfig.lastDelayReason) && ShieldBreakerConfig.diagnostics)
            System.out.println("[MOLEFIGHT timing] " + reason);
        ShieldBreakerConfig.lastDelayReason = reason;
    }

    private static void notify(Minecraft mc, String message) {
        if (ShieldBreakerConfig.notifications) System.out.println("[MoleFight ShieldBreaker] " + message);
    }

    private static void reset(LocalPlayer self) {
        if (self != null && waitingForConfirmation && ShieldBreakerConfig.restorePreviousWeapon && originalSlot >= 0 && originalSlot < 9)
            self.getInventory().setSelectedSlot(originalSlot);
        waitingForConfirmation = false; pendingTarget = null; queuedTarget = null;
        originalSlot = -1; axeSlot = -1; queuedAxeSlot = -1; axeResolved = false;
        activationDetectedAtNanos = 0L; confirmationDeadlineNanos = 0L; seenActivations.clear();
    }
}
