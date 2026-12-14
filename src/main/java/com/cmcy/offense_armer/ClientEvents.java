package com.cmcy.offense_armer;

import net.minecraft.client.Minecraft;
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
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        lastPlayer = null;
        burstKeyDown = false;
        ClientAbilityState.reset();
        ClientPlantLinks.set(null, java.util.List.of());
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
        boolean down = ClientAbilityState.active && ClientAbilityState.level >= 5
                && mc.screen == null && mc.isWindowActive() && ClientSetup.BURST_KEY.isDown();
        if (down != burstKeyDown) {
            burstKeyDown = down;
            PacketDistributor.sendToServer(new ModNetwork.SetBurstPayload(down));
        }
    }
}
