package dev.zyronix.autoweb;

import net.minecraft.client.player.LocalPlayer;

/**
 * Shared visible camera rotation used by both web-placement engines.
 *
 * Uses a bounded damped-spring controller instead of a constant per-tick
 * angle step. This gives the camera acceleration and deceleration while
 * retaining a hard speed cap and an exact final alignment check.
 */
public final class VisibleCameraRotation {
    private static final float ALIGNMENT_TOLERANCE = 1.5f;
    private static final float SPRING_STRENGTH = 0.22f;
    private static final float DAMPING = 0.65f;

    private static float yawVelocity;
    private static float pitchVelocity;
    private static float lastTargetYaw;
    private static float lastTargetPitch;
    private static boolean hasTarget;
    private static String rotationOwner;

    /** Acquire exclusive camera control so HitWeb and PlateWeb cannot fight. */
    public static boolean acquire(String owner) {
        if (owner == null || owner.isBlank()) return false;
        if (rotationOwner == null || rotationOwner.equals(owner)) {
            rotationOwner = owner;
            return true;
        }
        return false;
    }

    public static void release(String owner) {
        if (owner != null && owner.equals(rotationOwner)) {
            rotationOwner = null;
            yawVelocity = 0.0f;
            pitchVelocity = 0.0f;
            hasTarget = false;
        }
    }

    private VisibleCameraRotation() {}

    public static boolean rotateToward(String owner, LocalPlayer player, float yaw, float pitch,
                                       int speed, boolean smooth) {
        if (player == null || owner == null || !owner.equals(rotationOwner)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return false;

        yaw = wrapDegrees(yaw);
        pitch = clamp(pitch, -90.0f, 90.0f);

        if (!smooth) {
            yawVelocity = 0.0f;
            pitchVelocity = 0.0f;
            hasTarget = false;
            player.setYRot(yaw);
            player.setXRot(pitch);
            return aligned(player, yaw, pitch, ALIGNMENT_TOLERANCE);
        }

        // A completely different destination should not inherit momentum
        // from the previous target. Small target updates retain smooth motion.
        if (!hasTarget
                || Math.abs(wrapDegrees(yaw - lastTargetYaw)) > 45.0f
                || Math.abs(pitch - lastTargetPitch) > 35.0f) {
            yawVelocity = 0.0f;
            pitchVelocity = 0.0f;
        }
        lastTargetYaw = yaw;
        lastTargetPitch = pitch;
        hasTarget = true;

        float maxSpeed = clamp(speed, 1.0f, 45.0f);
        float maxAcceleration = Math.max(0.75f, maxSpeed * 0.25f);

        float yawError = wrapDegrees(yaw - player.getYRot());
        float pitchError = pitch - player.getXRot();

        yawVelocity = springVelocity(yawError, yawVelocity, maxSpeed, maxAcceleration);
        pitchVelocity = springVelocity(pitchError, pitchVelocity, maxSpeed, maxAcceleration);

        float nextYaw = player.getYRot() + yawVelocity;
        float nextPitch = clamp(player.getXRot() + pitchVelocity, -90.0f, 90.0f);

        // Prevent a final one-tick overshoot and settle exactly on target.
        if (Math.abs(yawError) <= Math.max(0.35f, Math.abs(yawVelocity))) {
            nextYaw = yaw;
            yawVelocity = 0.0f;
        } else if (Math.signum(wrapDegrees(yaw - nextYaw)) != Math.signum(yawError)) {
            nextYaw = yaw;
            yawVelocity = 0.0f;
        }

        if (Math.abs(pitchError) <= Math.max(0.35f, Math.abs(pitchVelocity))) {
            nextPitch = pitch;
            pitchVelocity = 0.0f;
        } else if (Math.signum(pitch - nextPitch) != Math.signum(pitchError)) {
            nextPitch = pitch;
            pitchVelocity = 0.0f;
        }

        player.setYRot(wrapDegrees(nextYaw));
        player.setXRot(nextPitch);

        boolean done = aligned(player, yaw, pitch, ALIGNMENT_TOLERANCE);
        if (done) {
            yawVelocity = 0.0f;
            pitchVelocity = 0.0f;
        }
        return done;
    }

    private static float springVelocity(float error, float velocity,
                                        float maxSpeed, float maxAcceleration) {
        float acceleration = clamp(
                error * SPRING_STRENGTH - velocity * DAMPING,
                -maxAcceleration, maxAcceleration);
        return clamp(velocity + acceleration, -maxSpeed, maxSpeed);
    }

    public static boolean aligned(LocalPlayer player, float yaw, float pitch, float tolerance) {
        if (player == null) return false;
        return Math.abs(wrapDegrees(yaw - player.getYRot())) <= tolerance
                && Math.abs(player.getXRot() - pitch) <= tolerance;
    }

    public static float stepAngle(float from, float to, float max) {
        float delta = wrapDegrees(to - from);
        return from + clamp(delta, -max, max);
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;
        return angle;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
