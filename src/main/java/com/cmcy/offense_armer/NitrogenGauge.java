package com.cmcy.offense_armer;

/** 100 像素底图中只有第 2 到 97 列是液面。满格、非满、空格分别显示。 */
final class NitrogenGauge {
    static final int INSET = 2;
    static final int WIDTH = 96;

    private NitrogenGauge() {}

    static int pixels(float displayed, float actual, float capacity) {
        if (actual <= 0 || capacity <= 0) return 0;
        if (actual >= capacity) return WIDTH;
        return Math.clamp((int) (WIDTH * (double) displayed / capacity), 1, WIDTH - 1);
    }
}
