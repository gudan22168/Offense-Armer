package com.cmcy.offense_armer;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class NitrogenGrenadeItem extends Item {
    static final int COOLDOWN = 60;

    public NitrogenGrenadeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide()) {
            NitrogenGrenade grenade = new NitrogenGrenade(level, player);
            grenade.setItem(stack);
            grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.35f, 0.5f);
            if (!level.addFreshEntity(grenade)) return InteractionResultHolder.fail(stack);
            level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.55f, 0.8f);
            player.getCooldowns().addCooldown(this, COOLDOWN);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.offense_armer.nitrogen_grenade",
                NitrogenGrenade.RADIUS, NitrogenGrenade.DURATION / 20).withColor(0x72DADB));
        tooltip.add(Component.translatable("tooltip.offense_armer.grenade_damage",
                NitrogenGrenade.DAMAGE, COOLDOWN / 20).withColor(0xBDD9E1));
    }
}
