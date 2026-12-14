package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class GeothermalPlantScreen extends AbstractContainerScreen<GeothermalPlantMenu> {
    private static final int W = 252;
    private static final int ROW_Y = 96;
    private static final int ROW_H = 22;
    private static final int FOOTER = ROW_Y + ROW_H * ClientPlantLinks.ROWS + 3;
    private static final int H = FOOTER + 25;
    private static final int BG = 0xFF0E141C;
    private static final int PANEL = 0xFF192634;
    private static final int HOVER = 0xFF294050;
    private static final int ACCENT = 0xFF5CE0D4;
    private static final int TEXT = 0xFFDFE8F0;
    private static final int DIM = 0xFF98AEC0;
    private static final int WARN = 0xFFFFBA74;
    private int confirmTicks;

    public GeothermalPlantScreen(GeothermalPlantMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.offense_armer.plant." + key, args);
    }

    @Override
    protected void containerTick() {
        if (confirmTicks > 0) {
            confirmTicks--;
        }
    }

    private String deviceName(BlockPos pos) {
        if (minecraft == null || minecraft.level == null || !minecraft.level.hasChunkAt(pos)) {
            return label("offline").getString();
        }
        var state = minecraft.level.getBlockState(pos);
        return state.isAir() ? label("removed").getString() : state.getBlock().getName().getString();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + W, y + H, BG);
        g.fill(x, y, x + W, y + 2, ACCENT);
        g.fill(x, y + 23, x + W, y + 24, HOVER);
        g.fill(x, y + 79, x + W, y + 80, HOVER);
    }

    private void bar(GuiGraphics g, int x, int y, int width, int value, int max) {
        g.fill(x, y, x + width, y + 5, 0xFF070C12);
        if (max > 0 && value > 0) {
            g.fill(x, y, x + (int) ((long) width * Math.min(value, max) / max), y + 5, ACCENT);
        }
    }

    private void right(GuiGraphics g, Component text, int y, int color) {
        g.drawString(font, text, W - 10 - font.width(text), y, color, false);
    }

    private static boolean over(double mx, double my, int x, int y, int width) {
        return mx >= x && mx < x + width && my >= y && my < y + 16;
    }

    private void button(GuiGraphics g, int x, int y, int width, Component text, boolean hover, boolean destructive) {
        g.fill(x, y, x + width, y + 16, destructive ? (hover ? 0xFF893F43 : 0xFF442931) : hover ? HOVER : PANEL);
        g.drawString(font, text, x + (width - font.width(text)) / 2, y + 4, destructive ? 0xFFFFC5BE : TEXT, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        g.drawString(font, title, 10, 9, ACCENT, false);
        right(g, Component.literal(menu.getOutput() + " FE/t"), 9, TEXT);
        int energy = menu.getEnergy();
        int max = GeothermalPlantBlockEntity.MAX_ENERGY;
        g.drawString(font, energy + " / " + max + " FE", 10, 29, TEXT, false);
        right(g, label("fuel", (menu.getLavaFuel() + 19) / 20), 29, WARN);
        bar(g, 10, 41, W - 20, energy, max);
        int rod = menu.getRodDurability();
        g.drawString(font, rod < 0 ? label("no_rod") : label("rod", rod), 10, 51, rod < 0 ? DIM : TEXT, false);
        right(g, label("mined", menu.getLavaMined()), 51, DIM);
        int scan = menu.getLastScanFound();
        Component status = switch (scan) {
            case -1 -> label("full");
            case -2 -> label("buffered");
            case -3 -> label("manual");
            case -4 -> label("insert");
            case 0 -> label("scanning");
            default -> label("found", scan);
        };
        g.drawString(font, status, 10, 65, scan == -4 ? WARN : ACCENT, false);
        var page = menu.page();
        g.drawString(font, label("devices", page.total()), 10, 84, DIM, false);
        right(g, label("charge"), 84, DIM);
        for (int i = 0; i < page.links().size(); i++) {
            var link = page.links().get(i);
            int y = ROW_Y + i * ROW_H;
            boolean hovered = over(mx, my, 224, y + 2, 16);
            g.fill(10, y, W - 10, y + 20, PANEL);
            g.drawString(font, font.plainSubstrByWidth(deviceName(link.pos()), 132), 14, y + 1, TEXT, false);
            g.drawString(font, link.pos().toShortString(), 14, y + 11, DIM, false);
            if (link.energy() >= 0) {
                bar(g, 154, y + 12, 62, link.energy(), link.max());
                int percent = (int) (100L * link.energy() / Math.max(1, link.max()));
                g.drawString(font, percent + "%", 154, y + 2, ACCENT, false);
            } else {
                g.drawString(font, label("offline"), 154, y + 6, WARN, false);
            }
            button(g, 224, y + 2, 16, Component.literal("×"), hovered, true);
        }
        if (page.total() == 0) {
            g.drawCenteredString(font, label("empty"), W / 2, 122, TEXT);
            g.drawCenteredString(font, label("how"), W / 2, 138, DIM);
            return;
        }
        button(g, 10, FOOTER, 94, label(confirmTicks > 0 ? "confirm" : "clear"),
                over(mx, my, 10, FOOTER, 94), confirmTicks > 0);
        if (page.page() > 0) {
            button(g, 151, FOOTER, 20, Component.literal("<"), over(mx, my, 151, FOOTER, 20), false);
        }
        g.drawCenteredString(font, (page.page() + 1) + "/" + (page.lastPage() + 1), 196, FOOTER + 4, TEXT);
        if (page.page() < page.lastPage()) {
            button(g, 222, FOOTER, 20, Component.literal(">"), over(mx, my, 222, FOOTER, 20), false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        for (int i = 0; i < menu.page().links().size(); i++) {
            var link = menu.page().links().get(i);
            if (link.energy() >= 0 && isHovering(151, ROW_Y + i * ROW_H, 70, 20, mx, my)) {
                g.renderTooltip(font, Component.literal(link.energy() + " / " + link.max() + " FE"), mx, my);
            }
        }
    }

    private void turnPage(int delta) {
        int next = menu.page().page() + delta;
        if (next >= 0 && next <= menu.page().lastPage()) {
            confirmTicks = 0;
            PacketDistributor.sendToServer(new ModNetwork.RequestLinksPayload(menu.containerId, next));
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0 && isHovering(10, ROW_Y, W - 20, ROW_H * ClientPlantLinks.ROWS, x, y)) {
            turnPage(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || menu.page().total() == 0) {
            return super.mouseClicked(x, y, button);
        }
        double mx = x - leftPos, my = y - topPos;
        if (over(mx, my, 10, FOOTER, 94)) {
            if (confirmTicks > 0) {
                PacketDistributor.sendToServer(new ModNetwork.ClearLinksPayload(menu.containerId));
                confirmTicks = 0;
            } else {
                confirmTicks = 60;
            }
            return true;
        }
        confirmTicks = 0;
        if (over(mx, my, 151, FOOTER, 20) || over(mx, my, 222, FOOTER, 20)) {
            turnPage(mx < 200 ? -1 : 1);
            return true;
        }
        for (int i = 0; i < menu.page().links().size(); i++) {
            if (over(mx, my, 224, ROW_Y + i * ROW_H + 2, 16)) {
                PacketDistributor.sendToServer(new ModNetwork.RemoveLinkPayload(menu.containerId,
                        menu.page().links().get(i).pos()));
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
}
