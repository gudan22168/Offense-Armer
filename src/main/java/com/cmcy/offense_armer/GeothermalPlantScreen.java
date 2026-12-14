package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class GeothermalPlantScreen extends AbstractContainerScreen<GeothermalPlantMenu> {
    private static final int W = 252;
    private static final int ROW_Y = 96;
    private static final int ROW_H = 22;
    private static final int FOOTER = ROW_Y + ROW_H * ClientPlantLinks.ROWS + 3;
    private static final int H = FOOTER + 25;
    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "textures/gui/geothermal.png");
    private static final int TEXT = 0xFF422B20;
    private static final int DIM = 0xFF755438;
    private static final int WARN = 0xFFA33118;
    private static final int PAPER = 0xFFFFEAC2;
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
        g.blit(PANEL, leftPos, topPos, 0, 0, W, H, W, H);
    }

    private void right(GuiGraphics g, Component text, int edge, int y, int color) {
        g.drawString(font, text, edge - font.width(text), y, color, false);
    }

    private static boolean over(double mx, double my, int x, int y, int width) {
        return mx >= x && mx < x + width && my >= y && my < y + 16;
    }

    private void button(GuiGraphics g, int x, int y, int width, Component text, boolean hover, boolean destructive) {
        g.fill(x, y, x + width, y + 16, 0xFF583423);
        g.fill(x + 1, y + 1, x + width - 1, y + 14, destructive ? 0xFFFFAB86 : 0xFFFFE0A1);
        g.fill(x + 2, y + 2, x + width - 1, y + 14, destructive
                ? (hover ? 0xFFDC492F : 0xFFA53720) : (hover ? 0xFFFFE6AB : 0xFFE7B26B));
        IndustrialUi.center(g, font, text, x + width / 2, y + 4, destructive ? 0xFFFFFFFF : TEXT);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        IndustrialUi.label(g, font, title, 18, 9, 150, PAPER);
        right(g, Component.literal(menu.getOutput() + " FE/t"), 234, 9, 0xFFFFCC69);
        int energy = menu.getEnergy();
        int max = GeothermalPlantBlockEntity.MAX_ENERGY;
        IndustrialUi.dial(g, 37, 50, (float) energy / max);
        IndustrialUi.center(g, font, Component.literal((100L * energy / max) + "%"), 37, 59, TEXT);
        g.drawString(font, energy + " / " + max + " FE", 75, 29, TEXT, false);
        IndustrialUi.label(g, font, label("fuel", (menu.getLavaFuel() + 19) / 20), 75, 41, 162, WARN);
        int rod = menu.getRodDurability();
        var mined = label("mined", menu.getLavaMined());
        IndustrialUi.label(g, font, rod < 0 ? label("no_rod") : label("rod", rod),
                75, 53, Math.max(50, 160 - font.width(mined)), rod < 0 ? DIM : TEXT);
        right(g, mined, 239, 53, DIM);
        int scan = menu.getLastScanFound();
        Component status = switch (scan) {
            case -1 -> label("full");
            case -2 -> label("buffered");
            case -3 -> label("manual");
            case -4 -> label("insert");
            case 0 -> label("scanning");
            default -> label("found", scan);
        };
        IndustrialUi.label(g, font, status, 75, 66, 165, scan == -4 ? WARN : TEXT);
        var page = menu.page();
        g.drawString(font, label("devices", page.total()), 12, 83, PAPER, false);
        right(g, label("charge"), 216, 83, PAPER);
        for (int i = 0; i < page.links().size(); i++) {
            var link = page.links().get(i);
            int y = ROW_Y + i * ROW_H;
            boolean hovered = over(mx, my, 224, y + 2, 16);
            if (over(mx, my, 10, y, W - 20)) g.fill(10, y, W - 10, y + 20, 0x4DFFBF53);
            g.drawString(font, font.plainSubstrByWidth(deviceName(link.pos()), 132), 14, y + 1, TEXT, false);
            g.drawString(font, link.pos().toShortString(), 14, y + 11, DIM, false);
            if (link.energy() >= 0) {
                int fill = (int) Math.clamp(62L * link.energy() / Math.max(1, link.max()), 0L, 62L);
                g.fill(154, y + 12, 216, y + 17, 0xFF9C7B56);
                g.fill(154, y + 12, 154 + fill, y + 17, 0xFF56783C);
                g.fill(154, y + 12, 154 + fill, y + 13, 0xFFA4B959);
                int percent = (int) (100L * link.energy() / Math.max(1, link.max()));
                g.drawString(font, percent + "%", 154, y + 2, TEXT, false);
            } else {
                g.drawString(font, label("offline"), 154, y + 6, WARN, false);
            }
            button(g, 224, y + 2, 16, Component.literal("×"), hovered, true);
        }
        if (page.total() == 0) {
            g.fill(8, 95, W - 8, 182, 0xFFFAE9C4);
            IndustrialUi.center(g, font, label("empty"), W / 2, 122, TEXT);
            IndustrialUi.center(g, font, label("how"), W / 2, 138, DIM);
            return;
        }
        button(g, 10, FOOTER, 94, label(confirmTicks > 0 ? "confirm" : "clear"),
                over(mx, my, 10, FOOTER, 94), confirmTicks > 0);
        if (page.page() > 0) {
            button(g, 151, FOOTER, 20, Component.literal("<"), over(mx, my, 151, FOOTER, 20), false);
        }
        IndustrialUi.center(g, font, Component.literal((page.page() + 1) + "/" + (page.lastPage() + 1)), 196, FOOTER + 4, TEXT);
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
