package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 制氮机：2 格宽横向方块（左半/右半）。右半是主方块，承载方块实体。
 */
public class NitrogenGeneratorBlock extends Block implements EntityBlock {
    public enum Part implements StringRepresentable {
        LEFT("left"), RIGHT("right");
        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public NitrogenGeneratorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return MachineShapes.generator(state.getValue(PART), state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos otherPos = ctx.getClickedPos().relative(facing.getClockWise());
        if (!MachinePlacement.canReplace(ctx, otherPos)) {
            return null; // 右半放不下，取消整台机器的放置
        }
        return this.defaultBlockState().setValue(FACING, facing).setValue(PART, Part.LEFT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        BlockPos otherPos = pos.relative(facing.getClockWise());
        level.setBlock(otherPos, state.setValue(PART, Part.RIGHT), UPDATE_ALL);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide() && !replacement.is(this) && !level.restoringBlockSnapshots) {
            Part part = state.getValue(PART);
            if (part == Part.RIGHT && level.getBlockEntity(pos) instanceof NitrogenGeneratorBlockEntity be) {
                Containers.dropContents(level, pos, be.getInventory());
            }
            Direction facing = state.getValue(FACING);
            BlockPos otherPos = pos.relative(part == Part.LEFT ? facing.getClockWise() : facing.getCounterClockWise());
            BlockState other = level.getBlockState(otherPos);
            // 当前格已替换，另一半的 onRemove 不会再拆回这一格。
            if (other.is(this) && other.getValue(FACING) == facing && other.getValue(PART) != part) {
                level.removeBlock(otherPos, false);
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.RIGHT ? new NitrogenGeneratorBlockEntity(pos, state) : null;
    }

    static BlockPos master(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.RIGHT ? pos : pos.relative(state.getValue(FACING).getClockWise());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof PowerLinkerItem) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockPos machine = master(pos, state);
        if (!level.isClientSide() && !player.isSpectator() && level.mayInteract(player, machine)
                && level.getBlockEntity(machine) instanceof NitrogenGeneratorBlockEntity generator) {
            if (generator.fillBottle()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player,
                        new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get())));
            } else {
                player.displayClientMessage(Component.translatable("message.offense_armer.need_nitrogen",
                        NitrogenGeneratorBlockEntity.BOTTLE_COST), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            BlockPos bePos = master(pos, state);
            if (level.getBlockEntity(bePos) instanceof NitrogenGeneratorBlockEntity generator) {
                player.openMenu(generator);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == ModBlocks.NITROGEN_GENERATOR_BE.get()
                ? (lvl, pos, st, be) -> NitrogenGeneratorBlockEntity.tick(lvl, pos, st, (NitrogenGeneratorBlockEntity) be)
                : null;
    }
}
