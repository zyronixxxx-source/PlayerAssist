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
                || !target.isAlive() || awaitingConfirmation
                || !isMeleeWeapon(attacker.getMainHandItem())
                || attacker.distanceTo(target) > 4.5f) return;

        attackTarget = target;
        healthBefore = target.getHealth() + target.getAbsorptionAmount();
        hurtTimeBefore = target.hurtTime;
        confirmationTicks = 0;
        awaitingConfirmation = true;
        System.out.println("[MOLEFIGHT] Attack observed; waiting for damage confirmation"
                + " (health=" + healthBefore + ", hurtTime=" + hurtTimeBefore + ")");
    }

    /** The attack method returning is not itself proof of a successful hit. */
    public static void markAttackReturned(Player target) {
        if (awaitingConfirmation && attackTarget != target) clearPending();
    }

    private static void tick(Minecraft mc) {
        if (!awaitingConfirmation) return;
        if (!isEnabled() || mc.player == null || mc.level == null || attackTarget == null
                || attackTarget.isRemoved() || !attackTarget.isAlive()) {
            clearPending();
            return;
        }

        Player target = attackTarget;
        float healthNow = target.getHealth() + target.getAbsorptionAmount();
        // Remote player health is not reliably synchronized to the client in
        // multiplayer. Requiring a health decrease here silently blocks every
        // placement on many servers. The replicated hurt animation is the
        // client-visible confirmation signal: it must start or reset after
        // the pre-attack snapshot.
        boolean hurtConfirmed = target.hurtTime > 0
                && (hurtTimeBefore == 0 || target.hurtTime > hurtTimeBefore);
        if (hurtConfirmed) {
            clearPending();
            System.out.println("[MOLEFIGHT] Damage confirmed; dispatching "
                    + selectedMode(mc.player));
            if (selectedMode(mc.player) == Mode.PLATE_WEB) MoleFightEngine.onPlayerHit(target);
            else AutoWebEngine.onPlayerHit(target);
            return;
        }

        if (++confirmationTicks >= HIT_CONFIRMATION_TIMEOUT) {
            System.out.println("[MOLEFIGHT] Attack not confirmed; no placement triggered"
                    + " (hurtBefore=" + hurtTimeBefore + ", hurtNow=" + target.hurtTime
                    + ", healthBefore=" + healthBefore + ", healthNow=" + healthNow + ")");
            clearPending();
        }
    }

    private static void clearPending() {
        attackTarget = null;
        awaitingConfirmation = false;
        confirmationTicks = 0;
    }
}
