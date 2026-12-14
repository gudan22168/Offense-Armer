package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * 地热实验电站方块实体：插入送热棒后向下抽取熔岩发电，按连接列表定向供电。
 */
public class GeothermalPlantBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_ENERGY = 100_000;

    @Nullable
    private UUID owner;
    private int energy = 0;
    private int lavaMined = 0;
    private int lastScanFound = 0;
    /** 剩余燃料（tick）。每格熔岩注入 geoBurnTicks。 */
    private int lavaFuel = 0;
    private int generationRemainder;
    private int pendingEnergy;
    private int lastOutput;
    private final LavaScanner scanner = new LavaScanner();
    private final WirelessEnergy network = new WirelessEnergy();
    private final SimpleContainer inventory = new SimpleContainer(1);
    /** 已连接的用电设备坐标。 */
    private final List<BlockPos> links = new ArrayList<>();

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int extracted = Math.min(energy, Math.max(0, maxExtract));
            if (extracted > 0 && !simulate) {
                energy -= extracted;
                setChanged();
            }
            return extracted;
        }

        @Override
        public int getEnergyStored() {
            return energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX_ENERGY;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int getCount() {
            return 7;
        }

        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy;
                case 1 -> links.size();
                case 2 -> lavaMined;
                case 3 -> {
                    ItemStack rod = inventory.getItem(0);
                    yield rod.isEmpty() ? -1 : rod.getMaxDamage() - rod.getDamageValue();
                }
                case 4 -> lastScanFound;
                case 5 -> lavaFuel;
                case 6 -> lastOutput;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }
    };

    public GeothermalPlantBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GEOTHERMAL_PLANT_BE.get(), pos, state);
    }

    void setOwner(Player player) {
        owner = player.getUUID();
        setChanged();
    }

    // 旧存档没有放置者记录，保留原有的共享使用方式。
    boolean canManage(Player player) {
        return level != null && player.level() == level && !isRemoved()
                && !player.isSpectator() && player.mayBuild() && level.mayInteract(player, worldPosition)
                && (owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2));
    }

    public IEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.offense_armer.geothermal_plant");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return canManage(player) ? new GeothermalPlantMenu(containerId, playerInventory, this) : null;
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public ContainerData getData() {
        return data;
    }

    public List<BlockPos> getLinks() {
        return links;
    }

    public boolean addLink(BlockPos pos) {
        if (worldPosition.equals(pos) || links.contains(pos)) {
            return false;
        }
        links.add(pos.immutable());
        setChanged();
        return true;
    }

    public boolean removeLink(BlockPos pos) {
        boolean removed = links.remove(pos);
        if (removed) {
            network.forget(pos);
            setChanged();
        }
        return removed;
    }

    public void clearLinks() {
        if (!links.isEmpty()) {
            links.clear();
            network.clear();
            setChanged();
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GeothermalPlantBlockEntity be) {
        if (level.isClientSide()) {
            return;
        }
        boolean hasRod = !be.inventory.getItem(0).isEmpty();
        if (be.getBlockState().getValue(GeothermalPlantBlock.HAS_ROD) != hasRod) {
            GeothermalPlantBlock.setRodState(level, pos, hasRod);
        }
        if (level instanceof ServerLevel server) {
            be.generate();
            be.scanAndExtract(server, pos);
            be.deliver(server);
        }
    }

    /** 保存除法余数。储能槽装不下的一次产出留到下次入库，不重复燃烧。 */
    void generate() {
        if (energy >= MAX_ENERGY || (pendingEnergy == 0 && lavaFuel <= 0)) {
            return;
        }
        if (pendingEnergy == 0) {
            int total = generationRemainder + Config.geoEnergyPerLava;
            pendingEnergy = total / Config.geoBurnTicks;
            generationRemainder = total % Config.geoBurnTicks;
            lavaFuel--;
        }
        int accepted = Math.min(MAX_ENERGY - energy, pendingEnergy);
        pendingEnergy -= accepted;
        energy += accepted;
        setChanged();
    }

    void deliver(ServerLevel server) {
        lastOutput = network.distribute(server, worldPosition, links, Math.min(energy, Config.geoPushPerTick));
        if (lastOutput > 0) {
            energy -= lastOutput;
            setChanged();
        }
    }

    private boolean needsFuel() {
        return lavaFuel < Math.max(1, Config.geoFuelThreshold) && pendingEnergy == 0 && energy < MAX_ENERGY;
    }

    boolean addLavaBucket() {
        if (!needsFuel()) {
            return false;
        }
        lavaFuel += Config.geoBurnTicks;
        setChanged();
        return true;
    }

    boolean canExtractLava() {
        return !isRemoved() && needsFuel() && inventory.getItem(0).getItem() instanceof HeatRodItem
                && Config.GEO_EXTRACT_LAVA.get();
    }

    void scanAndExtract(ServerLevel level, BlockPos pos) {
        if (energy >= MAX_ENERGY || pendingEnergy > 0) {
            lastScanFound = -1;
        } else if (!needsFuel()) {
            lastScanFound = -2;
        } else if (!Config.GEO_EXTRACT_LAVA.get()) {
            lastScanFound = -3;
        } else if (inventory.isEmpty()) {
            lastScanFound = -4;
        } else {
            lastScanFound = scanner.scan(level, pos, this);
        }
    }

    void creditLava(ServerLevel level) {
        lavaFuel += Config.geoBurnTicks;
        lavaMined++;
        damageRod(level);
        setChanged();
    }

    /** 消耗送热棒耐久；耐久附魔按原版概率（1/(等级+1) 概率消耗）。 */
    private void damageRod(Level level) {
        ItemStack rod = this.inventory.getItem(0);
        if (rod.isEmpty()) {
            return;
        }
        int unbreaking = EnchantmentHelper.getItemEnchantmentLevel(
                level.registryAccess().holderOrThrow(Enchantments.UNBREAKING), rod);
        if (unbreaking > 0 && level.random.nextInt(unbreaking + 1) > 0) {
            return;
        }
        rod.setDamageValue(rod.getDamageValue() + 1);
        if (rod.getDamageValue() >= rod.getMaxDamage()) {
            this.inventory.setItem(0, ItemStack.EMPTY);
        }
    }

    public boolean tryInsertRod(ItemStack stack) {
        if (!this.inventory.getItem(0).isEmpty() || !(stack.getItem() instanceof HeatRodItem)) {
            return false;
        }
        this.inventory.setItem(0, stack.copyWithCount(1));
        stack.shrink(1);
        this.setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putInt("Energy", energy);
        tag.putInt("LavaMined", lavaMined);
        tag.putInt("LavaFuel", lavaFuel);
        tag.putInt("BurnRemainder", generationRemainder);
        tag.putInt("PendingFE", pendingEnergy);
        tag.putLongArray("Links", links.stream().mapToLong(BlockPos::asLong).toArray());
        ContainerHelper.saveAllItems(tag, inventory.getItems(), provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        energy = Math.clamp(tag.getInt("Energy"), 0, MAX_ENERGY);
        lavaMined = Math.max(0, tag.getInt("LavaMined"));
        lavaFuel = Math.clamp(tag.getInt("LavaFuel"), 0, Integer.MAX_VALUE - 24000);
        generationRemainder = Math.clamp(tag.getInt("BurnRemainder"), 0, 23999);
        pendingEnergy = Math.clamp(tag.getInt("PendingFE"), 0, 1024000);
        network.clear();
        links.clear();
        for (long l : tag.getLongArray("Links")) {
            links.add(BlockPos.of(l));
        }
        ContainerHelper.loadAllItems(tag, inventory.getItems(), provider);
    }
}
