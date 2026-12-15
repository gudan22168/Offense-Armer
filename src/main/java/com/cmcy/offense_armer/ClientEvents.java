package com.cmcy.offense_armer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 客户端按键处理：按 X 切换能力开关、按 R 爆冲。
 */
@EventBusSubscriber(modid = Offense_armer.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static boolean burstKeyDown;
    private static LocalPlayer lastPlayer;

    @SubscribeEvent
    public static void industryTips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.getItem() instanceof AbilityPotionItem) {
            event.getToolTip().add(Component.translatable("tooltip.offense_armer.creative_only")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        String tip;
        if (stack.is(ModItems.DEVELOPER.get())) {
            tip = "developer";
        } else if (stack.is(ModItems.COMPUTER.get())) {
            tip = "computer";
        } else if (stack.is(ModItems.NITROGEN_BOTTLE.get())) {
            tip = "gas";
        } else if (stack.is(ModItems.LIQUID_NITROGEN_BOTTLE.get())) {
            tip = "liquid";
        } else if (stack.is(ModItems.GEOTHERMAL_PLANT.get())) {
            tip = "plant";
        } else if (stack.is(ModItems.NITROGEN_GENERATOR.get())) {
            tip = "generator";
        } else if (stack.is(ModItems.POWER_LINKER.get())) {
            tip = "linker";
        } else if (stack.is(ModItems.HEAT_ROD.get())) {
            tip = "rod";
        } else if (stack.is(ModItems.CARBON_SIEVE.get())) {
            tip = "sieve";
        } else {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.offense_armer.guide." + tip)
                .withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        lastPlayer = null;
        burstKeyDown = false;
        ClientAbilityState.reset();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        if (lastPlayer != mc.player) {
            lastPlayer = mc.player;
            burstKeyDown = false;
        }
        while (ClientSetup.TOGGLE_ABILITY_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new ModNetwork.ToggleAbilityPayload());
        }
        var input = mc.player.input;
        boolean steering = input.forwardImpulse != 0 || input.leftImpulse != 0 || input.jumping || input.shiftKeyDown;
        boolean down = steering && mc.player.getAbilities().flying && !mc.player.isPassenger()
                && ClientAbilityState.active && ClientAbilityState.level >= 5
                && mc.screen == null && mc.isWindowActive() && ClientSetup.BURST_KEY.isDown();
        if (down != burstKeyDown) {
            burstKeyDown = down;
            PacketDistributor.sendToServer(new ModNetwork.SetBurstPayload(down));
        }
    }
}
