package com.cmcy.offense_armer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ArchiveComputerBlock extends HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
    @Override public PodLinks newBlockEntity(BlockPos p, BlockState s) { return new PodLinks(p,s); }

    private static final MapCodec<ArchiveComputerBlock> CODEC = simpleCodec(ArchiveComputerBlock::new);
    private static final VoxelShape STAND = Shapes.or(box(2, 0, 3, 14, 2, 13), box(6, 2, 6, 10, 9, 10));
    private static final VoxelShape WIDE = Shapes.or(STAND, box(0, 7, 5, 16, 16, 10), box(1, 4, 0, 15, 6, 7));

    ArchiveComputerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<ArchiveComputerBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACING)) {
            case EAST -> Shapes.or(STAND, box(6, 7, 0, 11, 16, 16), box(9, 4, 1, 16, 6, 15));
            case WEST -> Shapes.or(STAND, box(5, 7, 0, 10, 16, 16), box(0, 4, 1, 7, 6, 15));
            case SOUTH -> Shapes.or(STAND, box(0, 7, 6, 16, 16, 11), box(1, 4, 9, 15, 6, 16));
            default -> WIDE;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.MEMORY_CARD.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide() && !player.isSpectator()) {
            boolean downloaded = MemoryCardItem.writeDarkMay(stack);
            if ((MemoryCardItem.data(stack) & DevelopmentProgress.DARK_MAY) == 0) return ItemInteractionResult.FAIL;
            if (downloaded) player.sendSystemMessage(Component.translatable("message.offense_armer.downloaded").withColor(0x91E7C4));
            player.getData(ModAttachments.NITROGEN_ABILITY.get()).progress().readArchive(MemoryCardItem.data(stack));
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                    new TerminalMenu(id, inventory, hand), Component.translatable("terminal.offense_armer.title")),
                    buf -> buf.writeBoolean(true));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.getOffhandItem().is(ModItems.MEMORY_CARD.get())) return InteractionResult.PASS;
        if (!level.isClientSide() && !player.isSpectator()) LabConsole.open(player,pos,false);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
