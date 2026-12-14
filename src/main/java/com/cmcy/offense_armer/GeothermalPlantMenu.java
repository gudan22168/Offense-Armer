package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * 地热电站管理界面：显示储能、连接数（详细连接列表通过网络包同步）。
 */
public class GeothermalPlantMenu extends AbstractContainerMenu {
    private final GeothermalPlantBlockEntity plant;
    private final BlockPos plantPos;
    private final ContainerData data;
    private final Player viewer;
    private int requestedPage;
    private long nextRefresh;
    private ClientPlantLinks snapshot = ClientPlantLinks.EMPTY;

    // 客户端
    public GeothermalPlantMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, playerInventory, buf.readBlockPos(), new SimpleContainerData(7), null);
    }

    // 服务端
    public GeothermalPlantMenu(int containerId, Inventory playerInventory, GeothermalPlantBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getData(), be);
    }

    private GeothermalPlantMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data,
                                GeothermalPlantBlockEntity plant) {
        super(ModMenus.GEOTHERMAL_PLANT.get(), containerId);
        this.viewer = playerInventory.player;
        this.plant = plant;
        this.plantPos = pos;
        this.data = data;
        this.addDataSlots(data);
    }

    public BlockPos getPlantPos() {
        return plantPos;
    }

    public int getEnergy() {
        return data.get(0);
    }

    public int getOutput() {
        return data.get(6);
    }

    public int getLavaMined() {
        return data.get(2);
    }

    public int getRodDurability() {
        return data.get(3);
    }

    public int getLastScanFound() {
        return data.get(4);
    }

    public int getLavaFuel() {
        return data.get(5);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (plant == null) {
            return player.level().isClientSide();
        }
        return player.distanceToSqr(plantPos.getX() + 0.5, plantPos.getY() + 0.5, plantPos.getZ() + 0.5) < 64.0
                && plant.canManage(player) && player.level().hasChunkAt(plantPos)
                && player.level().getBlockEntity(plantPos) == plant;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && player.containerMenu == this && stillValid(player)
                && player.level().getGameTime() >= nextRefresh) {
            refresh(player);
        }
    }

    ClientPlantLinks page() {
        return snapshot;
    }

    void acceptPage(ClientPlantLinks page) {
        snapshot = page;
    }

    void requestPage(int index) {
        requestedPage = index;
    }

    ClientPlantLinks readPage() {
        List<BlockPos> devices = plant.getLinks();
        int count = devices.size();
        requestedPage = Math.clamp(requestedPage, 0, Math.max(0, count - 1) / ClientPlantLinks.ROWS);
        int start = requestedPage * ClientPlantLinks.ROWS;
        var rows = new ArrayList<ModNetwork.PlantLink>(ClientPlantLinks.ROWS);
        var level = viewer.level();
        for (int i = start; i < Math.min(count, start + ClientPlantLinks.ROWS); i++) {
            BlockPos pos = devices.get(i);
            var storage = level.hasChunkAt(pos)
                    && plantPos.distSqr(pos) <= Config.geoWirelessRadius * Config.geoWirelessRadius
                    ? EnergyHelper.findAny(level, pos) : null;
            rows.add(new ModNetwork.PlantLink(pos, storage == null ? -1 : storage.getEnergyStored(),
                    storage == null ? -1 : storage.getMaxEnergyStored()));
        }
        return new ClientPlantLinks(requestedPage, count, List.copyOf(rows));
    }

    void refresh(ServerPlayer player) {
        nextRefresh = player.level().getGameTime() + 10;
        ClientPlantLinks updated = readPage();
        if (!updated.equals(snapshot)) {
            snapshot = updated;
            PacketDistributor.sendToPlayer(player, new ModNetwork.PlantLinksPayload(containerId, plantPos, updated));
        }
    }

    GeothermalPlantBlockEntity getPlant() {
        return plant;
    }
}
