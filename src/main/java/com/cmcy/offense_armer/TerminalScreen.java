package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** A read-only terminal has no item slots. Keep the network menu without advertising a container to JEI. */
public final class TerminalScreen extends Screen implements MenuAccess<TerminalMenu> {
    private final TerminalMenu menu;
    private static final int WIDTH=264, HEIGHT=192;
    private int leftPos, topPos;
    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "textures/gui/terminal.png");
    private static final int INK = 0xFF213927;
    private static final int MID = 0xFF3F5B38;
    private static final int LIGHT = 0xFFD0E5A3;
    private static final int CASE = 0xFF413F38;
    private static final int TABS = 5;
    private int tab;
    private final TerminalGuide guide = new TerminalGuide();

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu=menu;
        tab = menu.startInArchive ? 2 : 0;
    }

    @Override public TerminalMenu getMenu() { return menu; }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        if (minecraft.player != null && minecraft.player.containerMenu == menu) minecraft.player.closeContainer();
        else super.onClose();
    }

    @Override public void removed() {
        if (minecraft.player != null) menu.removed(minecraft.player);
        super.removed();
    }

    @Override public void tick() {
        if (minecraft.player == null || minecraft.player.containerMenu != menu
                || !minecraft.player.isAlive() || minecraft.player.isRemoved()) onClose();
    }

    @Override protected void init() {
        super.init();
        leftPos=(width-WIDTH)/2;
        topPos=(height-HEIGHT)/2;
        guide.layout(width,height);
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("terminal.offense_armer." + key, args);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
        if (tab == 3) {
            guide.render(g,font,mouseX,mouseY);
            return;
        }
        g.blit(PANEL,leftPos,topPos,0,0,WIDTH,HEIGHT,WIDTH,HEIGHT);
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        renderPanel(g,mouseX,mouseY);
        g.pose().popPose();
    }

    private void renderPanel(GuiGraphics g,int mouseX,int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        IndustrialUi.label(g, font, title, 28, 10, 155, CASE);
        g.drawString(font, "OA / MC-06", 185, 10, CASE, false);
        g.drawString(font, t("page." + tab), 25, 33, LIGHT, false);
        right(g, Component.literal("0" + (tab + 1) + " / 05"), 33, LIGHT);
        switch (tab) {
            case 0 -> profile(g);
            case 1 -> training(g);
            case 2 -> archive(g);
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
        right(g, Component.literal("Lv. " + level), 52, MID);
        if (level == 0) {
            IndustrialUi.label(g,font,t("prep"),25,52,160,INK);
            boolean read=(menu.archives() & DevelopmentProgress.DARK_MAY)!=0;
            g.renderItem(ModItems.COMPUTER.get().getDefaultInstance(),24,67);
            g.renderItem(ModItems.DEVELOPER.get().getDefaultInstance(),24,88);
            task(g,read,menu.research()!=0 && !read ? t("study") : t("download"),71);
            task(g,menu.carryingDeveloper(),t("recover"),92);
            paragraph(g,t(read ? "recovered_hint" : "prep_hint"),113);
            return;
        }
        var skill=DevelopmentProgress.Skill.current(level);
        if (skill==null) {
            IndustrialUi.label(g,font,t("complete"),25,52,160,INK);
            paragraph(g,t("optional"),78);
            return;
        }
        IndustrialUi.label(g,font,t("level."+level),25,52,160,INK);
        boolean done=(skill.flag & menu.skills())!=0;
        var text=t("task."+skill.name().toLowerCase(Locale.ROOT));
        task(g,done,text,73);
        if (skill==DevelopmentProgress.Skill.FLIGHT && !done)
            right(g,Component.literal(menu.flightBlocks()+" / 48"),73,MID);
        g.drawString(font,t("mastery"),25,93,MID,false);
        right(g,Component.literal(menu.mastery()+" / 100"),93,INK);
        g.fill(25,105,239,110,0xff96b373);
        g.fill(25,105,25+214*menu.mastery()/100,110,INK);
        boolean creative=minecraft.player!=null && minecraft.player.isCreative();
        paragraph(g,t(creative ? "creative" : menu.mastery()==100 ? "pending" : "practice"),119);
    }

    private void task(GuiGraphics g,boolean done,Component label,int y) {
        int x=menu.level()==0 ? 45 : 25;
        g.drawString(font,done ? "[+]" : "[ ]",x,y,done ? 0xff206249 : MID,false);
        int end=menu.level()==4 && !done ? 192 : 239;
        IndustrialUi.label(g,font,label,x+20,y,end-x-20,INK);
    }

    private void archive(GuiGraphics g) {
        boolean known = ((menu.archives() | menu.research()) & DevelopmentProgress.DARK_MAY) != 0;
        g.drawString(font, t(known ? "may" : "locked"), 25, 53, INK, false);
        paragraph(g, t(known ? "may_text" : "locked_text"), 72);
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
        if (tab==3) {
            select(guide.click(x,y,button));
            return true;
        }
        int mx = (int) x - leftPos, my = (int) y - topPos;
        if (button == 0) {
            for (int i = 0; i < TABS; i++) {
                if (over(mx, my, 14 + 48 * i, 163, 44, 19)) {
                    select(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if (tab==3 && button==0) { guide.drag(x,y); return true; }
        return super.mouseDragged(x,y,button,dx,dy);
    }

    @Override public boolean mouseReleased(double x,double y,int button) {
        if (tab==3 && button==0) { guide.release(x,y); return true; }
        return super.mouseReleased(x,y,button);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (tab==3 && key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && guide.back()) return true;
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key,scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        if (tab==3) { guide.wheel(x,y,vertical); return true; }
        select(tab + (vertical < 0 ? 1 : -1));
        return true;
    }
}
