package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 制氮机方块实体：空气压缩、分子筛分离、液氮装瓶，站在附近自动回氮。
 */
public class NitrogenGeneratorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_ENERGY = 10000;
    public static final int MAX_AIR = 10000;
    public static final int MAX_NITROGEN = 10000;
    /** 每轮产氮消耗的能量。 */
    public static final int ENERGY_PER_CYCLE = 10;

    static final int COMPRESSION_FE = 40;
    static final int AIR_PER_COMPRESSION = 500;
    static final int AIR_PER_CYCLE = 100;
    static final int OUTPUT_PER_CYCLE = 50;
    static final int UNITS_PER_POINT = 20;
    static final int BOTTLE_COST = (int) (LiquidNitrogenBottle.FILL_AMOUNT * UNITS_PER_POINT);

    enum Status {
        MISSING_SIEVE, FULL, BLOCKED, NO_POWER, COMPRESSING, SEPARATING, RUNNING
    }

    private Status status = Status.MISSING_SIEVE;
    private boolean compressorOn = true;
    private int energy = 0;
    private int air = 0;
    private int nitrogen = 0;

    private final SimpleContainer inventory = new SimpleContainer(1);

    /** 能量输入能力（发电机 / 无线供电 / 其他模组电缆都可通过它充电）。 */
    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int accepted = Math.min(MAX_ENERGY - energy, Math.max(0, toReceive));
            if (accepted > 0 && !simulate) {
                energy += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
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
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int getCount() {
            return 4;
        }

        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy;
                case 1 -> air;
                case 2 -> nitrogen;
                case 3 -> status.ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy = value;
                case 1 -> air = value;
                case 2 -> nitrogen = value;
                default -> {
                }
            }
        }
    };

    public NitrogenGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.NITROGEN_GENERATOR_BE.get(), pos, state);
        inventory.addListener(ignored -> setChanged());
    }

    public int getEnergy() {
        return energy;
    }

    public int getAir() {
        return air;
    }

    public int getNitrogen() {
        return nitrogen;
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public ContainerData getData() {
        return data;
    }

    public IEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.offense_armer.nitrogen_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new NitrogenGeneratorMenu(containerId, playerInventory, this);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, NitrogenGeneratorBlockEntity be) {
        if (level.isClientSide()) {
            return;
        }
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), 10) != 0) {
            return;
        }
        be.process(level.isEmptyBlock(pos.above()));
        if (be.nitrogen <= 0) {
            return;
        }
        AABB area = new AABB(pos).inflate(2.0);
        List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, area);
        for (ServerPlayer player : players) {
            NitrogenAbility ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
            if (!player.isSpectator() && player.isAlive() && be.refill(ability)) {
                be.setChanged();
                ModNetwork.syncChanges(player, ability);
            }
        }
    }

    /** 每半秒结算一次。空气低于 20% 时启动压缩机，储气充足时只做分离。 */
    void process(boolean intakeOpen) {
        ItemStack sieve = inventory.getItem(0);
        if (!(sieve.getItem() instanceof CarbonSieveItem) || sieve.getDamageValue() >= sieve.getMaxDamage()) {
            status = Status.MISSING_SIEVE;
            return;
        }
        if (MAX_NITROGEN - nitrogen < OUTPUT_PER_CYCLE) {
            status = Status.FULL;
            return;
        }
        if (air <= MAX_AIR / 5) {
            compressorOn = true;
        }
        if (air + AIR_PER_COMPRESSION > MAX_AIR) {
            compressorOn = false;
        }
        boolean compressed = compressorOn && intakeOpen && energy >= COMPRESSION_FE
                && (air < AIR_PER_CYCLE || energy >= COMPRESSION_FE + ENERGY_PER_CYCLE);
        if (compressed) {
            energy -= COMPRESSION_FE;
            air += AIR_PER_COMPRESSION;
            if (air + AIR_PER_COMPRESSION > MAX_AIR) {
                compressorOn = false;
            }
            setChanged();
        }
        if (air < AIR_PER_CYCLE) {
            status = intakeOpen ? Status.NO_POWER : Status.BLOCKED;
            return;
        }
        if (energy < ENERGY_PER_CYCLE) {
            status = compressed ? Status.COMPRESSING : Status.NO_POWER;
            return;
        }
        air -= AIR_PER_CYCLE;
        energy -= ENERGY_PER_CYCLE;
        nitrogen += OUTPUT_PER_CYCLE;
        sieve.setDamageValue(sieve.getDamageValue() + 1);
        if (sieve.getDamageValue() >= sieve.getMaxDamage()) {
            inventory.setItem(0, ItemStack.EMPTY);
        }
        status = compressed ? Status.RUNNING : Status.SEPARATING;
        setChanged();
    }

    boolean fillBottle() {
        if (nitrogen < BOTTLE_COST) {
            return false;
        }
        nitrogen -= BOTTLE_COST;
        setChanged();
        return true;
    }

    boolean refill(NitrogenAbility ability) {
        int units = ability.refillBudget(UNITS_PER_POINT, Math.min(5 * UNITS_PER_POINT, nitrogen));
        if (units <= 0) {
            return false;
        }
        nitrogen -= units;
        ability.addNitrogen((float) units / UNITS_PER_POINT);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Energy", energy);
        tag.putInt("Air", air);
        tag.putBoolean("CompressorOn", compressorOn);
        tag.putInt("Nitrogen", nitrogen);
        ContainerHelper.saveAllItems(tag, inventory.getItems(), provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        energy = Math.clamp(tag.getInt("Energy"), 0, MAX_ENERGY);
        air = Math.clamp(tag.getInt("Air"), 0, MAX_AIR);
        compressorOn = tag.contains("CompressorOn") ? tag.getBoolean("CompressorOn") : air <= MAX_AIR / 5;
        nitrogen = Math.clamp(tag.getInt("Nitrogen"), 0, MAX_NITROGEN);
        ContainerHelper.loadAllItems(tag, inventory.getItems(), provider);
    }
}
