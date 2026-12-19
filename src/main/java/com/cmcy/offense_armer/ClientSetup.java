package com.cmcy.offense_armer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = Offense_armer.MODID, value = Dist.CLIENT)
public class ClientSetup {
    public static final KeyMapping TOGGLE_ABILITY_KEY = new KeyMapping(
            "key.offense_armer.toggle_ability",
            InputConstants.KEY_X,
            "key.categories.offense_armer"
    );

    public static final KeyMapping BURST_KEY = new KeyMapping(
            "key.offense_armer.burst",
            InputConstants.KEY_R,
            "key.categories.offense_armer"
    );

    static void registerConfigScreen(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> ModConfigScreen.create(parent));
    }

    @SubscribeEvent
    public static void scannerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional e) {
        ScanRing.register(e);
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_ABILITY_KEY);
        event.register(BURST_KEY);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "nitrogen_bar"),
                NitrogenBarOverlay::render
        );
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.LAB.get(), LabScreen::new);
        event.register(ModMenus.TERMINAL.get(), TerminalScreen::new);
        event.register(ModMenus.NITROGEN_GENERATOR.get(), NitrogenGeneratorScreen::new);
        event.register(ModMenus.GEOTHERMAL_PLANT.get(), GeothermalPlantScreen::new);
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.MACH_RING.get(), MachRingParticle.Provider::new);
        event.registerSpriteSet(ModParticles.NITRO_GLOW.get(), NitroGlowParticle.Provider::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LabSeat.TYPE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.POD_BE.get(), HatchRenderer::new);
        event.registerEntityRenderer(NitrogenGrenade.TYPE.get(), ThrownItemRenderer::new);
    }

    @SubscribeEvent
    public static void fluid(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override public int getTintColor() { return 0xffb3f6ff; }
            @Override public ResourceLocation getStillTexture() { return ResourceLocation.withDefaultNamespace("block/water_still"); }
            @Override public ResourceLocation getFlowingTexture() { return ResourceLocation.withDefaultNamespace("block/water_flow"); }
        }, CryoFluid.TYPE);
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            renderer.addLayer(new NitrogenShellLayer(renderer, skin == PlayerSkin.Model.SLIM));
        }
    }
}
