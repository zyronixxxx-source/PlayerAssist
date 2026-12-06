package dev.zyronix.autoweb.mixin;

import dev.zyronix.autoweb.AutoWebEngine;
import dev.zyronix.autoweb.CombatModeController;
import dev.zyronix.autoweb.MoleFightEngine;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hooks authoritative server damage and block-state updates on the client packet listener. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "handleDamageEvent", at = @At("HEAD"))
    private void molefight$confirmServerDamage(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        CombatModeController.onDamageEvent(
                packet.entityId(), packet.sourceCauseId(), packet.sourceDirectId());
    }

    @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
    private void molefight$confirmSingleBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        forwardBlockUpdate(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("HEAD"))
    private void molefight$confirmChunkBlockUpdates(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        packet.runUpdates(this::forwardBlockUpdate);
    }

    private void forwardBlockUpdate(BlockPos pos, BlockState state) {
        AutoWebEngine.onServerBlockUpdate(pos, state);
        MoleFightEngine.onServerBlockUpdate(pos, state);
    }
}