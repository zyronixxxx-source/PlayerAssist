package com.webmaster.hitweb;

import com.webmaster.sim.Ballistics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashSet;
import java.util.Set;

/** Turns a trajectory into "click this face of this block at this point". */
final class PlacementPlanner {
    private PlacementPlanner() {}

    /** cell receives the web; support/face are what gets clicked. */
    record Placement(BlockPos cell, BlockPos support, Direction face, Vec3 aim) {}

    private static final Direction[] SUPPORT_ORDER = {
            Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final double[][] AIM_OFFSETS = {
            {0, 0}, {0.35, 0}, {-0.35, 0}, {0, 0.35}, {0, -0.35}};

    static Placement plan(Level level, LocalPlayer player, Ballistics.Trajectory path, int fromIndex,
                          double width, double reach, boolean pathFallback) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        if (path.outcome() == Ballistics.Outcome.LANDED) {
            // Without interception, only the exact predicted landing block is ever targeted.
            if (pathFallback) addFootprint(cells, path.last().pos(), width);
            else cells.add(landingCell(path));
        }
        if (pathFallback) {
            // Latest points of the flight first: they are closest to the landing spot.
            for (int i = path.steps().size() - 1; i >= Math.max(1, fromIndex); i--) {
                Ballistics.Vec p = path.steps().get(i).pos();
                addFootprint(cells, p, width);
                cells.add(BlockPos.containing(p.x(), p.y() + 1.0, p.z()));
            }
        }
        for (BlockPos cell : cells) {
            Placement placement = forCell(level, player, cell, reach);
            if (placement != null) return placement;
        }
        return null;
    }

    /** The block space the target's feet are predicted to land in. */
    static BlockPos landingCell(Ballistics.Trajectory path) {
        Ballistics.Vec p = path.last().pos();
        return BlockPos.containing(p.x(), p.y() + 0.01, p.z());
    }

    /** The centre cell first, then any other cell the hitbox overlaps. */
    private static void addFootprint(Set<BlockPos> cells, Ballistics.Vec p, double width) {
        double h = width / 2.0 - 0.05;
        double y = p.y() + 0.01;
        cells.add(BlockPos.containing(p.x(), y, p.z()));
        cells.add(BlockPos.containing(p.x() - h, y, p.z() - h));
        cells.add(BlockPos.containing(p.x() - h, y, p.z() + h));
        cells.add(BlockPos.containing(p.x() + h, y, p.z() - h));
        cells.add(BlockPos.containing(p.x() + h, y, p.z() + h));
    }

    static boolean isFree(Level level, BlockPos cell) {
        BlockState state = level.getBlockState(cell);
        return state.canBeReplaced()
                && !state.is(Blocks.COBWEB)
                && level.getFluidState(cell).isEmpty();
    }

    static Placement forCell(Level level, LocalPlayer player, BlockPos cell, double reach) {
        if (!isFree(level, cell)) return null;
        Vec3 eye = player.getEyePosition();
        for (Direction toSupport : SUPPORT_ORDER) {
            BlockPos support = cell.relative(toSupport);
            BlockState state = level.getBlockState(support);
            if (state.canBeReplaced()) continue;
            // Right-clicking these would open or toggle them instead of placing.
            if (!player.isShiftKeyDown() && (state.getMenuProvider(level, support) != null
                    || state.getBlock() instanceof DoorBlock
                    || state.getBlock() instanceof TrapDoorBlock
                    || state.getBlock() instanceof FenceGateBlock)) continue;
            VoxelShape shape = state.getShape(level, support);
            if (shape.isEmpty()) continue;

            Direction face = toSupport.getOpposite();
            AABB b = shape.bounds();
            for (double[] offset : AIM_OFFSETS) {
                Vec3 aim = facePoint(support, b, face, offset[0], offset[1]);
                if (eye.distanceTo(aim) > reach) continue;
                BlockHitResult hit = raycast(level, player, eye,
                        eye.add(aim.subtract(eye).scale(1.02)));
                if (hit.getType() != HitResult.Type.MISS
                        && hit.getBlockPos().equals(support) && hit.getDirection() == face) {
                    return new Placement(cell, support, face, aim);
                }
            }
        }
        return null;
    }

    private static Vec3 facePoint(BlockPos pos, AABB b, Direction face, double u, double v) {
        double cx = (b.minX + b.maxX) / 2 + u * (b.maxX - b.minX);
        double cy = (b.minY + b.maxY) / 2 + u * (b.maxY - b.minY);
        double cz = (b.minZ + b.maxZ) / 2 + v * (b.maxZ - b.minZ);
        double x = pos.getX() + cx;
        double y = pos.getY() + cy;
        double z = pos.getZ() + cz;
        return switch (face) {
            case UP -> new Vec3(x, pos.getY() + b.maxY, z);
            case DOWN -> new Vec3(x, pos.getY() + b.minY, z);
            case NORTH -> new Vec3(x, pos.getY() + (b.minY + b.maxY) / 2 + v * (b.maxY - b.minY), pos.getZ() + b.minZ);
            case SOUTH -> new Vec3(x, pos.getY() + (b.minY + b.maxY) / 2 + v * (b.maxY - b.minY), pos.getZ() + b.maxZ);
            case WEST -> new Vec3(pos.getX() + b.minX, y, z);
            case EAST -> new Vec3(pos.getX() + b.maxX, y, z);
        };
    }

    static BlockHitResult raycast(Level level, LocalPlayer player, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }
}
