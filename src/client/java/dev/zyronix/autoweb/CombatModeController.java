package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.PressurePlateBlock;

/** Chooses one web mode and dispatches only after a server-attributed direct melee damage event. */
public final class CombatModeController {
    public enum Mode { HIT_WEB, PLATE_WEB }

    private static Player attackTarget;
    private static boolean damageEventConfirmed;
    private static int confirmationTicks;
    private static boolean awaitingConfirmation;
    private static final int HIT_CONFIRMATION_TIMEOUT = 20;

    private CombatModeController() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CombatModeController::tick);
    }

    public static Mode selectedMode() {
        return selectedMode(Minecraft.getInstance().player);
    }

    public static Mode selectedMode(LocalPlayer player) {
        if (player == null) return Mode.HIT_WEB;
        for (int slot = 0; slot < 9; slot++) {
            var stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() instanceof PressurePlateBlock) return Mode.PLATE_WEB;
        }
        return Mode.HIT_WEB;
    }

    public static boolean isEnabled() { return AutoWebConfig.enabled || MoleFightConfig.enabled; }

    public static boolean isMeleeWeapon(ItemStack stack) {
        return stack != null && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES));
    }

    public static void setEnabled(boolean enabled) {
        AutoWebConfig.enabled = enabled;
        MoleFightConfig.enabled = enabled;
        AutoWebConfig.save();
        MoleFightConfig.save();
        if (!enabled) clearPending();
    }

    /** Snapshot the victim before vanilla attack processing. */
    public static void capturePreAttack(Player target) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer attacker = mc.player;
        if (!isEnabled() || attacker == null || target == null || target == attacker
                || !target.isAlive() || !isMeleeWeapon(attacker.getMainHandItem())
                || attacker.distanceTo(target) > 4.5f) return;

        // A newer attack on a different target supersedes an unconfirmed one.
        if (awaitingConfirmation) {
            if (attackTarget == target) return;
            System.out.println("[MOLEFIGHT] Replacing unconfirmed target with newer attack");
            clearPending();
        }

        attackTarget = target;
        damageEventConfirmed = false;
        confirmationTicks = 0;
        awaitingConfirmation = true;
        System.out.println("[MOLEFIGHT] Attack observed; waiting for server-attributed melee damage");
    }

    /**
     * Called from ClientPacketListener.handleDamageEvent.
     * Minecraft's packet stores optional entity IDs as entityId + 1 (zero means absent).
     * Requiring both cause and direct entity to be the local player rejects projectiles
     * and damage caused by another entity during the pending-hit window.
     */
    public static void onDamageEvent(int damagedEntityId, int sourceCauseId, int sourceDirectId) {
        LocalPlayer attacker = Minecraft.getInstance().player;
        if (!awaitingConfirmation || attacker == null || attackTarget == null) return;
        int expectedSourceId = attacker.getId() + 1;
        if (attackTarget.getId() == damagedEntityId
                && sourceCauseId == expectedSourceId
                && sourceDirectId == expectedSourceId) {
            damageEventConfirmed = true;
        }
    }

    private static void tick(Minecraft mc) {
        if (!awaitingConfirmation) return;
        if (!isEnabled() || mc.player == null || mc.level == null || attackTarget == null
                || attackTarget.isRemoved() || !attackTarget.isAlive()) {
            clearPending();
            return;
        }

        Player target = attackTarget;
        if (damageEventConfirmed) {
            clearPending();
            Mode mode = selectedMode(mc.player);
            System.out.println("[MOLEFIGHT] Server-confirmed direct melee damage; dispatching " + mode);
            if (mode == Mode.PLATE_WEB) MoleFightEngine.onPlayerHit(target);
            else AutoWebEngine.onPlayerHit(target);
            return;
        }

        if (++confirmationTicks >= HIT_CONFIRMATION_TIMEOUT) {
            System.out.println("[MOLEFIGHT] No matching server damage event; no placement triggered");
            clearPending();
        }
    }

    private static void clearPending() {
        attackTarget = null;
        awaitingConfirmation = false;
        damageEventConfirmed = false;
        confirmationTicks = 0;
    }
}