package com.cmcy.offense_armer;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class NitrogenGeneratorScreen extends AbstractContainerScreen<NitrogenGeneratorMenu> {
    private final ItemStack bottle = new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get());

    public NitrogenGeneratorScreen(NitrogenGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 202;
        imageHeight = 202;
    }

    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "textures/gui/compressor.png");
    private static final int INK = 0xFF293B37;

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        for (var slot : menu.slots) {
            IndustrialUi.slot(g, leftPos + slot.x, topPos + slot.y);
        }
    }

    private void meter(GuiGraphics g, String name, int x, int value, int capacity, int color) {
        IndustrialUi.center(g, font, Component.literal(name), x, 28, INK);
        float fraction = Math.clamp((float) value / capacity, 0f, 1f);
        int height = value > 0 ? Math.max(1, Math.round(25 * fraction)) : 0;
        if (height > 0) {
            g.fill(x - 8, 64 - height, x + 8, 64, color);
            g.fill(x - 8, 64 - height, x + 8, 65 - height, 0xADFFFFFF);
            g.fill(x + 5, 64 - height, x + 8, 64, 0x38000000);
        }
        g.fill(x - 6, 39, x - 4, 64, 0x62FFFFFF);
        for (int i = 44; i < 64; i += 5) {
            g.fill(x + 3, i, x + 8, i + 1, 0xE8FFFFFF);
        }
        IndustrialUi.center(g, font, Component.literal((100L * value / capacity) + "%"), x, 69, INK);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        IndustrialUi.label(g, font, title, 34, 9, 101, INK);
        String bottles = "× " + menu.getNitrogen() / NitrogenGeneratorBlockEntity.BOTTLE_COST;
        g.drawString(font, bottles, 181 - font.width(bottles), 9, INK, false);
        g.renderItem(bottle, 139, 4);
        meter(g, "FE", 33, menu.getEnergy(), NitrogenGeneratorBlockEntity.MAX_ENERGY, 0xFFE39C2D);
        meter(g, "AIR", 77, menu.getAir(), NitrogenGeneratorBlockEntity.MAX_AIR, 0xFF639DD4);
        meter(g, "N2", 121, menu.getNitrogen(), NitrogenGeneratorBlockEntity.MAX_NITROGEN, 0xFF22C9AC);
        IndustrialUi.center(g, font, Component.translatable("gui.offense_armer.filter"), 174, 30, INK);
        ItemStack filter = menu.getSlot(NitrogenGeneratorMenu.SLOT_SIEVE).getItem();
        String life = filter.isEmpty() ? "—" : Integer.toString(filter.getMaxDamage() - filter.getDamageValue());
        IndustrialUi.center(g, font, Component.literal(life), 174, 66, INK);
        var status = menu.status();
        boolean warn = switch (status) {
            case NO_POWER, MISSING_SIEVE, BLOCKED -> true;
            default -> false;
        };
        if (warn) g.fill(9, 81, 193, 97, 0xFFF6D099);
        g.fill(13, 86, 18, 91, warn ? 0xFFAD431C : 0xFF21704E);
        var label = Component.translatable("gui.offense_armer.generator." + status.name().toLowerCase(Locale.ROOT));
        IndustrialUi.label(g, font, label, 24, 85, 165, INK);
        g.drawString(font, playerInventoryTitle, 20, 104, INK, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        if (hoveredSlot != null && hoveredSlot.hasItem()) {
            renderTooltip(g, mx, my);
        } else if (isHovering(137, 3, 48, 19, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bottling",
                    NitrogenGeneratorBlockEntity.BOTTLE_COST), mx, my);
        } else if (isHovering(16, 25, 34, 53, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_energy",
                    menu.getEnergy(), NitrogenGeneratorBlockEntity.MAX_ENERGY), mx, my);
        } else if (isHovering(60, 25, 34, 53, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_air",
                    menu.getAir(), NitrogenGeneratorBlockEntity.MAX_AIR), mx, my);
        } else if (isHovering(104, 25, 34, 53, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_nitrogen",
                    menu.getNitrogen(), NitrogenGeneratorBlockEntity.MAX_NITROGEN), mx, my);
        } else if (isHovering(154, 28, 40, 47, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.slot_sieve"), mx, my);
        }
    }
}
