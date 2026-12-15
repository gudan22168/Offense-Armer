package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A downhill span belongs to its upper post. Keep normal fence connections on the landing. */
final class LabRail extends FenceBlock {
    enum Slope implements StringRepresentable {
        FLAT(null), NORTH(Direction.NORTH), EAST(Direction.EAST), SOUTH(Direction.SOUTH), WEST(Direction.WEST);
        final Direction dir;
        Slope(Direction d) { dir=d; }
        static Slope of(Direction d) { return d==null ? FLAT : valueOf(d.name()); }
        @Override public String getSerializedName() { return dir==null ? "flat" : dir.getSerializedName(); }
    }
    static final EnumProperty<Slope> SLOPE=EnumProperty.create("slope",Slope.class);

    LabRail(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(SLOPE,Slope.FLAT));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SLOPE);
    }

    private BlockState join(BlockState state, BlockGetter level, BlockPos pos) {
        Slope slope=Slope.FLAT;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var target=pos.relative(d);
            var side=level.getBlockState(target);
            boolean flat=connectsTo(side,side.isFaceSturdy(level,target,d.getOpposite()),d.getOpposite());
            if (!side.is(this) && flat && level.getBlockState(target.above()).is(this)) flat=false;
            if (side.getCollisionShape(level,target).isEmpty() && level.getBlockState(target.below()).is(this)) {
                slope=Slope.of(d);
            }
            state=state.setValue(PROPERTY_BY_DIRECTION.get(d),flat);
        }
        return state.setValue(SLOPE,slope);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return join(super.getStateForPlacement(ctx),ctx.getLevel(),ctx.getClickedPos());
    }

    @Override protected BlockState updateShape(BlockState s, Direction dir, BlockState other,
                                                LevelAccessor level, BlockPos p, BlockPos adjacent) {
        return join(super.updateShape(s,dir,other,level,p,adjacent),level,p);
    }

    @Override protected void updateIndirectNeighbourShapes(BlockState s, LevelAccessor level, BlockPos p, int flags, int depth) {
        if (depth<=0 || level.isClientSide()) return;
        // Placement/removal of a diagonal post does not send vanilla horizontal neighbour updates.
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var adj=p.relative(d);
            if (!level.hasChunkAt(adj)) continue;
            for (int dy=-1;dy<=1;dy+=2) {
                var q=adj.above(dy);
                var before=level.getBlockState(q);
                if (!before.is(this)) continue;
                var after=join(before,level,q);
                if (before!=after) level.setBlock(q,after,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE,depth-1);
            }
        }
    }

    @Override protected BlockState rotate(BlockState s, Rotation rotation) {
        var d=s.getValue(SLOPE).dir;
        return super.rotate(s,rotation).setValue(SLOPE,d==null ? Slope.FLAT : Slope.of(rotation.rotate(d)));
    }

    @Override protected BlockState mirror(BlockState s, Mirror mirror) {
        var d=s.getValue(SLOPE).dir;
        return super.mirror(s,mirror).setValue(SLOPE,d==null ? Slope.FLAT : Slope.of(mirror.mirror(d)));
    }
}
