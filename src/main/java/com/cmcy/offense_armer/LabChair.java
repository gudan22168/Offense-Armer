package com.cmcy.offense_armer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class LabChair extends HorizontalDirectionalBlock {
    enum Fabric implements StringRepresentable {
        BLUE, OCHRE, RED;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    static final EnumProperty<Fabric> FABRIC = EnumProperty.create("fabric",Fabric.class);
    private static final MapCodec<LabChair> CODEC = simpleCodec(LabChair::new);
    private static final VoxelShape SEAT = box(1,0,1,15,8,15);
    LabChair(Properties p) { super(p); }
    @Override protected MapCodec<LabChair> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING,FABRIC); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Shapes.or(SEAT,switch (s.getValue(FACING)) {
            case NORTH -> box(1,8,13,15,16,16);
            case EAST -> box(0,8,1,3,16,15);
            case SOUTH -> box(1,8,0,15,16,3);
            default -> box(13,8,1,16,16,15);
        });
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player user, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!l.getBlockState(p.above()).isAir() || !LabSeat.mount(l,p,user,s.getValue(FACING))) return InteractionResult.PASS;
        return InteractionResult.CONSUME;
    }
}
