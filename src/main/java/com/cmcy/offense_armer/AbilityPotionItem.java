package com.cmcy.offense_armer;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 仅限创造模式的测试道具，生存开发流程单独校验。 */
public class AbilityPotionItem extends Item {
    private final int targetLevel;

    public AbilityPotionItem(Properties properties, int targetLevel) {
        super(properties);
        this.targetLevel = targetLevel;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isCreative()) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("tooltip.offense_armer.creative_only"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (player instanceof ServerPlayer sp) {
            var ability = sp.getData(ModAttachments.NITROGEN_ABILITY.get());
            if (ability.getLevel() >= targetLevel) {
                sp.displayClientMessage(Component.translatable("message.offense_armer.already_developed"), true);
                return InteractionResultHolder.fail(stack);
            }
            ability.setLevel(targetLevel);
            ability.setNitrogen(ability.getMaxNitrogen());
            FlightController.reconcile(sp, ability);
            ModNetwork.syncToClient(sp, ability);
            sp.displayClientMessage(Component.translatable("message.offense_armer.level_up", targetLevel), false);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
