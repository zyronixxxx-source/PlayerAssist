package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.PressurePlateBlock;

/** Chooses one web mode and dispatches only after client-observed damage. */
public final class CombatModeController {
    public enum Mode { HIT_WEB, PLATE_WEB }

    private static Player attackTarget;
    private static float healthBefore;
    private static int hurtTimeBefore;
    private static boolean damageEventConfirmed;
    private static int confirmationTicks;
    private static boolean awaitingConfirmation;
    private static final int HIT_CONFIRMATION_TIMEOUT = 8;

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
        // Otherwise a rapid second attack could be discarded and its TAIL hook
        // could accidentally erase the first pending target.
        if (awaitingConfirmation) {
            if (attackTarget == target) return;
            System.out.println("[MOLEFIGHT] Replacing unconfirmed target with newer attack");
            clearPending();
        }

        attackTarget = target;
        healthBefore = target.getHealth() + target.getAbsorptionAmount();
        hurtTimeBefore = target.hurtTime;
        damageEventConfirmed = false;
        confirmationTicks = 0;
        awaitingConfirmation = true;
        System.out.println("[MOLEFIGHT] Attack observed; waiting for damage confirmation"
                + " (health=" + healthBefore + ", hurtTime=" + hurtTimeBefore + ")");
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
            System.out.println("[MOLEFIGHT] Server-replicated hurt event confirmed; dispatching "
                    + selectedMode(mc.player));
            if (selectedMode(mc.player) == Mode.PLATE_WEB) MoleFightEngine.onPlayerHit(target);
            else AutoWebEngine.onPlayerHit(target);
            return;
        }

        if (++confirmationTicks >= HIT_CONFIRMATION_TIMEOUT) {
            System.out.println("[MOLEFIGHT] No replicated hurt event; no placement triggered"
                    + " (hurtBefore=" + hurtTimeBefore + ", hurtNow=" + target.hurtTime + ")");
            clearPending();
        }
    }

    /** Called by the entity-event mixin when the server replicates hurt status 2. */
    public static void onHurtAnimation(Player target) {
        if (awaitingConfirmation && target != null && target == attackTarget) {
            damageEventConfirmed = true;
        }
    }

    private static void clearPending() {
        attackTarget = null;
        awaitingConfirmation = false;
        damageEventConfirmed = false;
        confirmationTicks = 0;
    }
}
