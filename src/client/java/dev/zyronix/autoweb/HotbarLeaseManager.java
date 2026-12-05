package dev.zyronix.autoweb;

import net.minecraft.client.player.LocalPlayer;

/**
 * Shared, single-owner hotbar lease for HitWeb and PlateWeb.
 *
 * The lease snapshots the user's slot once, validates ownership before every
 * interaction, and does not overwrite a slot change made by the user/server.
 */
public final class HotbarLeaseManager {
    private static String owner;
    private static LocalPlayer leasedPlayer;
    private static int restoreSlot = -1;
    private static int activeSlot = -1;
    private static int readyTick;

    private HotbarLeaseManager() {}

    public static boolean acquire(LocalPlayer player, String requestedOwner, int slot, int delayTicks) {
        if (player == null || requestedOwner == null || requestedOwner.isBlank()
                || slot < 0 || slot >= 9) return false;
        if (owner != null && !owner.equals(requestedOwner)) return false;
        if (owner == null) {
            owner = requestedOwner;
            leasedPlayer = player;
            restoreSlot = player.getInventory().getSelectedSlot();
            activeSlot = -1;
        }
        if (leasedPlayer != player) return false;
        return select(player, requestedOwner, slot, delayTicks);
    }

    public static boolean select(LocalPlayer player, String requestedOwner, int slot, int delayTicks) {
        if (player == null || !owns(requestedOwner) || leasedPlayer != player
                || slot < 0 || slot >= 9) return false;
        if (activeSlot != slot) {
            activeSlot = slot;
            readyTick = player.tickCount + Math.max(0, delayTicks);
            player.getInventory().setSelectedSlot(slot);
        }
        return player.getInventory().getSelectedSlot() == slot;
    }

    public static boolean ownsAndReady(LocalPlayer player, String requestedOwner, int slot) {
        return player != null && owns(requestedOwner) && leasedPlayer == player
                && activeSlot == slot && player.tickCount >= readyTick
                && player.getInventory().getSelectedSlot() == slot;
    }

    public static boolean owns(String requestedOwner) {
        return owner != null && owner.equals(requestedOwner);
    }

    /**
     * Restore only if the leased slot is still selected. If a user or server
     * changed the slot during the operation, preserve that newer selection.
     */
    public static void release(String requestedOwner, boolean restore) {
        if (!owns(requestedOwner)) return;
        if (restore && leasedPlayer != null && restoreSlot >= 0 && restoreSlot < 9
                && leasedPlayer.getInventory().getSelectedSlot() == activeSlot) {
            leasedPlayer.getInventory().setSelectedSlot(restoreSlot);
        }
        owner = null;
        leasedPlayer = null;
        restoreSlot = -1;
        activeSlot = -1;
        readyTick = 0;
    }

    public static void release(String requestedOwner) {
        release(requestedOwner, false);
    }
}
