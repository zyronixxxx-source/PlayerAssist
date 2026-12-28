package com.webmaster.sim;

/** Damped, speed-limited yaw/pitch interpolation, advanced once per client tick. */
public final class RotationController {
    private float yawVelocity;
    private float pitchVelocity;

    public record Angles(float yaw, float pitch) {}

    public void reset() {
        yawVelocity = 0;
        pitchVelocity = 0;
    }

    /**
     * @param speed      maximum degrees turned per tick
     * @param smoothness 0 = instant acceleration, towards 1 = heavier easing
     */
    public Angles step(float yaw, float pitch, float targetYaw, float targetPitch,
                       float speed, float smoothness) {
        float dYaw = wrap(targetYaw - yaw);
        float dPitch = targetPitch - pitch;
        float dist = (float) Math.hypot(dYaw, dPitch);
        float scale = dist > speed ? speed / dist : 1.0f;
        float blend = 1.0f - Math.max(0.0f, Math.min(0.9f, smoothness));

        yawVelocity += (dYaw * scale - yawVelocity) * blend;
        pitchVelocity += (dPitch * scale - pitchVelocity) * blend;
        yawVelocity = noOvershoot(yawVelocity, dYaw);
        pitchVelocity = noOvershoot(pitchVelocity, dPitch);

        float newPitch = Math.max(-90.0f, Math.min(90.0f, pitch + pitchVelocity));
        return new Angles(yaw + yawVelocity, newPitch);
    }

    private static float noOvershoot(float velocity, float delta) {
        if (velocity * delta > 0 && Math.abs(velocity) > Math.abs(delta)) return delta;
        return velocity;
    }

    public static float wrap(float degrees) {
        float d = degrees % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }

    /** Yaw and pitch that look from the eye at a point, in Minecraft's convention. */
    public static Angles lookAt(Ballistics.Vec eye, Ballistics.Vec point) {
        Ballistics.Vec d = point.sub(eye);
        double horizontal = Math.sqrt(d.x() * d.x() + d.z() * d.z());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x(), d.z()));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y(), horizontal));
        return new Angles(yaw, pitch);
    }
}
