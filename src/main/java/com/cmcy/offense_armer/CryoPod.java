package com.cmcy.offense_armer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class CryoPod extends HorizontalDirectionalBlock implements EntityBlock {
    static final IntegerProperty PART = IntegerProperty.create("part",0,2);
    static final BooleanProperty DEVELOP=BooleanProperty.create("develop");
    static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final MapCodec<CryoPod> CODEC = simpleCodec(CryoPod::new);
    CryoPod(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(DEVELOP,false)); }
    @Override protected MapCodec<CryoPod> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING,PART,LIT,DEVELOP); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return s.getValue(PART)==0 ? new CryoTank(p,s) : null;
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        return type==ModBlocks.POD_BE.get() ? (world,p,st,be) -> ((CryoTank)be).tick() : null;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        var p=c.getClickedPos();
        if (p.getY()+2>=c.getLevel().getMaxBuildHeight() || !c.getLevel().getBlockState(p.above()).canBeReplaced(c)
                || !c.getLevel().getBlockState(p.above(2)).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity who, ItemStack stack) {
        for (int i=1;i<3;i++) l.setBlock(p.above(i),s.setValue(PART,i),3);
    }
    @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext ctx) {
        if (ctx instanceof EntityCollisionContext c && c.getEntity()!=null && c.getEntity().getVehicle() instanceof LabSeat)
            return Shapes.empty();
        return box(1,0,1,15,16,15);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState to, boolean moving) {
        if (!to.is(this) && !l.isClientSide) {
            BlockPos base=p.below(s.getValue(PART));
            DeveloperHead.detach(l,base.above(3));
            if (l.getBlockEntity(base) instanceof CryoTank tank) tank.release(false);
            for (int i=0;i<3;i++) {
                var other=base.above(i);
                var st=l.getBlockState(other);
                if (!other.equals(p) && st.is(this) && st.getValue(PART)==i) l.removeBlock(other,false);
            }
        }
        super.onRemove(s,l,p,to,moving);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level l, BlockPos p, Player player,
                                                        InteractionHand hand, BlockHitResult hit) {
        if (s.getValue(DEVELOP) && !stack.isEmpty() && !stack.is(ModItems.POWER_LINKER.get())) {
            if (!l.isClientSide && !player.isSpectator() && l.getBlockEntity(p.below(s.getValue(PART))) instanceof CryoTank tank)
                tank.development.use(player,hand);
            return ItemInteractionResult.sidedSuccess(l.isClientSide);
        }
        if (!stack.is(ModItems.LIQUID_NITROGEN_BOTTLE.get())) {
            return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!l.isClientSide && !player.isSpectator() && l.getBlockEntity(p.below(s.getValue(PART))) instanceof CryoTank tank) {
            if (tank.fillBottle()) player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.GLASS_BOTTLE)));
            tank.status(player);
        }
        return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player user, BlockHitResult hit) {
        if (!l.isClientSide && !user.isSpectator() && l.getBlockEntity(p.below(s.getValue(PART))) instanceof CryoTank tank) {
            if (tank.developer()) {
                if (user.isShiftKeyDown()) tank.development.status(user);
                else tank.development.start(user);
            } else if (user.isShiftKeyDown() || !tank.enter(user)) tank.status(user);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
