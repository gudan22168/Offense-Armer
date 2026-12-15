package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public final class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "textures/gui/terminal.png");
    private static final int INK = 0xFF213927;
    private static final int MID = 0xFF3F5B38;
    private static final int LIGHT = 0xFFD0E5A3;
    private static final int CASE = 0xFF413F38;
    private static final int TABS = 5;
    private int tab;
    private int guide;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 264;
        imageHeight = 192;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("terminal.offense_armer." + key, args);
    }

    @Override
    protected void renderBg(GuiGraphics g, float delta, int mx, int my) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        IndustrialUi.label(g, font, title, 28, 10, 155, CASE);
        g.drawString(font, "OA / MC-06", 185, 10, CASE, false);
        g.drawString(font, t("page." + tab), 25, 33, LIGHT, false);
        right(g, Component.literal("0" + (tab + 1) + " / 05"), 33, LIGHT);
        switch (tab) {
            case 0 -> profile(g);
            case 1 -> training(g);
            case 2 -> archive(g);
            case 3 -> handbook(g, mx, my);
            case 4 -> storage(g);
        }
        for (int i = 0; i < TABS; i++) {
            int x = 14 + i * 48;
            boolean hover = over(mx, my, x, 163, 44, 19);
            if (i == tab || hover) {
                g.fill(x + 1, 164, x + 43, 180, i == tab ? 0xFF376357 : 0xFFFFF0BD);
            }
            IndustrialUi.center(g, font, t("tab." + i), x + 22, 169, i == tab ? 0xFFFFFFFF : CASE);
        }
    }

    private void right(GuiGraphics g, Component text, int y, int color) {
        g.drawString(font, text, 239 - font.width(text), y, color, false);
    }

    private void paragraph(GuiGraphics g, Component text, int y) {
        for (var line : font.split(text, 214)) {
            g.drawString(font, line, 25, y, INK, false);
            y += 12;
        }
    }

    private void profile(GuiGraphics g) {
        int level = menu.level();
        IndustrialUi.label(g, font, t("level." + level), 25, 52, 153, INK);
        right(g, Component.literal("Lv. " + level), 52, INK);
        g.drawString(font, t("mastery"), 25, 71, MID, false);
        right(g, level == 0 ? Component.literal("--") :
                t("rating", t("grade." + Math.min(4, menu.mastery() / 20)), menu.mastery()), 71, INK);
        int fill = 214 * menu.mastery() / 100;
        g.fill(25, 83, 239, 91, 0xFF96B373);
        g.fill(25, 83, 25 + fill, 91, INK);
        for (int i = 1; i < 20; i++) {
            int x = 25 + 214 * i / 20;
            g.fill(x, 83, x + 1, 91, LIGHT);
        }
        g.drawString(font, t("status"), 25, 100, MID, false);
        right(g, t(ClientAbilityState.active ? "active" : "idle"), 100, INK);
        g.drawString(font, t("supply"), 25, 115, MID, false);
        right(g, Component.literal((int) ClientAbilityState.nitrogen + " / " +
                (int) ClientAbilityState.maxNitrogen), 115, INK);
        g.drawString(font, t("saving"), 25, 130, MID, false);
        right(g, Component.literal(menu.efficiency() + "%"), 130, INK);
    }

    private void training(GuiGraphics g) {
        int level = menu.level();
        if (level == NitrogenAbility.MAX_LEVEL) {
            g.drawString(font, t("complete"), 25, 51, INK, false);
        } else {
            var item = Component.translatable("item.offense_armer.ability_potion_" + (level + 1));
            IndustrialUi.label(g, font, t("next", item), 25, 51, 214, INK);
        }
        boolean gated = level == 1 || level == 2;
        var hint = gated ? t("required", menu.mastery()) :
                level == 0 ? t("start", ClientSetup.TOGGLE_ABILITY_KEY.getTranslatedKeyMessage()) : t("optional");
        if (level > 0 && minecraft.player != null && minecraft.player.isCreative()) hint = t("creative");
        IndustrialUi.label(g, font, hint, 25, 66, 214, MID);
        int y = 82;
        for (var skill : DevelopmentProgress.Skill.values()) {
            String name = skill.name().toLowerCase(Locale.ROOT);
            boolean unlocked = level >= skill.level;
            String mark = !unlocked ? "-" : (skill.flag & menu.skills()) != 0 ? "+" : " ";
            g.drawString(font, "[" + mark + "]", 25, y, MID, false);
            IndustrialUi.label(g, font, t("task." + name), 47, y, 155, unlocked ? INK : MID);
            right(g, Component.literal("Lv." + skill.level), y, MID);
            y += 15;
        }
    }

    private void archive(GuiGraphics g) {
        boolean known = ((menu.archives() | menu.research()) & DevelopmentProgress.DARK_MAY) != 0;
        g.drawString(font, t(known ? "may" : "locked"), 25, 53, INK, false);
        paragraph(g, t(known ? "may_text" : "locked_text"), 72);
    }

    private void handbook(GuiGraphics g, int mx, int my) {
        IndustrialUi.label(g, font, t("guide." + guide), 25, 52, 214, INK);
        if (guide == 0) {
            paragraph(g, t("help.0", ClientSetup.TOGGLE_ABILITY_KEY.getTranslatedKeyMessage(),
                    ClientSetup.BURST_KEY.getTranslatedKeyMessage()), 68);
        } else {
            paragraph(g, t("help." + guide), 68);
        }
        for (int x = 25; x <= 217; x += 192) {
            g.fill(x, 127, x + 22, 141, over(mx, my, x, 127, 22, 14) ? MID : INK);
            g.drawString(font, x == 25 ? "<" : ">", x + 8, 130, LIGHT, false);
        }
        IndustrialUi.center(g, font, Component.literal((guide + 1) + " / 4"), 132, 130, INK);
    }

    private void storage(GuiGraphics g) {
        g.drawString(font, t("card"), 25, 53, MID, false);
        IndustrialUi.label(g, font, t(menu.research() == 0 ? "blank" : "may"), 25, 69, 214, INK);
        g.drawString(font, t("record"), 25, 87, MID, false);
        right(g, Component.literal(menu.archives() == 0 ? "0 / 1" : "1 / 1"), 87, INK);
        paragraph(g, t("privacy"), 105);
    }

    private static boolean over(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void select(int index) {
        tab = Math.floorMod(index, TABS);
        if (tab == 2 && menu.research() != 0 && menu.archives() == 0 && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TerminalMenu.READ);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int mx = (int) x - leftPos, my = (int) y - topPos;
        if (button == 0) {
            for (int i = 0; i < TABS; i++) {
                if (over(mx, my, 14 + 48 * i, 163, 44, 19)) {
                    select(i);
                    return true;
                }
            }
            if (tab == 3 && (over(mx, my, 25, 127, 22, 14) || over(mx, my, 217, 127, 22, 14))) {
                guide = Math.floorMod(guide + (mx < 132 ? -1 : 1), 4);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        select(tab + (vertical < 0 ? 1 : -1));
        return true;
    }
}
