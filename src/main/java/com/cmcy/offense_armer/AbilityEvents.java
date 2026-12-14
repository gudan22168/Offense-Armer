package com.cmcy.offense_armer;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 能力主循环：氮气收支、耗尽/过载、脱甲、调度飞行与特效、登录/重生同步。
 * 具体逻辑拆分在 {@link FlightController} / {@link CombatHandler} / {@link AbilityEffects}。
 */
@EventBusSubscriber(modid = Offense_armer.MODID)
public class AbilityEvents {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tickAbility(player);
        }
    }

    private static void tickAbility(ServerPlayer player) {
        NitrogenAbility ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
        ability.tickFallGrace();
        if (player.isSpectator() || !player.isAlive()) {
            if (ability.isActive()) {
                ability.setActive(false);
                FlightController.cleanupFlight(player, ability);
                ModNetwork.syncToClient(player, ability);
            }
            return;
        }
        if (ability.getLevel() == 0) {
            return;
        }
        boolean pulse = player.tickCount % 10 == 0;
        ability.settleTick(player.getAbilities().flying);
        if (ability.isActive()) {
            if (deactivateIfEmpty(player, ability)) {
                return;
            }
            if (stripArmor(player)) {
                player.displayClientMessage(Component.translatable("message.offense_armer.armor_blocked"), true);
            }
            if (ability.getLevel() >= 3) {
                AbilityEffects.spawnTrail(player, ability.updateTrailPosition(player.position()));
            }
            if (ability.getLevel() >= 4) {
                FlightController.handleFlight(player, ability);
            }
            if (pulse && ability.getLevel() >= 5) {
                AbilityEffects.applyCryoField(player);
                long surplus = ability.takeSurplusMb();
                if (surplus > 0) {
                    MekanismCompat.reverseCharge(player, surplus);
                }
            }
        } else {
            if (ability.getFallGraceTicks() > 0) {
                player.fallDistance = 0f;
            }
            if (pulse && Config.MEKANISM_AUTO_DRAIN.get() && ability.getNitrogen() < ability.getMaxNitrogen()) {
                int budget = ability.refillBudget(MekanismCompat.MB_PER_NITROGEN, Config.mekanismDrainMb);
                long drained = MekanismCompat.drainNitrogen(player, budget);
                if (drained > 0) {
                    ability.addNitrogen((float) drained / MekanismCompat.MB_PER_NITROGEN);
                }
            }
        }
        ModNetwork.syncChanges(player, ability);
    }

    static boolean deactivateIfEmpty(ServerPlayer player, NitrogenAbility ability) {
        if (!ability.isActive() || ability.getNitrogen() > 0) {
            return false;
        }
        ability.setActive(false);
        ability.setFallGraceTicks(200);
        player.fallDistance = 0f;
        FlightController.cleanupFlight(player, ability);
        player.displayClientMessage(Component.translatable("message.offense_armer.depleted"), true);
        ModNetwork.syncToClient(player, ability);
        return true;
    }

    static boolean toggle(ServerPlayer player, NitrogenAbility ability) {
        if (!ability.isActive()) {
            if (player.isSpectator() || !player.isAlive() || ability.getLevel() < 1) {
                player.displayClientMessage(Component.translatable("message.offense_armer.not_developed"), true);
                return false;
            }
            float threshold = (float) (ability.getMaxNitrogen() * Config.reenableThreshold);
            if (ability.getNitrogen() <= 0 || ability.getNitrogen() < threshold) {
                player.displayClientMessage(Component.translatable("message.offense_armer.overloaded"), true);
                return false;
            }
        }
        ability.setActive(!ability.isActive());
        FlightController.reconcile(player, ability);
        ModNetwork.syncToClient(player, ability);
        return true;
    }

    /** 能力开启时脱下所有护甲。 */
    private static boolean stripArmor(ServerPlayer player) {
        boolean removed = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
                player.setItemSlot(slot, ItemStack.EMPTY);
                removed = true;
            }
        }
        if (removed) {
            AbilityEffects.stripArmorBurst(player);
        }
        return removed;
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        syncIfPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        syncIfPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        syncIfPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
            ability.setBursting(false);
            FlightController.cleanupFlight(player, ability);
        }
    }

    @SubscribeEvent
    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            ModNetwork.syncShell(viewer, target);
        }
    }

    private static void syncIfPlayer(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof ServerPlayer player) {
            var ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
            ability.setBursting(false);
            ability.updateFlightPosition(null);
            ability.updateTrailPosition(null);
            FlightController.reconcile(player, ability);
            ModNetwork.syncToClient(player, ability);
        }
    }
}
