package com.webmaster.hitweb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/** Cobweb lookup, slot swapping and the block-use interaction. */
final class HotbarHelper {
    private int previousSlot = -1;
    private int webSlot = -1;
    private int restoreTicks;

    static int findCobweb(LocalPlayer player) {
        int selected = player.getInventory().getSelectedSlot();
        if (player.getInventory().getItem(selected).is(Items.COBWEB)) return selected;
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.COBWEB)) return slot;
        }
        return -1;
    }

    /**
     * Selects the cobweb and uses it on the hit face. useItemOn itself syncs the carried slot
     * to the server before sending the use packet, so the two cannot arrive out of order.
     */
    boolean place(Minecraft client, int slot, BlockHitResult hit, boolean swapBack, int delay) {
        LocalPlayer player = client.player;
        ItemStack stack = player.getInventory().getItem(slot);
        if (!stack.is(Items.COBWEB) || player.getCooldowns().isOnCooldown(stack)) return false;
        if (!player.mayUseItemAt(hit.getBlockPos().relative(hit.getDirection()), hit.getDirection(), stack)) {
            return false;
        }

        int current = player.getInventory().getSelectedSlot();
        if (current != slot) {
            if (previousSlot == -1) previousSlot = current;
            player.getInventory().setSelectedSlot(slot);
        }
        webSlot = slot;

        InteractionResult result = client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.Success success
                && success.swingSource() == InteractionResult.SwingSource.CLIENT) {
            player.swing(InteractionHand.MAIN_HAND);
        }

        if (!swapBack) previousSlot = -1;
        restoreTicks = delay;
        if (delay == 0) restore(player);
        return result.consumesAction();
    }

    void tick(LocalPlayer player) {
        if (previousSlot == -1) return;
        if (restoreTicks > 0) restoreTicks--;
        if (restoreTicks == 0) restore(player);
    }

    private void restore(LocalPlayer player) {
        // If the user already switched slots by hand, leave their choice alone.
        if (previousSlot != -1 && player.getInventory().getSelectedSlot() == webSlot) {
            player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
    }

    void forget() {
        previousSlot = -1;
    }
}
