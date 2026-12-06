package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.PressurePlateBlock;

/** Chooses one web mode and only dispatches after a client-observed hit confirmation. */
public final class CombatModeController {
    public enum Mode { HIT_WEB, PLATE_WEB }

    private static Player attackTarget;
    private static float healthBefore;
    private static int hurtTimeBefore;
    private static int confirmationTicks;
    private static boolean awaitingConfirmation;
    private static final int HIT_CONFIRMATION_TIMEOUT = 5;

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

    /** Accept conventional melee weapons; ranged tools never arm a web sequence. */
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

    /** Called at attack HEAD, before vanilla/client prediction can alter hurt state. */
    public static void capturePreAttack(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (!isEnabled() || mc.player == null || target == null || target == mc.player
                || !target.isAlive() || awaitingConfirmation) return;
        if (!isMeleeWeapon(mc.player.getMainHandItem())
                || mc.player.distanceTo(target) > 4.5f) return;
        attackTarget = target;
        healthBefore = target.getHealth() + target.getAbsorptionAmount();
        hurtTimeBefore = target.hurtTime;
        confirmationTicks = 0;
        awaitingConfirmation = true;
    }

    /** Called at attack TAIL; deliberately does not start either engine. */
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
        boolean healthDropped = healthNow < healthBefore - 0.001f;
        boolean hurtStateAdvanced = target.hurtTime > hurtTimeBefore && target.hurtTime > 0;
        // Require both independent client-side signals. Health loss alone can be
        // caused by unrelated fall/fire damage during the confirmation window.
        if (healthDropped && hurtStateAdvanced) {
            clearPending();
            if (selectedMode(mc.player) == Mode.PLATE_WEB) MoleFightEngine.onPlayerHit(target);
            else AutoWebEngine.onPlayerHit(target);
            return;
        }
        if (++confirmationTicks >= HIT_CONFIRMATION_TIMEOUT) clearPending();
    }

    private static void clearPending() {
        attackTarget = null;
        awaitingConfirmation = false;
        confirmationTicks = 0;
    }
}
