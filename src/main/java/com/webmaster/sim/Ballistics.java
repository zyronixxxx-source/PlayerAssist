package com.webmaster.sim;

import java.util.ArrayList;
import java.util.List;

/** Pure-Java knockback + ballistic simulation. No Minecraft imports, so it is unit-testable. */
public final class Ballistics {
    private Ballistics() {}

    public static final double DEFAULT_GRAVITY = 0.08;
    public static final double VERTICAL_DRAG = 0.98;
    public static final double AIR_DRAG = 0.91;

    public record Vec(double x, double y, double z) {
        public Vec add(Vec o) { return new Vec(x + o.x, y + o.y, z + o.z); }
        public Vec sub(Vec o) { return new Vec(x - o.x, y - o.y, z - o.z); }
        public Vec scale(double s) { return new Vec(x * s, y * s, z * s); }
        public double distSq(Vec o) {
            Vec d = sub(o);
            return d.x * d.x + d.y * d.y + d.z * d.z;
        }
    }

    /** The world as the simulator sees it. */
    public interface World {
        /** Clips a movement of a box (feet at pos) against block collision shapes. */
        Vec collide(Vec pos, double width, double height, Vec movement);

        /** Slipperiness of the block that affects a grounded entity at pos (0.6 for normal blocks). */
        float friction(Vec pos);

        /** True where ballistic physics stops applying: fluids, ladders, webs, unloaded chunks. */
        boolean disrupts(Vec pos, double width, double height);
    }

    /** One simulated tick: state after the move. velocity is what carries into the next tick. */
    public record Step(Vec pos, Vec velocity, boolean onGround) {}

    public enum Outcome { LANDED, DISRUPTED, HORIZON }

    /** steps.get(0) is the start state; steps.get(i) is i ticks later. */
    public record Trajectory(List<Step> steps, Outcome outcome) {
        public Step last() { return steps.get(steps.size() - 1); }

        /** Index of the step closest to an observed position, never earlier than from. */
        public int closestIndex(Vec observed, int from) {
            int best = Math.max(0, Math.min(from, steps.size() - 1));
            for (int i = best + 1; i < steps.size(); i++) {
                if (steps.get(i).pos().distSq(observed) < steps.get(best).pos().distSq(observed)) best = i;
            }
            return best;
        }
    }

    /**
     * Mirrors vanilla LivingEntity knockback: halve the old velocity, subtract the normalized
     * (dirX, dirZ) scaled by strength, and lift grounded targets (capped at 0.4).
     * (dirX, dirZ) points from the target TOWARDS the source of the knockback.
     */
    public static Vec knockback(Vec velocity, double strength, double dirX, double dirZ,
                                boolean onGround, double resistance) {
        strength *= 1.0 - resistance;
        double len = Math.sqrt(dirX * dirX + dirZ * dirZ);
        if (strength <= 0 || len < 1.0e-5) return velocity;
        double nx = dirX / len * strength;
        double nz = dirZ / len * strength;
        double y = onGround ? Math.min(0.4, velocity.y() / 2.0 + strength) : velocity.y();
        return new Vec(velocity.x() / 2.0 - nx, y, velocity.z() / 2.0 - nz);
    }

    /** Steps the entity forward until it lands, is disrupted, or maxTicks elapse. */
    public static Trajectory simulate(World world, Vec start, Vec velocity, boolean onGround,
                                      double width, double height, double gravity, int maxTicks) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(start, velocity, onGround));
        Vec pos = start;
        Vec vel = velocity;
        boolean ground = onGround;
        boolean airborne = !onGround;

        for (int tick = 0; tick < maxTicks; tick++) {
            // Vanilla samples ground friction BEFORE moving, so the first knockback tick is draggy.
            double drag = AIR_DRAG * (ground ? world.friction(pos) : 1.0);
            Vec moved = world.collide(pos, width, height, vel);
            boolean hitX = Math.abs(moved.x() - vel.x()) > 1.0e-7;
            boolean hitY = Math.abs(moved.y() - vel.y()) > 1.0e-7;
            boolean hitZ = Math.abs(moved.z() - vel.z()) > 1.0e-7;
            pos = pos.add(moved);
            ground = hitY && vel.y() < 0;

            double vy = hitY ? 0 : vel.y();
            vel = new Vec(
                    (hitX ? 0 : vel.x()) * drag,
                    (vy - gravity) * VERTICAL_DRAG,
                    (hitZ ? 0 : vel.z()) * drag);
            steps.add(new Step(pos, vel, ground));

            if (!ground) airborne = true;
            if (world.disrupts(pos, width, height)) return new Trajectory(steps, Outcome.DISRUPTED);
            if (ground && airborne) return new Trajectory(steps, Outcome.LANDED);
        }
        return new Trajectory(steps, Outcome.HORIZON);
    }
}
