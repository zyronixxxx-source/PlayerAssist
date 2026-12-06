package dev.zyronix.autoweb.mixin;

import dev.zyronix.autoweb.CombatModeController;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes the server-replicated hurt animation for the captured attack target. */
@Mixin(Entity.class)
public abstract class EntityHurtEventMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void molefight$confirmReplicatedHurt(byte eventId, CallbackInfo ci) {
        if (eventId == 2 && (Object) this instanceof Player victim) {
            CombatModeController.onHurtAnimation(victim);
        }
    }
}
