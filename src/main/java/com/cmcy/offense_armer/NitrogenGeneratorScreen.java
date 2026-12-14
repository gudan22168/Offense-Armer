package com.cmcy.offense_armer;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class NitrogenGeneratorScreen extends AbstractContainerScreen<NitrogenGeneratorMenu> {
    private final ItemStack bottle = new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get());

    public NitrogenGeneratorScreen(NitrogenGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 202;
        imageHeight = 202;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        IndustrialUi.chassis(g, x, y, imageWidth, imageHeight, IndustrialUi.MINT);
        g.fill(x + 154, y + 28, x + 194, y + 75, IndustrialUi.PANEL);
        for (var slot : menu.slots) {
            IndustrialUi.slot(g, x + slot.x, y + slot.y,
                    slot.index == NitrogenGeneratorMenu.SLOT_SIEVE ? IndustrialUi.MINT : IndustrialUi.EDGE);
        }
        g.fill(x + 8, y + 80, x + 194, y + 98, IndustrialUi.WELL);
    }

    private void metric(GuiGraphics g, String name, int y, int value, int capacity, int color) {
        g.drawString(font, name, 11, y, color, false);
        IndustrialUi.gauge(g, 37, y + 1, 78, 6, (float) value / capacity, color, 10);
        String percent = (100L * value / capacity) + "%";
        g.drawString(font, percent, 147 - font.width(percent), y, IndustrialUi.TEXT, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 15, 9, IndustrialUi.TEXT, false);
        String bottles = "× " + menu.getNitrogen() / NitrogenGeneratorBlockEntity.BOTTLE_COST;
        g.drawString(font, bottles, 191 - font.width(bottles), 9, IndustrialUi.MINT, false);
        g.renderItem(bottle, 171 - font.width(bottles), 4);
        metric(g, "FE", 32, menu.getEnergy(), NitrogenGeneratorBlockEntity.MAX_ENERGY, IndustrialUi.AMBER);
        metric(g, "AIR", 48, menu.getAir(), NitrogenGeneratorBlockEntity.MAX_AIR, IndustrialUi.AIR);
        metric(g, "N2", 64, menu.getNitrogen(), NitrogenGeneratorBlockEntity.MAX_NITROGEN, IndustrialUi.MINT);
        g.drawCenteredString(font, Component.translatable("gui.offense_armer.filter"), 174, 31, IndustrialUi.DIM);
        ItemStack filter = menu.getSlot(NitrogenGeneratorMenu.SLOT_SIEVE).getItem();
        if (!filter.isEmpty()) {
            g.drawCenteredString(font, Integer.toString(filter.getMaxDamage() - filter.getDamageValue()), 174, 64, IndustrialUi.MINT);
        }
        var status = menu.status();
        int color = switch (status) {
            case NO_POWER, MISSING_SIEVE, BLOCKED -> IndustrialUi.AMBER;
            default -> IndustrialUi.MINT;
        };
        Component label = Component.translatable("gui.offense_armer.generator." + status.name().toLowerCase(Locale.ROOT));
        g.fill(13, 86, 18, 91, color);
        g.drawString(font, label, 24, 85, color, false);
        g.drawString(font, playerInventoryTitle, 20, 104, IndustrialUi.DIM, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        if (hoveredSlot != null && hoveredSlot.hasItem()) {
            renderTooltip(g, mx, my);
        } else if (isHovering(143, 3, 52, 19, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bottling",
                    NitrogenGeneratorBlockEntity.BOTTLE_COST), mx, my);
        } else if (isHovering(9, 28, 138, 14, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_energy",
                    menu.getEnergy(), NitrogenGeneratorBlockEntity.MAX_ENERGY), mx, my);
        } else if (isHovering(9, 44, 138, 14, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_air",
                    menu.getAir(), NitrogenGeneratorBlockEntity.MAX_AIR), mx, my);
        } else if (isHovering(9, 60, 138, 14, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.bar_nitrogen",
                    menu.getNitrogen(), NitrogenGeneratorBlockEntity.MAX_NITROGEN), mx, my);
        } else if (isHovering(154, 28, 40, 47, mx, my)) {
            g.renderTooltip(font, Component.translatable("tooltip.offense_armer.slot_sieve"), mx, my);
        }
    }
}
