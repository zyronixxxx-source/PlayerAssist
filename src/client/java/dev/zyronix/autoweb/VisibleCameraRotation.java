package dev.zyronix.autoweb;

import net.minecraft.client.player.LocalPlayer;

/** Shared visible camera rotation used by both web-placement engines. */
public final class VisibleCameraRotation {
    private VisibleCameraRotation() {}
    public static boolean rotateToward(LocalPlayer player, float yaw, float pitch, int speed, boolean smooth) {
        if (player == null) return false;
        float step = smooth ? Math.max(1, speed) : 180.0f;
        player.setYRot(stepAngle(player.getYRot(), yaw, step));
        player.setXRot(Math.max(-90.0f, Math.min(90.0f, stepAngle(player.getXRot(), pitch, step))));
        return aligned(player, yaw, pitch, 2.0f);
    }
    public static boolean aligned(LocalPlayer player, float yaw, float pitch, float tolerance) {
        return Math.abs(stepAngle(player.getYRot(), yaw, 180.0f) - player.getYRot()) <= tolerance
            && Math.abs(player.getXRot() - pitch) <= tolerance;
    }
    public static float stepAngle(float from, float to, float max) {
        float delta = ((to - from + 540.0f) % 360.0f) - 180.0f;
        return from + Math.max(-max, Math.min(max, delta));
    }
}
