package com.webmaster.sim;

/**
 * Least-squares estimate of the real horizontal launch velocity from observed server positions.
 * In free flight, displacement after t ticks is the launch velocity times a known drag series,
 * so each sample (t, displacement) constrains it directly.
 */
public final class KnockbackFit {
    private static final double PRIOR_WEIGHT = 0.5;

    private final double groundFriction; // friction of the first tick, 1.0 when launched airborne
    private final Ballistics.Vec model;
    private double sumX;
    private double sumZ;
    private double weight;
    private int samples;

    public KnockbackFit(Ballistics.Vec model, boolean launchedFromGround, double blockFriction) {
        this.model = model;
        this.groundFriction = launchedFromGround ? blockFriction : 1.0;
    }

    /** Horizontal velocity remaining after t ticks, as a fraction of launch velocity. */
    public double velocityFactor(int t) {
        if (t <= 0) return 1.0;
        return groundFriction * Math.pow(Ballistics.AIR_DRAG, t);
    }

    /** Horizontal distance covered in t ticks per unit of launch velocity. */
    public double travelFactor(int t) {
        double sum = 0;
        for (int i = 0; i < t; i++) sum += velocityFactor(i);
        return sum;
    }

    public void add(int t, Ballistics.Vec displacement) {
        double s = travelFactor(t);
        sumX += s * displacement.x();
        sumZ += s * displacement.z();
        weight += s * s;
        samples++;
    }

    public int samples() { return samples; }

    /** Fitted launch velocity, pulled towards the model while evidence is thin. */
    public Ballistics.Vec velocity() {
        return new Ballistics.Vec(
                (PRIOR_WEIGHT * model.x() + sumX) / (PRIOR_WEIGHT + weight),
                model.y(),
                (PRIOR_WEIGHT * model.z() + sumZ) / (PRIOR_WEIGHT + weight));
    }

    /** State velocity after t ticks of free flight, used to restart the simulation mid-air. */
    public Ballistics.Vec velocityAt(int t, double gravity) {
        Ballistics.Vec v = velocity();
        double vy = v.y();
        for (int i = 0; i < t; i++) vy = (vy - gravity) * Ballistics.VERTICAL_DRAG;
        return new Ballistics.Vec(v.x() * velocityFactor(t), vy, v.z() * velocityFactor(t));
    }

    /** Which of the first few ticks of a path best matches the height of a first sample. */
    public static int timeByHeight(Ballistics.Trajectory path, double y) {
        int best = 1;
        for (int t = 2; t < Math.min(6, path.steps().size()); t++) {
            if (Math.abs(path.steps().get(t).pos().y() - y) < Math.abs(path.steps().get(best).pos().y() - y)) best = t;
        }
        return best;
    }
}
