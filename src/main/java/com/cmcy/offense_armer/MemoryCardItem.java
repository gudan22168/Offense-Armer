package com.cmcy.offense_armer;

import java.util.List;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 保留原 memory_card 注册名以兼容旧存档。终端只携带可共享的研究数据，个人训练记录始终取自当前持有者。 */
public final class MemoryCardItem extends Item {
    static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Offense_armer.MODID);
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RESEARCH =
            COMPONENTS.register("research", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.intRange(0, DevelopmentProgress.DARK_MAY))
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());

    MemoryCardItem() {
        super(new Properties().stacksTo(1));
    }

    static int data(ItemStack stack) {
        return stack.is(ModItems.MEMORY_CARD.get()) ? stack.getOrDefault(RESEARCH.get(), 0) : 0;
    }

    static boolean writeDarkMay(ItemStack stack) {
        if (!stack.is(ModItems.MEMORY_CARD.get()) || data(stack) != 0) return false;
        stack.set(RESEARCH.get(), DevelopmentProgress.DARK_MAY);
        return true;
    }

    static ItemStack researchCopy() {
        var stack = new ItemStack(ModItems.MEMORY_CARD.get());
        writeDarkMay(stack);
        return stack;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copyWithCount(1);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                    new TerminalMenu(id, inventory, hand), Component.translatable("terminal.offense_armer.title")));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(data(stack) == 0
                ? "tooltip.offense_armer.card_blank" : "tooltip.offense_armer.card_may").withColor(0x90E5C3));
        tooltip.add(Component.translatable("tooltip.offense_armer.card_open").withColor(0xC8C7B9));
    }
}
