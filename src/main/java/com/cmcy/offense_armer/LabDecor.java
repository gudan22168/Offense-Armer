package com.cmcy.offense_armer;

import java.util.List;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;

/** 实验室建材。所有拼接仅依赖方块状态，不需要方块实体或每刻更新。 */
final class LabDecor {
    private LabDecor() {}

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.5f, 6).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static DeferredBlock<Block> wall(String name) {
        return ModBlocks.BLOCKS.register(name, () -> new Block(metal()));
    }

    static final DeferredBlock<Block> WALL = wall("lab_wall");
    static final DeferredBlock<Block> PANEL = wall("lab_wall_panel");
    static final DeferredBlock<Block> STRIPE = wall("lab_wall_stripe");
    static final DeferredBlock<Block> BASE = wall("lab_wall_base");
    static final DeferredBlock<Block> VENT = wall("lab_wall_vent");
    static final DeferredBlock<Rib> RIB = ModBlocks.BLOCKS.register("lab_wall_rib", () -> new Rib(metal().noOcclusion()));
    static final DeferredBlock<FenceBlock> RAIL = ModBlocks.BLOCKS.register("lab_railing",
            () -> new FenceBlock(metal().noOcclusion()));
    static final DeferredBlock<Column> COLUMN = ModBlocks.BLOCKS.register("lab_column",
            () -> new Column(metal().noOcclusion()));
    static final DeferredBlock<Tile> FLOOR = ModBlocks.BLOCKS.register("lab_floor",
            () -> new Tile(metal().sound(SoundType.DEEPSLATE_TILES)));
    static final DeferredBlock<Lamp> LAMP = ModBlocks.BLOCKS.register("lab_ceiling_light",
            () -> new Lamp(metal().noOcclusion().lightLevel(state -> 15)));

    static final DeferredBlock<StairBlock> STAIRS = ModBlocks.BLOCKS.register("lab_stairs",
            () -> new StairBlock(WALL.get().defaultBlockState(), metal()));
    static final DeferredBlock<SlabBlock> SLAB = ModBlocks.BLOCKS.register("lab_slab",
            () -> new SlabBlock(metal()));
    static final DeferredBlock<DoorBlock> DOOR = ModBlocks.BLOCKS.register("lab_door",
            () -> new DoorBlock(BlockSetType.COPPER, metal().noOcclusion()));

    static final DeferredBlock<LabChair> CHAIR = ModBlocks.BLOCKS.register("lab_chair",
            () -> new LabChair(metal().noOcclusion()));

    static final List<DeferredBlock<? extends Block>> ALL =
            List.of(WALL, PANEL, STRIPE, BASE, VENT, RIB, RAIL, COLUMN, FLOOR, LAMP, STAIRS, SLAB, DOOR, CHAIR);

    static void register() {
        for (var block : ALL) {
            ModItems.ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
        }
        ModItems.CREATIVE_MODE_TABS.register("lab_decor", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.offense_armer.lab_decor"))
                .icon(() -> new ItemStack(COLUMN.get()))
                .displayItems((parameters, output) -> ALL.forEach(block -> output.accept(block.get())))
                .build());
    }

    private abstract static class FacingPart extends HorizontalDirectionalBlock {
        FacingPart(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }
    }

    /** 细压条占靠墙的一侧，朝向朝外。 */
    static final class Rib extends FacingPart {
        private static final MapCodec<Rib> CODEC = simpleCodec(Rib::new);
        private static final VoxelShape NORTH = box(6, 0, 13, 10, 16, 16);
        private static final VoxelShape SOUTH = box(6, 0, 0, 10, 16, 3);
        private static final VoxelShape WEST = box(13, 0, 6, 16, 16, 10);
        private static final VoxelShape EAST = box(0, 0, 6, 3, 16, 10);

        Rib(Properties props) { super(props); }
        @Override protected MapCodec<Rib> codec() { return CODEC; }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal()
                    ? face : context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
            return switch (state.getValue(FACING)) {
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case EAST -> EAST;
                default -> NORTH;
            };
        }
    }

    /** 朝向表示 2×2 方砖中的象限。按坐标铺设，负坐标也保持连续。 */
    static final class Tile extends FacingPart {
        private static final MapCodec<Tile> CODEC = simpleCodec(Tile::new);
        Tile(Properties props) { super(props); }
        @Override protected MapCodec<Tile> codec() { return CODEC; }

        BlockState at(BlockPos pos) {
            boolean west = (pos.getX() & 1) == 0;
            boolean north = (pos.getZ() & 1) == 0;
            return defaultBlockState().setValue(FACING, north
                    ? (west ? Direction.NORTH : Direction.EAST)
                    : (west ? Direction.WEST : Direction.SOUTH));
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return at(context.getClickedPos());
        }
    }

    static final class Lamp extends FacingPart {
        private static final MapCodec<Lamp> CODEC = simpleCodec(Lamp::new);
        private static final VoxelShape X = box(0, 13, 4, 16, 16, 12);
        private static final VoxelShape Z = box(4, 13, 0, 12, 16, 16);

        Lamp(Properties props) { super(props); }
        @Override protected MapCodec<Lamp> codec() { return CODEC; }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                         LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return side == Direction.UP && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return state.getValue(FACING).getAxis() == Direction.Axis.Z ? X : Z;
        }
    }

    static final class Column extends Block {
        private static final MapCodec<Column> CODEC = simpleCodec(Column::new);
        static final BooleanProperty UP = BlockStateProperties.UP;
        static final BooleanProperty DOWN = BlockStateProperties.DOWN;
        private static final VoxelShape BODY = Shapes.or(box(2, 0, 1, 14, 16, 15), box(1, 0, 2, 15, 16, 14));
        private static final VoxelShape LOWER = box(0, 0, 0, 16, 3, 16);
        private static final VoxelShape UPPER = box(0, 13, 0, 16, 16, 16);
        private static final VoxelShape[] SEGMENTS = {Shapes.or(BODY, LOWER, UPPER), Shapes.or(BODY, LOWER),
                Shapes.or(BODY, UPPER), BODY};

        Column(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(UP, false).setValue(DOWN, false));
        }
        @Override protected MapCodec<Column> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(UP, DOWN);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var pos = context.getClickedPos();
            return defaultBlockState().setValue(UP, context.getLevel().getBlockState(pos.above()).is(this))
                    .setValue(DOWN, context.getLevel().getBlockState(pos.below()).is(this));
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                         LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return switch (side) {
                case DOWN -> state.setValue(DOWN, neighbor.is(this));
                case UP -> state.setValue(UP, neighbor.is(this));
                default -> state;
            };
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SEGMENTS[(state.getValue(UP) ? 1 : 0) | (state.getValue(DOWN) ? 2 : 0)];
        }
    }
}
