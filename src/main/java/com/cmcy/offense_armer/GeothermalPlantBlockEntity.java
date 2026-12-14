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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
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
    /** 扫描范围内的所有列偏移，按顺序循环扫描，保证深层也能覆盖到。 */
    private final List<int[]> columnOffsets = new ArrayList<>();
    private int offsetsRadius = -1;
    private int scanCursor = 0;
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
            return 6;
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
        if (links.contains(pos)) {
            return false;
        }
        links.add(pos.immutable());
        setChanged();
        return true;
    }

    public boolean removeLink(BlockPos pos) {
        boolean removed = links.remove(pos);
        if (removed) {
            setChanged();
        }
        return removed;
    }

    public void clearLinks() {
        if (!links.isEmpty()) {
            links.clear();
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
        // 燃烧燃料发电：储能满时暂停，避免浪费燃料
        if (be.lavaFuel > 0 && be.energy < MAX_ENERGY) {
            int perTick = Math.max(1, Config.geoEnergyPerLava / Math.max(1, Config.geoBurnTicks));
            be.lavaFuel--;
            be.energy = Math.min(MAX_ENERGY, be.energy + perTick);
            be.setChanged();
        }
        // 燃料不足时才去抽新的熔岩，避免把岩浆抽空
        if (hasRod && Config.GEO_EXTRACT_LAVA.get() && level instanceof ServerLevel server
                && Math.floorMod(level.getGameTime() + pos.hashCode(), 20) == 0) {
            be.scanAndExtract(server, pos);
        }
        // 按连接列表定向供电
        if (be.energy > 0 && !be.links.isEmpty()) {
            int perLink = Math.max(1, Config.geoPushPerTick / be.links.size());
            boolean dirty = false;
            for (BlockPos target : be.links) {
                if (be.energy <= 0) {
                    break;
                }
                if (!level.hasChunkAt(target)) {
                    continue;
                }
                int accepted = EnergyHelper.push(level, target, Math.min(be.energy, perLink));
                if (accepted > 0) {
                    be.energy -= accepted;
                    dirty = true;
                }
            }
            if (dirty) {
                be.setChanged();
            }
        }
    }

    /** 每轮从游标继续，仅扫描已加载区块。 */
    void scanAndExtract(ServerLevel level, BlockPos pos) {
        // 储能已满：停止抽取，避免白白消耗送热棒
        if (this.energy >= MAX_ENERGY) {
            this.lastScanFound = -1;
            return;
        }
        // 燃料充足：暂不抽取
        if (this.lavaFuel >= Config.geoFuelThreshold) {
            this.lastScanFound = -2;
            return;
        }
        int r = Config.geoRadius;
        // 预计算圆形范围内的所有列，之后按游标顺序循环扫描（避免随机采样漏掉深处的岩浆）
        if (columnOffsets.isEmpty() || offsetsRadius != r) {
            columnOffsets.clear();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= r * r) {
                        columnOffsets.add(new int[]{dx, dz});
                    }
                }
            }
            offsetsRadius = r;
            scanCursor = 0;
        }
        int total = columnOffsets.size();
        if (total == 0) {
            this.lastScanFound = 0;
            return;
        }
        int target = Config.geoLavaPerScan;
        int mined = 0;
        int scanned = 0;
        int budget = Math.min(160, total);
        while (mined < target && scanned < budget && !inventory.getItem(0).isEmpty()
                && lavaFuel < Config.geoFuelThreshold) {
            int[] o = columnOffsets.get(scanCursor);
            scanCursor = (scanCursor + 1) % total;
            scanned++;
            BlockPos column = pos.offset(o[0], 0, o[1]);
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) {
                continue;
            }
            for (int y = pos.getY() - 1; y >= level.getMinBuildHeight(); y--) {
                BlockPos p = new BlockPos(column.getX(), y, column.getZ());
                BlockState lava = level.getBlockState(p);
                // 只抽源头岩浆（LEVEL == 0）；流动岩浆不算，避免一小片无限抽
                if (lava.is(Blocks.LAVA) && lava.getValue(LiquidBlock.LEVEL) == 0) {
                    if (!TerrainAccess.mayChange(FakePlayerFactory.getMinecraft(level), p, lava)
                            || !level.setBlock(p, Blocks.AIR.defaultBlockState(), 3)) {
                        break;
                    }
                    this.lavaFuel += Config.geoBurnTicks;
                    mined++;
                    this.lavaMined++;
                    damageRod(level);
                    this.setChanged();
                    break;
                }
            }
        }
        this.lastScanFound = mined;
    }

    /** 消耗送热棒耐久；耐久附魔按原版概率（每级 1/(等级+1) 概率不消耗）。 */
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
        tag.putLongArray("Links", links.stream().mapToLong(BlockPos::asLong).toArray());
        ContainerHelper.saveAllItems(tag, inventory.getItems(), provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        if (tag.contains("Energy")) {
            energy = tag.getInt("Energy");
        }
        lavaMined = tag.getInt("LavaMined");
        lavaFuel = tag.getInt("LavaFuel");
        links.clear();
        for (long l : tag.getLongArray("Links")) {
            links.add(BlockPos.of(l));
        }
        ContainerHelper.loadAllItems(tag, inventory.getItems(), provider);
    }
}
