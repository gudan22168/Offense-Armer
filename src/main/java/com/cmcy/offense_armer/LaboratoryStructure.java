package com.cmcy.offense_armer;

import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Keep the lobby at grade even though the template origin is on the basement slab. */
public final class LaboratoryStructure extends Structure {
    static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE,Offense_armer.MODID);
    static final DeferredHolder<StructureType<?>,StructureType<LaboratoryStructure>> TYPE =
            TYPES.register("laboratory",() -> () -> simpleCodec(LaboratoryStructure::new));
    private static final ResourceLocation START =
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID,"abandoned_lab/start");
    static final int GRADE=13;
    private static final int[] X={0,10,21,32,42}, Z={0,8,17,26,34};

    LaboratoryStructure(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    // Samples are ordered from the front facade to the rear, with the door at index 2.
    static int grade(int[] heights) {
        int door=heights[2];
        int[] sorted=heights.clone();
        Arrays.sort(sorted);
        // At most two blocks of cut, four of fill, and two at the front steps.
        int lo=Math.max(sorted[sorted.length-1]-2,door-2);
        int hi=Math.min(sorted[0]+4,door+2);
        return lo>hi ? Integer.MIN_VALUE : Math.clamp(sorted[sorted.length/2],lo,hi);
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        var pool=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).get(START);
        if (pool==null || pool.size()==0) return Optional.empty();
        var rotation=Rotation.getRandom(c.random());
        var center=c.chunkPos().getMiddleBlockPosition(0);
        var corner=center.subtract(new BlockPos(21,0,17).rotate(rotation));
        int[] heights=new int[X.length*Z.length];
        int index=0;
        var generator=c.chunkGenerator();
        int min=Integer.MAX_VALUE, max=Integer.MIN_VALUE;
        for (int z:Z) for (int x:X) {
            var p=corner.offset(new BlockPos(x,0,z).rotate(rotation));
            int h=generator.getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.OCEAN_FLOOR_WG,
                    c.heightAccessor(),c.randomState());
            if (h<c.heightAccessor().getMinBuildHeight()+GRADE+1 || h+17>=c.heightAccessor().getMaxBuildHeight())
                return Optional.empty();
            min=Math.min(min,h);
            max=Math.max(max,h);
            if (max-min>6) return Optional.empty();
            if (generator.getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.WORLD_SURFACE_WG,
                    c.heightAccessor(),c.randomState())>h) return Optional.empty();
            heights[index++]=h;
        }
        int floor=grade(heights);
        if (floor==Integer.MIN_VALUE) {
            // Same rectangle, opposite frontage. No second heightmap scan.
            int swap=heights[2];
            heights[2]=heights[22];
            heights[22]=swap;
            floor=grade(heights);
            if (floor==Integer.MIN_VALUE) return Optional.empty();
            corner=corner.offset(new BlockPos(42,0,34).rotate(rotation));
            rotation=rotation.getRotated(Rotation.CLOCKWISE_180);
        }
        var origin=corner.atY(floor-GRADE);
        var template=pool.getRandomTemplate(c.random());
        var manager=c.structureTemplateManager();
        var bounds=template.getBoundingBox(manager,origin,rotation);
        // Vanilla beard_thin uses minY + groundLevelDelta. A default of 1 digs a moat 12 blocks deep.
        var piece=new PoolElementStructurePiece(manager,template,origin,GRADE,rotation,bounds,
                LiquidSettings.IGNORE_WATERLOGGING);
        return Optional.of(new GenerationStub(center.atY(floor),builder -> builder.addPiece(piece)));
    }

    @Override public void afterPlace(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
                                     RandomSource random, BoundingBox clip, ChunkPos chunk, PiecesContainer pieces) {
        if (pieces.pieces().isEmpty() || !(pieces.pieces().getFirst() instanceof PoolElementStructurePiece piece)
                || piece.getGroundLevelDelta()!=GRADE) return;
        var origin=piece.getPosition().above(GRADE);
        var turn=piece.getRotation();
        var box=piece.getBoundingBox();
        var right=new BlockPos(1,0,0).rotate(turn);
        var back=new BlockPos(0,0,1).rotate(turn);
        // Restrict every write to this chunk. Never read another chunk's heightmap during decoration.
        for (int x=Math.max(clip.minX(),box.minX()-3);x<=Math.min(clip.maxX(),box.maxX()+3);x++) {
            for (int z=Math.max(clip.minZ(),box.minZ()-3);z<=Math.min(clip.maxZ(),box.maxZ()+3);z++) {
                int dx=x-origin.getX(), dz=z-origin.getZ();
                int u=dx*right.getX()+dz*right.getZ(), v=dx*back.getX()+dz*back.getZ();
                support(level,new BlockPos(x,origin.getY(),z),u,v);
            }
        }
    }

    static void support(WorldGenLevel l, BlockPos lobby, int x, int z) {
        int distance=Math.max(Math.max(1-x,x-41),Math.max(3-z,z-33));
        boolean approach=x>=17 && x<=25 && z<0;
        int depth=LabProtection.supportDepth(x,z);
        boolean outside=depth==0;
        if (outside) depth=approach ? Math.max(1,-z-1) : Math.max(1,distance);
        if (approach) {
            for (int y=0;y<=3;y++) {
                var p=lobby.above(y);
                var state=l.getBlockState(p);
                if (state.is(net.minecraft.tags.BlockTags.DIRT) || state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                        || state.is(Blocks.SNOW) || state.is(Blocks.SAND) || state.is(Blocks.GRAVEL))
                    l.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
            }
        }
        for (int i=0;i<16;i++) {
            var p=lobby.below(depth+i);
            if (l.isOutsideBuildHeight(p)) break;
            var state=l.getBlockState(p);
            if (!state.isAir() && !state.canBeReplaced() && !state.liquid()) break;
            Block material=outside && i==0 ? Blocks.GRASS_BLOCK : outside && i<3 ? Blocks.DIRT : Blocks.STONE;
            l.setBlock(p,material.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
    }
}
