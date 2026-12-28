package com.webmaster.hitweb;

import com.webmaster.module.Module;
import com.webmaster.module.Setting.Slider;
import com.webmaster.module.Setting.Toggle;
import com.webmaster.sim.Ballistics;
import com.webmaster.sim.KnockbackFit;
import com.webmaster.sim.RotationController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class HitWebModule extends Module {
    private final Slider rotationSpeed = add(new Slider("turnSpeed", "Rotation speed (max deg/tick)", 25, 5, 90, 5));
    private final Slider smoothness = add(new Slider("turnSmoothing", "Smoothness", 0.40, 0, 0.85, 0.05));
    private final Toggle lockAim = add(new Toggle("lockAim", "Lock aim (ignore mouse)", true));
    private final Toggle pingComp = add(new Toggle("pingComp", "Ping compensation", true));
    private final Toggle autoCalibrate = add(new Toggle("autoCalibrate", "Auto-learn knockback", true));
    private final Slider predictionTicks = add(new Slider("predictionTicks", "Max prediction ticks", 30, 10, 60, 1));
    private final Slider maxReach = add(new Slider("maxReach", "Max reach", 4.5, 2.5, 6.0, 0.1));
    private final Toggle pathFallback = add(new Toggle("interceptPath", "Intercept along flight path", false));
    private final Toggle requireConfirm = add(new Toggle("requireHitConfirm", "Wait for server hit", true));
    private final Toggle liveCorrection = add(new Toggle("liveCorrection", "Live correction", true));
    private final Toggle swapBack = add(new Toggle("swapBack", "Swap back", true));
    private final Slider swapBackDelay = add(new Slider("swapBackDelay", "Swap-back delay (ticks)", 2, 0, 10, 1));
    private final Slider kbScale = add(new Slider("kbScale", "Knockback scale", 1.0, 0.5, 2.0, 0.05));
    private final Slider momentum = add(new Slider("momentumCarry", "Target momentum carry", 0.0, 0, 1, 0.05));
    private final Slider leaveRange = add(new Slider("leaveRange", "Cancel beyond distance", 10, 6, 32, 1));
    private final Toggle debug = add(new Toggle("debug", "Debug + target preview", true));
    private final Toggle testOnMobs = add(new Toggle("testOnMobs", "Also target mobs (testing)", false));

    private final HotbarHelper hotbar = new HotbarHelper();
    private final RotationController rotation = new RotationController();
    private Job job;
    private Job watched; // already webbed; still observed to learn the knockback strength
    private String status = "idle";
    private int statusTicks;
    private int placeCooldown;
    private long lastFrame;
    private double learnedScale = 1.0;

    /** State of one tracked hit. */
    private static final class Job {
        LivingEntity target;
        ClientLevel level;
        Ballistics.Trajectory path;
        double width;
        double height;
        double gravity;
        int age;
        int index;          // how far along the path the target is known to be
        boolean confirmed;
        boolean leftGround;
        Ballistics.Vec lastServerPos;
        Ballistics.Vec start;    // server position when hit
        Ballistics.Vec vanilla;  // unscaled modelled launch velocity
        KnockbackFit fit;
        int sampleTime;          // estimated ticks since launch of the last sample
        int sampleAge;
        boolean blocked;
        RotationController.Angles aim; // last rotation we commanded
        Vec3 aimPoint;           // where the crosshair is heading
        PlacementPlanner.Placement placement;
        int attempts;
    }

    public HitWebModule() {
        super("HitWeb", "Webs the landing spot of a player you hit");
    }

    /** HUD text, or null when nothing should be shown. */
    public String hudText() {
        return isEnabled() && debug.value && statusTicks > 0 ? "HitWeb: " + status : null;
    }

    private void status(String text) {
        status = text;
        statusTicks = 60;
    }

    private void cancel(String reason) {
        if (job != null) calibrate(job);
        job = null;
        rotation.reset();
        status(reason);
    }

    @Override
    protected void onDisable() {
        job = null;
        watched = null;
        rotation.reset();
    }

    // ------------------------------------------------------------------ attack

    public void onAttack(Minecraft client, Entity entity) {
        LocalPlayer player = client.player;
        if (!isEnabled() || player == null || client.level == null || player.isSpectator()) return;
        if (!(entity instanceof LivingEntity target) || target == player) return;
        if (!(target instanceof Player) && !testOnMobs.value) return;

        // Hotbar guard: without cobweb nothing is rotated, swapped or clicked.
        if (HotbarHelper.findCobweb(player) < 0) {
            status("no cobweb in hotbar");
            return;
        }
        if (inCobweb(client.level, target)) {
            cancel("target already in a web");
            return;
        }
        if (target.hurtTime > 0) return; // still invulnerable, this hit gives no knockback
        if (target.isBlocking()) { status("target is blocking"); return; }
        if (target.isInWater() || target.isInLava() || target.isPassenger() || target.isFallFlying()) {
            status("target not ballistic");
            return;
        }
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return;

        if (watched != null) {
            calibrate(watched);
            watched = null;
        }
        Job j = new Job();
        j.target = target;
        j.level = client.level;
        j.width = target.getBbWidth();
        j.height = target.getBbHeight();
        j.gravity = target.getAttributeValue(Attributes.GRAVITY);
        j.lastServerPos = serverPos(target);

        boolean onGround = target.onGround();
        // Observed movement of the remote target over the last tick.
        double ox = target.getX() - target.xo;
        double oy = target.getY() - target.yo;
        double oz = target.getZ() - target.zo;
        // The server overwrites the victim's velocity with its own estimate, which ignores walking.
        double carry = momentum.get();
        Ballistics.Vec velocity = new Ballistics.Vec(
                ox * carry, onGround ? -0.0784 : oy, oz * carry);

        double resistance = resistance(target);
        velocity = Ballistics.knockback(velocity, 0.4 * kbScale.get(),
                player.getX() - target.getX(), player.getZ() - target.getZ(), onGround, resistance);

        // Extra knockback: sprint (only on a charged hit) and the Knockback enchantment.
        double extra = 0.5 * knockbackLevel(client.level, player);
        if (player.isSprinting() && player.getAttackStrengthScale(0.5f) > 0.9f) extra += 0.5;
        if (extra > 0) {
            double yaw = Math.toRadians(player.getYRot());
            velocity = Ballistics.knockback(velocity, extra * kbScale.get(),
                    Math.sin(yaw), -Math.cos(yaw), onGround, resistance);
        }

        j.start = j.lastServerPos;
        j.vanilla = velocity;
        if (autoCalibrate.value) {
            velocity = new Ballistics.Vec(velocity.x() * learnedScale, velocity.y(), velocity.z() * learnedScale);
        }
        LevelWorld world = new LevelWorld(client.level, target);
        j.fit = new KnockbackFit(velocity, onGround, world.friction(j.start));
        j.path = Ballistics.simulate(world, j.start, velocity, onGround,
                j.width, j.height, j.gravity, predictionTicks.asInt());
        job = j;
        rotation.reset();
        status("tracking " + target.getName().getString() + " (" + j.path.outcome() + " in "
                + (j.path.steps().size() - 1) + "t)");
    }

    private static int knockbackLevel(ClientLevel level, LocalPlayer player) {
        var holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.KNOCKBACK);
        return EnchantmentHelper.getItemEnchantmentLevel(holder, player.getMainHandItem());
    }

    /** True if any part of the hitbox overlaps a cobweb block. */
    private static boolean inCobweb(ClientLevel level, LivingEntity target) {
        AABB box = target.getBoundingBox().deflate(1.0e-5);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (level.getBlockState(pos).is(Blocks.COBWEB)) return true;
        }
        return false;
    }

    /** Remote attributes are not always synced, so netherite armour is also counted directly. */
    private static double resistance(LivingEntity target) {
        double armour = 0;
        if (target.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET)) armour += 0.1;
        if (target.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)) armour += 0.1;
        if (target.getItemBySlot(EquipmentSlot.LEGS).is(Items.NETHERITE_LEGGINGS)) armour += 0.1;
        if (target.getItemBySlot(EquipmentSlot.FEET).is(Items.NETHERITE_BOOTS)) armour += 0.1;
        return Math.min(1.0, Math.max(armour, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
    }

    // ------------------------------------------------------------------ tick

    /** Runs at the start of each client tick, before the movement packet is sent. */
    public void tick(Minecraft client) {
        if (statusTicks > 0) statusTicks--;
        if (placeCooldown > 0) placeCooldown--;
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            job = null;
            watched = null;
            hotbar.forget();
            return;
        }
        hotbar.tick(player);

        watch(client);
        Job j = job;
        if (j == null || !isEnabled()) return;
        if (client.gui.screen() != null) { cancel("screen opened"); return; }
        if (client.level != j.level || !player.isAlive()) { cancel("world changed or you died"); return; }
        if (j.target.isRemoved() || !j.target.isAlive()) { cancel("target gone"); return; }
        if (player.distanceTo(j.target) > leaveRange.get()) { cancel("target out of range"); return; }
        if (inCobweb(j.level, j.target)) { cancel("target already in a web"); return; }
        int slot = HotbarHelper.findCobweb(player);
        if (slot < 0) { cancel("cobweb gone"); return; }

        j.age++;
        if (j.target.hurtTime > 0) j.confirmed = true;
        if (!updatePrediction(client, j)) return;

        if (requireConfirm.value && !j.confirmed) {
            if (j.age > confirmWindow(client, player)) cancel("hit not confirmed by server");
        }
        if (job == null) return;
        if (j.age > predictionTicks.asInt() + confirmWindow(client, player)) { cancel("timed out"); return; }

        double reach = Math.min(maxReach.get(), player.blockInteractionRange());
        // Keep the current aim while it is still a good choice, to avoid jitter.
        // The server-side target is about one round trip ahead of what our web will meet.
        int lead = pingComp.value ? (int) Math.ceil(ping(client, player) / 50.0) : 0;
        PlacementPlanner.Placement next = PlacementPlanner.plan(j.level, player, j.path, j.index + lead,
                j.width, reach, pathFallback.value);
        if (next == null) {
            j.placement = null;
            // Still look at the predicted block; the player may step into reach.
            if (j.path.outcome() == Ballistics.Outcome.LANDED) {
                BlockPos cell = PlacementPlanner.landingCell(j.path);
                j.aimPoint = new Vec3(cell.getX() + 0.5, j.path.last().pos().y(), cell.getZ() + 0.5);
                status("predicted block out of reach");
            } else {
                j.aimPoint = null;
                status("no landing predicted");
            }
            return;
        }
        if (j.placement == null || !j.placement.cell().equals(next.cell())) j.placement = next;
        else {
            PlacementPlanner.Placement fresh =
                    PlacementPlanner.forCell(j.level, player, j.placement.cell(), reach);
            j.placement = fresh != null ? fresh : next;
        }
        j.aimPoint = j.placement.aim();
        if (debug.value) preview(j);

        if (lockAim.value && j.aim != null) {
            player.setYRot(j.aim.yaw());
            player.setXRot(j.aim.pitch());
        }

        // 1) If the rotation the server already has points at the face, place now.
        if ((!requireConfirm.value || j.confirmed) && placeCooldown == 0
                && onAim(player, j.placement.aim())
                && !player.isUsingItem() && !client.gameMode.isDestroying()) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
            BlockHitResult hit = PlacementPlanner.raycast(j.level, player, eye, eye.add(look.scale(reach)));
            if (hit.getType() != HitResult.Type.MISS
                    && hit.getBlockPos().equals(j.placement.support())
                    && hit.getDirection() == j.placement.face()) {
                boolean placed = hotbar.place(client, slot, hit, swapBack.value, swapBackDelay.asInt());
                placeCooldown = 4;
                if (placed) {
                    BlockPos c = j.placement.cell();
                    status("placed at " + c.getX() + " " + c.getY() + " " + c.getZ() + " after " + j.age + "t");
                    watched = j;
                    job = null;
                    rotation.reset();
                } else if (++j.attempts >= 3) {
                    cancel("placement rejected");
                }
                return;
            }
        }

    }

    /** Runs every rendered frame so the crosshair glides instead of stepping 20 times a second. */
    public void frame(Minecraft client) {
        long time = System.nanoTime();
        float dt = Math.min(0.05f, (time - lastFrame) / 1.0e9f);
        lastFrame = time;
        LocalPlayer player = client.player;
        Job j = job;
        if (player == null || j == null || j.aimPoint == null || !isEnabled()
                || client.gui.screen() != null || client.level != j.level || dt <= 0) return;

        float yaw = lockAim.value && j.aim != null ? j.aim.yaw() : player.getYRot();
        float pitch = lockAim.value && j.aim != null ? j.aim.pitch() : player.getXRot();
        RotationController.Angles want = RotationController.lookAt(vec(player.getEyePosition()), vec(j.aimPoint));
        j.aim = rotation.smooth(yaw, pitch, want.yaw(), want.pitch(),
                (float) rotationSpeed.get() * 20,
                0.04f + (float) smoothness.get() * 0.16f, dt);
        player.setYRot(j.aim.yaw());
        player.setXRot(j.aim.pitch());
    }

    /** True once the crosshair has settled on the aim point. */
    private static boolean onAim(LocalPlayer player, Vec3 point) {
        RotationController.Angles want = RotationController.lookAt(vec(player.getEyePosition()), vec(point));
        float yawLeft = RotationController.wrap(want.yaw() - player.getYRot());
        return Math.hypot(yawLeft, want.pitch() - player.getXRot()) <= 4;
    }

    private static int confirmWindow(Minecraft client, LocalPlayer player) {
        return 8 + Math.min(20, ping(client, player) / 50);
    }

    private static int ping(Minecraft client, LocalPlayer player) {
        PlayerInfo info = client.getConnection() == null ? null
                : client.getConnection().getPlayerInfo(player.getUUID());
        return info == null ? 0 : info.getLatency();
    }

    /** Keeps sampling a webbed target for a few ticks, then updates the learned knockback. */
    private void watch(Minecraft client) {
        Job w = watched;
        if (w == null) return;
        boolean gone = client.level != w.level || w.target.isRemoved();
        if (!gone) {
            w.age++;
            if (w.target.hurtTime > 0) w.confirmed = true;
            Ballistics.Vec observed = serverPos(w.target);
            if (w.confirmed && observed.distSq(w.lastServerPos) > 1.0e-4) {
                int t = w.sampleTime == 0
                        ? KnockbackFit.timeByHeight(w.path, observed.y())
                        : w.sampleTime + Math.max(1, w.age - w.sampleAge);
                w.sampleTime = t;
                w.sampleAge = w.age;
                // Later samples may already be slowed by the web.
                if (t <= 5) w.fit.add(t, observed.sub(w.start));
            }
            w.lastServerPos = observed;
        }
        if (gone || w.sampleTime >= 5 || w.age > 20) {
            calibrate(w);
            watched = null;
        }
    }

    /** Refits the launch velocity on each new server position. Returns false if the job ended. */
    private boolean updatePrediction(Minecraft client, Job j) {
        Ballistics.Vec observed = serverPos(j.target);
        boolean moved = observed.distSq(j.lastServerPos) > 1.0e-4;
        double rise = observed.y() - j.start.y();
        if (j.confirmed && (!j.target.onGround() || Math.abs(rise) > 0.15)) j.leftGround = true;

        if (j.leftGround && j.target.onGround() && j.confirmed) {
            cancel("target already landed");
            return false;
        }
        if (!moved) return true;
        j.lastServerPos = observed;
        if (!j.confirmed) return true; // movement before the knockback is the target walking
        if (!liveCorrection.value) {
            j.index = j.path.closestIndex(observed, j.index);
            return true;
        }

        // Time since launch: from height for the first sample, then by counting our own ticks.
        int t = j.sampleTime == 0
                ? KnockbackFit.timeByHeight(j.path, observed.y())
                : j.sampleTime + Math.max(1, j.age - j.sampleAge);
        j.sampleTime = t;
        j.sampleAge = j.age;

        LevelWorld world = new LevelWorld(j.level, j.target);
        Ballistics.Vec offset = observed.sub(j.start);
        // A wall breaks the free-flight formula, so stop learning once the path has hit one.
        if (!j.blocked) j.fit.add(t, offset);
        Ballistics.Vec velocity = j.fit.velocityAt(t, j.gravity);
        int remaining = Math.max(1, predictionTicks.asInt() - t);
        j.path = Ballistics.simulate(world, observed, velocity, false, j.width, j.height, j.gravity, remaining);
        j.index = 0;
        j.blocked |= j.path.steps().stream().skip(1)
                .anyMatch(step -> step.velocity().x() == 0 && step.velocity().z() == 0);
        return true;
    }

    /** Remembers how this server's knockback compares with vanilla, for the next first guess. */
    private void calibrate(Job j) {
        if (!autoCalibrate.value || j.fit.samples() < 1 || j.blocked) return;
        double modelled = Math.hypot(j.vanilla.x(), j.vanilla.z());
        if (modelled < 0.1) return;
        Ballistics.Vec fitted = j.fit.velocity();
        double ratio = Math.max(0.6, Math.min(1.6, Math.hypot(fitted.x(), fitted.z()) / modelled));
        learnedScale = 0.7 * learnedScale + 0.3 * ratio;
    }

    /** Latest position the server sent, without the client's render interpolation lag. */
    private static Ballistics.Vec serverPos(LivingEntity target) {
        // Players controlled by other clients and mobs both keep this up to date.
        Vec3 base = target.getPositionCodec().getBase();
        return base.distanceToSqr(target.position()) < 64 ? vec(base) : vec(target.position());
    }

    private void preview(Job j) {
        BlockPos c = j.placement.cell();
        for (int i = 0; i < 8; i++) {
            j.level.addParticle(ParticleTypes.END_ROD,
                    c.getX() + (i & 1), c.getY() + ((i >> 1) & 1), c.getZ() + ((i >> 2) & 1), 0, 0, 0);
        }
        for (Ballistics.Step step : j.path.steps()) {
            j.level.addParticle(ParticleTypes.CRIT, step.pos().x(), step.pos().y() + 0.1, step.pos().z(), 0, 0, 0);
        }
    }

    private static Ballistics.Vec vec(Vec3 v) {
        return new Ballistics.Vec(v.x, v.y, v.z);
    }
}
