package dev.zyronix.autoweb;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

public final class TriggerBotEngine {
    private TriggerBotEngine() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(TriggerBotEngine::tick); }

    private static void tick(Minecraft mc) {
        if (!TriggerBotConfig.enabled || mc.player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null) return;
        if (!(mc.hitResult instanceof EntityHitResult hit)) return;
        Entity entity = hit.getEntity();
        if (TriggerBotConfig.targetPlayersOnly && !(entity instanceof Player)) return;
        if (!(entity instanceof Player target) || target == mc.player || !target.isAlive()) return;
        LocalPlayer player = mc.player;
        if (player.distanceTo(target) > TriggerBotConfig.range) return;
        float cooldown = player.getAttackStrengthScale(0.0F);
        float required = TriggerBotConfig.attackCooldownPercent / 100.0F;
        if (cooldown < required) return;

        boolean critNow = canCritical(player);
        switch (TriggerBotConfig.mode) {
            case CRITICAL -> {
                if (!critNow) {
                    if (TriggerBotConfig.autoJump && player.onGround()) player.jumpFromGround();
                    return;
                }
                if (cooldown < TriggerBotConfig.criticalCooldownPercent / 100.0F) return;
                mc.gameMode.attack(player, target);
            }
            case COMBO -> mc.gameMode.attack(player, target);
            case HYBRID -> {
                if (TriggerBotConfig.criticalPriority && critNow
                        && cooldown >= TriggerBotConfig.criticalCooldownPercent / 100.0F) {
                    mc.gameMode.attack(player, target);
                } else {
                    // No extra delay: use the first tick the normal attack cooldown is ready.
                    mc.gameMode.attack(player, target);
                }
            }
        }
    }

    private static boolean canCritical(LocalPlayer p) {
        return !p.onGround()
                && p.fallDistance > 0.0F
                && !p.isInWater()
                && !p.isInLava()
                && !p.onClimbable()
                && !p.isPassenger()
                && !p.isSprinting()
                && !p.hasEffect(MobEffects.BLINDNESS);
    }
}