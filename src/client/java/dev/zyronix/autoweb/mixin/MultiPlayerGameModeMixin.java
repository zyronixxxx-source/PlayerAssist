package dev.zyronix.autoweb.mixin;

import dev.zyronix.autoweb.AutoWebEngine;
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
    private void hitweb$afterAttack(Player player, Entity target, CallbackInfo ci) {
        if (target instanceof Player victim) {
            AutoWebEngine.onPlayerHit(victim);
            MoleFightEngine.onPlayerHit(victim);
        }
    }
}
