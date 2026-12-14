package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * 能量能力查找工具。
 * 有些模组（如 Mekanism 的机器）只在配置过的方向暴露 IEnergyStorage，
 * 所以无方向查找失败时再逐个方向尝试。
 */
public final class EnergyHelper {
    private EnergyHelper() {
    }

    /** 找任意能量能力（不管能否接收），用于读取电量显示。 */
    @Nullable
    public static IEnergyStorage findAny(Level level, BlockPos pos) {
        IEnergyStorage s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (s != null) {
            return s;
        }
        for (Direction d : Direction.values()) {
            s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, d);
            if (s != null) {
                return s;
            }
        }
        return null;
    }

    /** NeoForge 负责区块重载、机器替换和面配置变更时的能力失效。 */
    static final class Receiver {
        private final List<BlockCapabilityCache<IEnergyStorage, Direction>> ports = new ArrayList<>(7);
        private final IEnergyStorage[] seen = new IEnergyStorage[7];

        Receiver(ServerLevel level, BlockPos pos) {
            ports.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos, null));
            for (Direction side : Direction.values()) {
                ports.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos, side));
            }
        }

        int accept(int offer) {
            int remaining = offer;
            int count = 0;
            // 一个能力可能同时出现在多个面。同一个实例每轮只尝试一次。
            portsLoop:
            for (var port : ports) {
                var storage = port.getCapability();
                if (storage == null) {
                    continue;
                }
                for (int i = 0; i < count; i++) {
                    if (seen[i] == storage) {
                        continue portsLoop;
                    }
                }
                seen[count++] = storage;
                // 部分模组的 canReceive 与实际侧面设置不一致，以实际接收量为准。
                remaining -= Math.clamp(storage.receiveEnergy(remaining, false), 0, remaining);
                if (remaining == 0) {
                    break;
                }
            }
            java.util.Arrays.fill(seen, 0, count, null);
            return offer - remaining;
        }
    }
}
