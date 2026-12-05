package dev.zyronix.autoweb.mixin;

import dev.zyronix.autoweb.AutoWebConfig;
import dev.zyronix.autoweb.AutoWebEngine;
import dev.zyronix.autoweb.MoleFightConfig;
import dev.zyronix.autoweb.MoleFightEngine;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "attack", at = @At("TAIL"))
    private void molefight$afterAttack(Player player, Entity target, CallbackInfo ci) {
        if (!(target instanceof Player victim)) return;

        // Exactly one module may claim an attack. Never queue both engines for
        // the same hit or let them compete for the shared visible camera.
        if (AutoWebConfig.enabled) {
            AutoWebEngine.onPlayerHit(victim);
        } else if (MoleFightConfig.enabled) {
            MoleFightEngine.onPlayerHit(victim);
        }
    }
}
