package com.cmcy.offense_armer;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Offense_armer.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Offense_armer.MODID);

    public static final DeferredBlock<CryoPod> POD = BLOCKS.register("cryo_pod",
            () -> new CryoPod(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()
                    .isSuffocating((s,l,p) -> false).isViewBlocking((s,l,p) -> false)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(CryoPod.LIT) ? 11 : 0)));
    static final DeferredBlock<Block> HATCH = BLOCKS.register("lab_hatch",
            () -> new Block(BlockBehaviour.Properties.of().noOcclusion().noCollission().noLootTable()));
    static final DeferredBlock<ProtectionCore> CORE = BLOCKS.register("protection_core",
            () -> new ProtectionCore(BlockBehaviour.Properties.of().strength(-1,3600000).lightLevel(s -> 13)
                    .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    static final DeferredBlock<Block> SEAL = BLOCKS.register("lab_seal",
            () -> new Block(BlockBehaviour.Properties.of().strength(-1,3600000).noLootTable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<ProtectionCore.Anchor>> CORE_BE =
            BLOCK_ENTITIES.register("protection_core",() -> BlockEntityType.Builder.of(ProtectionCore.Anchor::new,CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<CryoTank>> POD_BE =
            BLOCK_ENTITIES.register("cryo_pod",() -> BlockEntityType.Builder.of(CryoTank::new,POD.get()).build(null));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<PodLinks>> COMPUTER_BE =
            BLOCK_ENTITIES.register("archive_computer",() -> BlockEntityType.Builder.of(PodLinks::new,ModBlocks.COMPUTER.get()).build(null));

    public static final DeferredBlock<ArchiveComputerBlock> COMPUTER = BLOCKS.register("archive_computer",
            () -> new ArchiveComputerBlock(BlockBehaviour.Properties.of().strength(2).sound(SoundType.METAL)
                    .noOcclusion().lightLevel(state -> 5)));
    public static final DeferredBlock<DeveloperHead> DEVELOPER = BLOCKS.register("ability_developer_1",
            () -> new DeveloperHead(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    public static final DeferredBlock<NitrogenGeneratorBlock> NITROGEN_GENERATOR = BLOCKS.register("nitrogen_generator",
            () -> new NitrogenGeneratorBlock(BlockBehaviour.Properties.of().strength(3.0f).noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NitrogenGeneratorBlockEntity>> NITROGEN_GENERATOR_BE =
            BLOCK_ENTITIES.register("nitrogen_generator",
                    () -> BlockEntityType.Builder.of(NitrogenGeneratorBlockEntity::new, NITROGEN_GENERATOR.get()).build(null));

    public static final DeferredBlock<GeothermalPlantBlock> GEOTHERMAL_PLANT = BLOCKS.register("geothermal_plant",
            () -> new GeothermalPlantBlock(BlockBehaviour.Properties.of().strength(3.5f).noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeothermalPlantBlockEntity>> GEOTHERMAL_PLANT_BE =
            BLOCK_ENTITIES.register("geothermal_plant",
                    () -> BlockEntityType.Builder.of(GeothermalPlantBlockEntity::new, GEOTHERMAL_PLANT.get()).build(null));
}
