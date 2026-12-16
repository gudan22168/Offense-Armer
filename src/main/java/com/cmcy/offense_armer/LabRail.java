package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A downhill span belongs to its upper post. Keep normal fence connections on the landing. */
@EventBusSubscriber(modid = Offense_armer.MODID)
public final class LabRail extends FenceBlock {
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

    // 7C saved two false connections on the straight side opposite the stairwell.
    // Search only sections whose palette contains our rail. Delay all world access until after load.
    @SubscribeEvent public static void repairOnLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)) return;
        var posts = new java.util.ArrayList<BlockPos>();
        event.getChunk().findBlocks(s -> s.getBlock() instanceof LabRail, (p,s) -> posts.add(p.immutable()));
        if (!posts.isEmpty()) {
            var server=level.getServer();
            server.tell(new TickTask(server.getTickCount(), () -> posts.forEach(p -> repair(level,p))));
        }
    }

    static void repair(ServerLevel level, BlockPos p) {
        if (!level.hasChunkAt(p)) return;
        var state=level.getBlockState(p);
        if (!(state.getBlock() instanceof LabRail)) return;
        var fixed=state;
        for (var d : Direction.Plane.HORIZONTAL) {
            var other=p.relative(d);
            if (!level.hasChunkAt(other)) continue;
            var neighbour=level.getBlockState(other);
            if (neighbour.getBlock()!=state.getBlock()) continue;
            fixed=fixed.setValue(PROPERTY_BY_DIRECTION.get(d),true);
            var back=PROPERTY_BY_DIRECTION.get(d.getOpposite());
            if (!neighbour.getValue(back))
                level.setBlock(other,neighbour.setValue(back,true),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (state!=fixed) level.setBlock(p,fixed,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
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
