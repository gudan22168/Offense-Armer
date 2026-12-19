package com.cmcy.offense_armer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

/** The old sealed machine remains a movable block. Only an aligned, assembled stack can scan. */
@EventBusSubscriber(modid=Offense_armer.MODID)
public final class DeveloperHead extends HorizontalDirectionalBlock {
    static final IntegerProperty STAGE=IntegerProperty.create("stage",0,3);
    private static final MapCodec<DeveloperHead> CODEC=simpleCodec(DeveloperHead::new);
    DeveloperHead(Properties p) { super(p); }
    @Override protected MapCodec<DeveloperHead> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(FACING,STAGE);
    }

    @SubscribeEvent public static void brewing(RegisterBrewingRecipesEvent e) {
        // Temporary catalyst until security personnel supply the research material.
        e.getBuilder().addRecipe(DataComponentIngredient.of(true,PotionContents.createItemStack(Items.POTION,Potions.AWKWARD)),
                Ingredient.of(Items.AMETHYST_SHARD),new ItemStack(ModItems.SERUM.get()));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var below=ctx.getLevel().getBlockState(ctx.getClickedPos().below());
        Direction facing=below.is(ModBlocks.POD.get()) ? below.getValue(FACING) : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING,facing);
    }

    static CryoTank below(Level level,BlockPos head) {
        var base=head.below(3);
        if (!(level.getBlockEntity(base) instanceof CryoTank tank)) return null;
        for (int i=0;i<3;i++) {
            var s=level.getBlockState(base.above(i));
            if (!s.is(ModBlocks.POD.get()) || s.getValue(CryoPod.PART)!=i ||
                    s.getValue(FACING)!=tank.getBlockState().getValue(FACING)) return null;
        }
        return tank;
    }

    static void hint(Player user,String key) {
        user.displayClientMessage(Component.translatable("developer."+key),true);
    }

    static void sound(Level l,BlockPos p,SoundEvent sound,float pitch) {
        l.playSound(null,p,sound,SoundSource.BLOCKS,.75f,pitch);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,
            Player user,InteractionHand hand,BlockHitResult hit) {
        if (stack.is(ModItems.POWER_LINKER.get())) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!l.isClientSide && !user.isSpectator()) interact(l,p,user,hand);
        return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player user,BlockHitResult hit) {
        if (!l.isClientSide && !user.isSpectator()) interact(l,p,user,InteractionHand.MAIN_HAND);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    static void interact(Level l,BlockPos p,Player user,InteractionHand hand) {
        var s=l.getBlockState(p);
        if (!s.is(ModBlocks.DEVELOPER.get()) || user.isSpectator()) return;
        CryoTank tank=below(l,p);
        if (tank==null) { hint(user,"base"); return; }
        int stage=s.getValue(STAGE);
        var stack=user.getItemInHand(hand);
        if (stage==3) {
            if (stack.isEmpty()) tank.development.status(user);
            else tank.development.use(user,hand);
            return;
        }
        if (tank.occupant()!=null) { hint(user,"busy"); return; }
        Item needed=switch(stage) {
            case 0 -> ModItems.WAVE.get();
            case 1 -> ModItems.STIM.get();
            default -> ModItems.MEMORY_CARD.get();
        };
        if (!stack.is(needed)) { hint(user,"slot"+stage); return; }
        if (!l.setBlock(p,s.setValue(STAGE,stage+1).setValue(FACING,tank.getBlockState().getValue(FACING)),3)) return;
        if (stage<2) {
            stack.consume(1,user);
            sound(l,p,SoundEvents.IRON_TRAPDOOR_CLOSE,stage==0 ? .85f : 1.2f);
            hint(user,"slot"+(stage+1));
        } else {
            tank.development.convert(true);
            sound(l,p,SoundEvents.BEACON_ACTIVATE,1.25f);
            tank.development.status(user);
        }
    }

    private static void eject(Level l,BlockPos p,int stage) {
        if (stage>=1) popResource(l,p,new ItemStack(ModItems.WAVE.get()));
        if (stage>=2) popResource(l,p,new ItemStack(ModItems.STIM.get()));
    }

    static void detach(Level l,BlockPos p) {
        var head=l.getBlockState(p);
        if (head.is(ModBlocks.DEVELOPER.get()) && head.getValue(STAGE)>0 &&
                l.setBlock(p,head.setValue(STAGE,0),3)) eject(l,p,head.getValue(STAGE));
    }

    @Override protected void onRemove(BlockState s,Level l,BlockPos p,BlockState to,boolean moving) {
        if (!l.isClientSide && !to.is(this)) {
            int stage=s.getValue(STAGE);
            var tank=below(l,p);
            if (stage==3 && tank!=null) tank.development.convert(false);
            eject(l,p,stage);
        }
        super.onRemove(s,l,p,to,moving);
    }
}
