package dev.zyronix.autoweb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;

/** Mirrors the vanilla client attack + hand-swing sequence without extra packets. */
public final class VanillaAttack {
    private VanillaAttack() {}
    public static void attack(Minecraft mc, LocalPlayer player, Entity target) {
        if (mc == null || mc.gameMode == null || player == null || target == null) return;
        mc.gameMode.attack(player, target);
        // Vanilla Minecraft's manual attack path swings the hand after gameMode.attack.
        player.swing(InteractionHand.MAIN_HAND);
    }
}
