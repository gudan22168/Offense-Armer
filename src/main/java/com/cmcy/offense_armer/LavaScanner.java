package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** 由近到远查找下方的源熔岩，分摊到每个游戏刻。 */
final class LavaScanner {
    static final int BLOCK_LIMIT = 1024;
    private static final int COLUMN_LIMIT = 8;
    private static int cachedRadius = -1;
    private static List<BlockPos> offsets = List.of();

    private int column;
    private int depth;
    private long window = Long.MIN_VALUE;
    private int extracted;
    private int columnsVisited;
    private int lastReads;

    // 同一服务端的电站共享偏移表。先扫中心，再逐圈向外扩展，裁剪到圆内。
    private static List<BlockPos> offsets(int radius) {
        if (radius != cachedRadius) {
            List<BlockPos> result = new ArrayList<>();
            result.add(BlockPos.ZERO);
            for (int d = 1; d <= radius; d++) {
                for (int i = -d; i <= d; i++) {
                    if (d * d + i * i > radius * radius) {
                        continue;
                    }
                    result.add(new BlockPos(-d, 0, i));
                    result.add(new BlockPos(d, 0, i));
                    if (Math.abs(i) < d) {
                        result.add(new BlockPos(i, 0, -d));
                        result.add(new BlockPos(i, 0, d));
                    }
                }
            }
            offsets = List.copyOf(result);
            cachedRadius = radius;
        }
        return offsets;
    }

    int lastReads() {
        return lastReads;
    }

    int scan(ServerLevel level, BlockPos origin, GeothermalPlantBlockEntity plant) {
        lastReads = 0;
        List<BlockPos> positions = offsets(Config.geoRadius);
        long now = Math.floorDiv(level.getGameTime() + origin.hashCode(), 20);
        if (now != window) {
            window = now;
            extracted = 0;
            columnsVisited = 0;
        }
        int maxDepth = origin.getY() - level.getMinBuildHeight();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < COLUMN_LIMIT && columnsVisited < positions.size()
                && lastReads < BLOCK_LIMIT && extracted < Config.geoLavaPerScan && plant.canExtractLava(); i++) {
            BlockPos offset = positions.get(column % positions.size());
            int x = origin.getX() + offset.getX();
            int z = origin.getZ() + offset.getZ();
            p.set(x, origin.getY(), z);
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk != null && level.getWorldBorder().isWithinBounds(p)) {
                // 一列只查一次区块，跳过不含熔岩的整个区段。
                int checkedSection = -1;
                while (depth < maxDepth) {
                    if (lastReads >= BLOCK_LIMIT) {
                        return extracted;
                    }
                    int y = origin.getY() - ++depth;
                    int index = chunk.getSectionIndex(y);
                    if (index != checkedSection) {
                        checkedSection = index;
                        var section = chunk.getSection(index);
                        if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.LAVA))) {
                            depth += y & 15;
                            continue;
                        }
                    }
                    p.set(x, y, z);
                    lastReads++;
                    var state = chunk.getBlockState(p);
                    if (state.is(Blocks.LAVA) && state.getValue(LiquidBlock.LEVEL) == 0) {
                        BlockPos source = p.immutable();
                        if (TerrainAccess.mayChange(FakePlayerFactory.getMinecraft(level), source, state)
                                && plant.canExtractLava() && level.setBlock(source, Blocks.AIR.defaultBlockState(), 3)) {
                            plant.creditLava(level);
                            extracted++;
                        }
                        break;
                    }
                }
            }
            depth = 0;
            column = (column + 1) % positions.size();
            columnsVisited++;
        }
        return extracted;
    }
}
