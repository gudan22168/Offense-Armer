package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;

/** 能力和机器改变地形前，保留原版保护和 NeoForge 破坏事件的否决权。 */
final class TerrainAccess {
    private TerrainAccess() {}

    static boolean mayChange(ServerPlayer actor, BlockPos pos, BlockState state) {
        var level = actor.serverLevel();
        return !actor.isSpectator() && actor.mayBuild() && level.hasChunkAt(pos)
                && level.mayInteract(actor, pos) && state.canEntityDestroy(level, pos, actor)
                && !CommonHooks.fireBlockBreak(level, actor.gameMode.getGameModeForPlayer(),
                        actor, pos, state).isCanceled()
                && level.getBlockState(pos) == state;
    }
}
