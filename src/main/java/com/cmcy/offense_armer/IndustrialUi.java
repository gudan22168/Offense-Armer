package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;

/** 设备共用的像素边框、嵌入式槽位与刻度表。 */
final class IndustrialUi {
    static final int CASE = 0xFF121E28;
    static final int EDGE = 0xFF425768;
    static final int WELL = 0xFF081019;
    static final int PANEL = 0xFF20313E;
    static final int TEXT = 0xFFE9F2F5;
    static final int DIM = 0xFFA1B6C4;
    static final int MINT = 0xFF69EDDB;
    static final int AIR = 0xFF88B8FF;
    static final int AMBER = 0xFFFFB852;

    private IndustrialUi() {}

    static void chassis(GuiGraphics g, int x, int y, int w, int h, int accent) {
        g.fill(x + 3, y, x + w - 3, y + h, EDGE);
        g.fill(x, y + 3, x + w, y + h - 3, EDGE);
        g.fill(x + 1, y + 4, x + w - 1, y + h - 4, CASE);
        g.fill(x + 4, y + 1, x + w - 4, y + h - 1, CASE);
        g.fill(x + 4, y + 2, x + w - 4, y + 23, PANEL);
        g.fill(x + 7, y + 7, x + 10, y + 18, accent);
        g.fill(x + 5, y, x + 36, y + 2, accent);
        for (int i = 0; i < 4; i++) {
            int end = x + w - 8 - i * 5;
            g.fill(end - 3, y + h - 4, end, y + h - 2, accent);
        }
    }

    static void slot(GuiGraphics g, int x, int y, int edge) {
        g.fill(x - 1, y - 1, x + 17, y + 17, edge);
        g.fill(x, y, x + 16, y + 16, WELL);
        g.fill(x, y + 1, x + 16, y + 16, 0xFF1B2A36);
    }

    static void gauge(GuiGraphics g, int x, int y, int width, int height, float fraction, int color, int ticks) {
        g.fill(x, y, x + width, y + height, WELL);
        if (fraction > 0) {
            int filled = Math.clamp((int) (width * fraction), 1, width);
            g.fill(x, y, x + filled, y + height, color);
            g.fill(x, y, x + filled, y + 1, 0x40FFFFFF);
            g.fill(x, y + height - 1, x + filled, y + height, 0x42000000);
        }
        for (int i = 1; i < ticks; i++) {
            int mark = x + width * i / ticks;
            g.fill(mark, y, mark + 1, y + height, 0xAD091420);
        }
    }
}
