package com.webmaster.hitweb;

import com.webmaster.sim.Ballistics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Connects the pure simulator to real voxel collision shapes. */
final class LevelWorld implements Ballistics.World {
    private final Level level;
    private final Entity entity;

    LevelWorld(Level level, Entity entity) {
        this.level = level;
        this.entity = entity;
    }

    static AABB box(Ballistics.Vec p, double width, double height) {
        double h = width / 2.0;
        return new AABB(p.x() - h, p.y(), p.z() - h, p.x() + h, p.y() + height, p.z() + h);
    }

    @Override
    public Ballistics.Vec collide(Ballistics.Vec pos, double width, double height, Ballistics.Vec m) {
        AABB box = box(pos, width, height);
        List<VoxelShape> shapes = new ArrayList<>();
        for (VoxelShape s : level.getBlockCollisions(entity, box.expandTowards(m.x(), m.y(), m.z()))) {
            shapes.add(s);
        }

        // Vanilla order: Y first, then the larger horizontal component.
        double y = Shapes.collide(Direction.Axis.Y, box, shapes, m.y());
        box = box.move(0, y, 0);
        double x;
        double z;
        if (Math.abs(m.x()) < Math.abs(m.z())) {
            z = Shapes.collide(Direction.Axis.Z, box, shapes, m.z());
            box = box.move(0, 0, z);
            x = Shapes.collide(Direction.Axis.X, box, shapes, m.x());
        } else {
            x = Shapes.collide(Direction.Axis.X, box, shapes, m.x());
            box = box.move(x, 0, 0);
            z = Shapes.collide(Direction.Axis.Z, box, shapes, m.z());
        }
        return new Ballistics.Vec(x, y, z);
    }

    @Override
    public float friction(Ballistics.Vec pos) {
        BlockPos below = BlockPos.containing(pos.x(), pos.y() - 0.500001, pos.z());
        return level.getBlockState(below).getBlock().getFriction();
    }

    @Override
    public boolean disrupts(Ballistics.Vec pos, double width, double height) {
        BlockPos feet = BlockPos.containing(pos.x(), pos.y() + 0.01, pos.z());
        if (!level.isLoaded(feet) || pos.y() < level.getMinY()) return true;
        BlockState state = level.getBlockState(feet);
        return !level.getFluidState(feet).isEmpty()
                || state.is(Blocks.COBWEB)
                || state.is(BlockTags.CLIMBABLE);
    }
}
