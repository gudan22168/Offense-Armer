package com.cmcy.offense_armer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** 每台电站独立轮转。未接收的份额可以在同一刻交给其他设备。 */
final class WirelessEnergy {
    private static final int DEVICES_PER_TICK = 16;
    private final Map<BlockPos, EnergyHelper.Receiver> cache = new HashMap<>();
    private int cursor;

    void forget(BlockPos target) {
        cache.remove(target);
    }

    void clear() {
        cache.clear();
        cursor = 0;
    }

    int distribute(ServerLevel level, BlockPos source, List<BlockPos> links, int budget) {
        int count = links.size();
        if (budget <= 0 || count == 0) {
            return 0;
        }
        int start = cursor % count;
        cursor = (start + 1) % count;
        int batch = Math.min(count, DEVICES_PER_TICK);
        int remaining = budget;
        for (int pass = 0; pass < 2 && remaining > 0; pass++) {
            for (int i = 0; i < batch && remaining > 0; i++) {
                BlockPos target = links.get((start + i) % count);
                if (source.distSqr(target) > Config.geoWirelessRadius * Config.geoWirelessRadius
                        || !level.hasChunkAt(target)) {
                    continue;
                }
                var receiver = cache.computeIfAbsent(target, pos -> new EnergyHelper.Receiver(level, pos));
                int offer = pass == 0 ? Math.ceilDiv(remaining, batch - i) : remaining;
                remaining -= receiver.accept(offer);
            }
        }
        return budget - remaining;
    }
}
