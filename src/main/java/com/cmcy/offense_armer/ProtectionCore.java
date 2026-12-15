package com.cmcy.offense_armer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

public final class ProtectionCore extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<ProtectionCore> CODEC = simpleCodec(ProtectionCore::new);
    ProtectionCore(Properties p) { super(p); }
    @Override protected MapCodec<ProtectionCore> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Anchor(p,s); }

    public static final class Anchor extends BlockEntity {
        Anchor(BlockPos p, BlockState s) { super(ModBlocks.CORE_BE.get(),p,s); }
        @Override public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel l && getBlockState().is(ModBlocks.CORE.get())) {
                LabProtection.get(l).add(new LabProtection.Site(worldPosition,getBlockState().getValue(FACING)));
            }
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player user, BlockHitResult hit) {
        if (!l.isClientSide && !user.isSpectator()) LabConsole.open(user,p,true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState to, boolean moving) {
        if (!to.is(this) && l instanceof ServerLevel server) {
            LabProtection.get(server).release(server,new LabProtection.Site(p,s.getValue(FACING)));
        }
        super.onRemove(s,l,p,to,moving);
    }
}
