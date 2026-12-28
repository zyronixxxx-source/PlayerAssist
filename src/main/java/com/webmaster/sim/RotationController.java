package com.webmaster.sim;

/** Damped, speed-limited yaw/pitch interpolation, advanced once per rendered frame. */
public final class RotationController {
    private float yawVelocity;
    private float pitchVelocity;

    public record Angles(float yaw, float pitch) {}

    public void reset() {
        yawVelocity = 0;
        pitchVelocity = 0;
    }

    /**
     * Critically damped ease towards the target: accelerates gently, slows into the aim point and
     * does not overshoot. Frame-rate independent, and yaw and pitch arrive together.
     *
     * @param maxSpeed   degrees per second
     * @param smoothTime seconds; larger is softer
     * @param dt         seconds since the previous call
     */
    public Angles smooth(float yaw, float pitch, float targetYaw, float targetPitch,
                         float maxSpeed, float smoothTime, float dt) {
        float omega = 2.0f / smoothTime;
        float x = omega * dt;
        float decay = 1.0f / (1.0f + x + 0.48f * x * x + 0.235f * x * x * x);

        float toYaw = wrap(targetYaw - yaw);
        float toPitch = targetPitch - pitch;
        float changeYaw = -toYaw;
        float changePitch = -toPitch;
        float dist = (float) Math.hypot(changeYaw, changePitch);
        float limit = maxSpeed * smoothTime;
        if (dist > limit) {
            changeYaw *= limit / dist;
            changePitch *= limit / dist;
        }

        float tempYaw = (yawVelocity + omega * changeYaw) * dt;
        float tempPitch = (pitchVelocity + omega * changePitch) * dt;
        yawVelocity = (yawVelocity - omega * tempYaw) * decay;
        pitchVelocity = (pitchVelocity - omega * tempPitch) * decay;
        float moveYaw = -changeYaw + (changeYaw + tempYaw) * decay;
        float movePitch = -changePitch + (changePitch + tempPitch) * decay;

        // Never travel past the target.
        if (toYaw * (moveYaw - toYaw) + toPitch * (movePitch - toPitch) > 0) {
            moveYaw = toYaw;
            movePitch = toPitch;
            reset();
        }
        return new Angles(yaw + moveYaw, Math.max(-90.0f, Math.min(90.0f, pitch + movePitch)));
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
