package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** 多方块的每一格都应满足放置条件，包括不在准星下的副方块。 */
final class MachinePlacement {
    private MachinePlacement() {}

    static boolean canReplace(BlockPlaceContext context, BlockPos pos) {
        var level = context.getLevel();
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunkAt(pos)) {
            return false;
        }
        var player = context.getPlayer();
        if (player != null && !level.mayInteract(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return !state.hasBlockEntity() && state.canBeReplaced(BlockPlaceContext.at(context, pos, context.getClickedFace()));
    }
}
