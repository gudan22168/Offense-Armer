package com.cmcy.offense_armer;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Keep the type on the printed labels readable without spilling into the next instrument. */
final class IndustrialUi {
    private IndustrialUi() {}

    static void label(GuiGraphics g, Font font, Component text, int x, int y, int width, int color) {
        float scale = Math.min(1f, (float) width / Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    static void center(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x - 1, y - 1, x + 16, y + 16, 0xFF545954);
        g.fill(x, y, x + 16, y + 16, 0xFF90938D);
    }

    static void dial(GuiGraphics g, int x, int y, float fraction) {
        double angle = Math.toRadians(210 - 240 * Math.clamp(fraction, 0f, 1f));
        double dx = Math.cos(angle), dy = -Math.sin(angle);
        for (int i = -4; i <= 17; i++) {
            int px = x + (int) Math.round(i * dx);
            int py = y + (int) Math.round(i * dy);
            g.fill(px, py, px + 2, py + 2, 0xFFB3361A);
        }
        g.fill(x - 2, y - 2, x + 4, y + 4, 0xFF593728);
        g.fill(x, y, x + 2, y + 2, 0xFFFFCF72);
    }
}
