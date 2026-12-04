package dev.zyronix.autoweb;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Shared local block/target safety checks for both cobweb placement modules. */
public final class WebPlacementSafety {
    private WebPlacementSafety() {}
    public static boolean isWet(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getFluidState().isEmpty();
    }
    public static boolean isCobweb(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.COBWEB);
    }
    public static boolean isReplaceableAndDry(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.is(Blocks.COBWEB);
    }
    public static boolean targetAlreadyTrapped(Level level, Player target) {
        var box = target.getBoundingBox().inflate(0.02);
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (isCobweb(level, pos)) return true;
        }
        return false;
    }
}
