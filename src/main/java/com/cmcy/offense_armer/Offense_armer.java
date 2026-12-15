package com.cmcy.offense_armer;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * 《魔法禁书目录》绢旗最爱的「氮气装甲」能力还原 mod。
 * NeoForge 1.21.1。
 */
@Mod(Offense_armer.MODID)
public class Offense_armer {
    public static final String MODID = "offense_armer";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Offense_armer(IEventBus modEventBus, ModContainer modContainer) {
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        MemoryCardItem.COMPONENTS.register(modEventBus);
        LaboratoryStructure.TYPES.register(modEventBus);
        LabDecor.register();
        CryoFluid.TYPES.register(modEventBus);
        CryoFluid.FLUIDS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        LabSeat.register(modEventBus);
        ModItems.CREATIVE_MODE_TABS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        FreezingEffect.EFFECTS.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        if (FMLEnvironment.dist.isClient() && ModList.get().isLoaded("cloth_config")) {
            ClientSetup.registerConfigScreen(modContainer);
        }

        LOGGER.info("Offense Armer (氮气装甲) 加载完成。");
    }
}
