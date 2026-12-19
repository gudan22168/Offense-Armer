package com.cmcy.offense_armer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PodLinks extends BlockEntity {
    private final List<BlockPos> links=new ArrayList<>();
    PodLinks(BlockPos p, BlockState s) { super(ModBlocks.COMPUTER_BE.get(),p,s); }

    private void prune() {
        if (level!=null && !level.isClientSide && links.removeIf(p -> level.hasChunkAt(p)
                && level.getBlockEntity(p) instanceof CryoTank t && t.developer())) setChanged();
    }
    int size() { prune(); return links.size(); }
    BlockPos position(int i) { return i>=0 && i<size() ? links.get(i) : null; }
    CryoTank get(int i) {
        var p=position(i);
        return p!=null && level.hasChunkAt(p) && level.getBlockEntity(p) instanceof CryoTank t && !t.developer() ? t : null;
    }

    // Only an explicit link operation searches block entities. Do not force nearby chunks to load.
    void connect(ServerLevel l) {
        prune();
        links.removeIf(p -> l.hasChunkAt(p) && !(l.getBlockEntity(p) instanceof CryoTank));
        int cx=worldPosition.getX()>>4, cz=worldPosition.getZ()>>4;
        for (int x=cx-2;x<=cx+2;x++) for (int z=cz-2;z<=cz+2;z++) {
            var chunk=l.getChunkSource().getChunkNow(x,z);
            if (chunk==null) continue;
            for (var e : chunk.getBlockEntities().entrySet()) {
                var p=e.getKey();
                if (e.getValue() instanceof CryoTank tank && !tank.developer() && p.closerThan(worldPosition,32) && !links.contains(p)
                        && links.size()<128) links.add(p.immutable());
            }
        }
        links.sort(Comparator.naturalOrder());
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag n, HolderLookup.Provider lookup) {
        super.saveAdditional(n,lookup);
        n.putLongArray("Pods",links.stream().mapToLong(BlockPos::asLong).toArray());
    }
    @Override protected void loadAdditional(CompoundTag n, HolderLookup.Provider lookup) {
        super.loadAdditional(n,lookup);
        links.clear();
        if (n.getBoolean("Prewired")) {
            Direction front=getBlockState().getValue(ArchiveComputerBlock.FACING);
            for (int z : new int[]{9,17}) for (int x : new int[]{13,17,25,29})
                links.add(worldPosition.relative(front,x-7).relative(front.getClockWise(),z-12).below());
        } else for (long key : n.getLongArray("Pods")) {
            var p=BlockPos.of(key);
            if (p.closerThan(worldPosition,32) && links.size()<128) links.add(p);
        }
    }
}
