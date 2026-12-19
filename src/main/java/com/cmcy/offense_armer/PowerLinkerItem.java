package com.cmcy.offense_armer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;

/**
 * 供电连接器：右键电站选中，Shift+右键范围内设备建立连接。
 */
public class PowerLinkerItem extends Item {
    private static final String KEY_PLANT = "Plant";
    private static final String KEY_DIMENSION = "PlantDimension";

    public PowerLinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        // Select or bind before the machine can consume the click to open its UI.
        var state=ctx.getLevel().getBlockState(ctx.getClickedPos());
        return state.is(ModBlocks.GEOTHERMAL_PLANT.get()) || state.is(ModBlocks.POD.get()) || state.is(ModBlocks.DEVELOPER.get())
                ? useOn(ctx) : InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockState state = level.getBlockState(pos);

        // 右键电站：选中
        if (state.is(ModBlocks.GEOTHERMAL_PLANT.get())) {
            if (!level.isClientSide()) {
                BlockPos master = GeothermalPlantBlock.getMasterPos(pos, state);
                if (!(level.getBlockEntity(master) instanceof GeothermalPlantBlockEntity plant)
                        || !plant.canManage(player)) {
                    player.displayClientMessage(Component.translatable("message.offense_armer.plant_denied"), true);
                    return InteractionResult.FAIL;
                }
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                    tag.putLong(KEY_PLANT, master.asLong());
                    tag.putString(KEY_DIMENSION, level.dimension().location().toString());
                });
                player.displayClientMessage(Component.translatable("message.offense_armer.linker_selected",
                        master.getX(), master.getY(), master.getZ()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        // The entire pod is a single endpoint. Other mods retain sneak-to-bind.
        if (player.isShiftKeyDown() || state.is(ModBlocks.POD.get()) || state.is(ModBlocks.DEVELOPER.get())) {
            if (!level.isClientSide()) {
                handleLink(player, stack, pos, level);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    /** 多方块机器（如制氮机）主方块不在点击位置时，解析到真正带方块实体/能量能力的那一格。 */
    private static BlockPos resolveTarget(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.DEVELOPER.get()) && DeveloperHead.below(level,pos)!=null) return pos.below(3);
        if (state.is(ModBlocks.POD.get())) return pos.below(state.getValue(CryoPod.PART));
        if (state.getBlock() instanceof NitrogenGeneratorBlock
                && state.hasProperty(NitrogenGeneratorBlock.PART)
                && state.hasProperty(NitrogenGeneratorBlock.FACING)) {
            return NitrogenGeneratorBlock.master(pos, state);
        }
        return pos;
    }

    private static void handleLink(Player player, ItemStack stack, BlockPos clickedPos, Level level) {
        BlockPos plantPos = getSelectedPlant(stack, level);
        if (plantPos == null) {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_no_plant"), true);
            return;
        }
        BlockPos devicePos = resolveTarget(level, clickedPos);
        double range = Config.geoWirelessRadius;
        if (plantPos.distSqr(devicePos) > range * range) {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_too_far", (int) Math.ceil(Math.sqrt(plantPos.distSqr(devicePos))), Config.geoWirelessRadius), true);
            return;
        }
        if (!level.hasChunkAt(plantPos) || !level.hasChunkAt(devicePos)
                || !(level.getBlockEntity(plantPos) instanceof GeothermalPlantBlockEntity plant)) {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_plant_gone"), true);
            return;
        }
        if (!plant.canManage(player) || !level.mayInteract(player, devicePos)) {
            player.displayClientMessage(Component.translatable("message.offense_armer.plant_denied"), true);
            return;
        }
        IEnergyStorage storage = EnergyHelper.findAny(level, devicePos);
        if (storage == null) {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_not_device"), true);
            return;
        }
        if (plant.addLink(devicePos)) {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_linked",
                    devicePos.getX(), devicePos.getY(), devicePos.getZ()), true);
        } else {
            player.displayClientMessage(Component.translatable("message.offense_armer.linker_already"), true);
        }
    }

    public static BlockPos getSelectedPlant(ItemStack stack, Level level) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag tag = data.copyTag();
        if (level != null && !level.dimension().location().toString().equals(tag.getString(KEY_DIMENSION))) {
            return null;
        }
        return tag.contains(KEY_PLANT) && tag.contains(KEY_DIMENSION) ? BlockPos.of(tag.getLong(KEY_PLANT)) : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BlockPos pos = getSelectedPlant(stack, null);
        if (pos != null) {
            tooltip.add(Component.translatable("tooltip.offense_armer.linker_bound",
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.offense_armer.linker_unbound")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
