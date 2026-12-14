package com.cmcy.offense_armer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 用和设备相同的刻度显示氮气。百分比取实际值，条形按帧间隔平滑。 */
public final class NitrogenBarOverlay {
    private NitrogenBarOverlay() {}

    public static void render(GuiGraphics g, DeltaTracker time) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || ClientAbilityState.level < 1) {
            return;
        }
        var font = mc.font;
        float capacity = Math.max(1f, ClientAbilityState.maxNitrogen);
        float target = ClientAbilityState.nitrogen;
        float delta = target - ClientAbilityState.displayNitrogen;
        if (target <= 0 || target >= capacity || Math.abs(delta) < capacity * 0.001f) {
            ClientAbilityState.displayNitrogen = target;
        } else {
            ClientAbilityState.displayNitrogen += delta * (float) (1 - Math.exp(-time.getGameTimeDeltaTicks() * 0.7));
        }
        boolean active = ClientAbilityState.active;
        int color = target < capacity * .2f ? IndustrialUi.AMBER : active ? IndustrialUi.MINT : IndustrialUi.DIM;
        g.fill(8, 8, 132, 34, 0xD5111E29);
        g.fill(8, 8, 10, 34, color);
        g.drawString(font, "N2", 15, 13, color, false);
        g.drawString(font, "Lv." + ClientAbilityState.level, 34, 13, IndustrialUi.TEXT, false);
        g.drawString(font, Component.translatable(active ? "gui.offense_armer.active" : "gui.offense_armer.idle"),
                66, 13, active ? IndustrialUi.MINT : IndustrialUi.DIM, false);
        String percent = (int) (100 * target / capacity) + "%";
        g.drawString(font, percent, 126 - font.width(percent), 13, color, false);
        IndustrialUi.gauge(g, 15, 25, 111, 5, ClientAbilityState.displayNitrogen / capacity, color, 10);
    }
}
