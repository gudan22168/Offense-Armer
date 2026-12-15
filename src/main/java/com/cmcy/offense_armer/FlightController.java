package com.cmcy.offense_armer;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * 飞行控制：Lv4+ 飞行权限、Lv5 爆冲（破块/下钻/马赫环）、关闭时收回飞行。
 */
public final class FlightController {
    private FlightController() {
    }

    private static final AttributeModifier FLIGHT = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "nitrogen_flight"),
            1.0, AttributeModifier.Operation.ADD_VALUE);

    /** 只维护自己的临时属性，不改写创造模式或其他模组的飞行授权。 */
    static void reconcile(ServerPlayer player, NitrogenAbility ability) {
        if (!ability.isActive() || ability.getLevel() < 4 || player.isSpectator()) {
            cleanupFlight(player, ability);
            return;
        }
        var flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null && !flight.hasModifier(FLIGHT.id())) {
            flight.addTransientModifier(FLIGHT);
        }
        if (!player.getAbilities().flying) {
            ability.updateFlightPosition(null);
            restoreSpeed(player, ability);
        } else {
            float speed = (float) (ability.isBursting() ? Config.burstFlightSpeed : Config.baseFlightSpeed);
            var abilities = player.getAbilities();
            if (abilities.getFlyingSpeed() != ability.appliedSpeed) {
                ability.originalSpeed = abilities.getFlyingSpeed();
            }
            ability.appliedSpeed = speed;
            if (abilities.getFlyingSpeed() != speed) {
                abilities.setFlyingSpeed(speed);
                player.onUpdateAbilities();
            }
        }
    }

    public static void handleFlight(ServerPlayer player, NitrogenAbility ability) {
        reconcile(player, ability);
        if (!ability.isActive() || ability.getLevel() < 4 || player.isSpectator()
                || !player.getAbilities().flying) {
            return;
        }
        var movement = ability.updateFlightPosition(player.position());
        if (!player.isPassenger() && !player.isCreative() && ability.progress().travel(movement.length())) {
            AbilityTraining.award(player, ability, DevelopmentProgress.Skill.FLIGHT, null);
        }
        // 按键只是加速请求。实际位移通过阈值后才能破块、冲撞或进入滑翔姿态。
        boolean dive = player.isShiftKeyDown();
        boolean moving = ability.isBursting() && !player.isPassenger()
                && (dive ? movement.y <= -0.08 : movement.lengthSqr() >= 0.08 * 0.08);
        ability.setGliding(moving && !dive && movement.dot(Vec3.directionFromRotation(0, player.getYRot())) >= 0.08);
        if (!moving) return;
        if (dive) {
            digDownward(player);
        } else {
            breakBlocksInPath(player);
        }
        AbilityEffects.spawnMachRing(player, dive ? new Vec3(0, -1, 0) : movement);
    }

    /** 爆冲下潜（R + Shift）：破坏脚下 3×3 柱钻下去。 */
    public static void digDownward(ServerPlayer player) {
        BlockPos center = player.blockPosition();
        int r = Config.burstBreakRadius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy >= -4; dy--) {
                for (int dz = -r; dz <= r; dz++) {
                    tryBreak(player, center.offset(dx, dy, dz));
                }
            }
        }
        if (player.tickCount % 10 == 0) {
            damageNearby(player, Config.burstBreakRadius + 0.5, (float) Config.impactDamage);
        }
    }

    private static void restoreSpeed(ServerPlayer player, NitrogenAbility ability) {
        var abilities = player.getAbilities();
        if (abilities.getFlyingSpeed() == ability.appliedSpeed && ability.originalSpeed != ability.appliedSpeed) {
            abilities.setFlyingSpeed(ability.originalSpeed);
            player.onUpdateAbilities();
        }
        ability.appliedSpeed = Float.NaN;
    }

    public static void cleanupFlight(ServerPlayer player, NitrogenAbility ability) {
        ability.updateFlightPosition(null);
        var flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null && flight.removeModifier(FLIGHT.id()) && !player.mayFly() && player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        restoreSpeed(player, ability);
    }

    /** Lv5 爆冲：冲毁沿途方块。 */
    public static void breakBlocksInPath(ServerPlayer player) {
        BlockPos center = player.blockPosition();
        int r = Config.burstBreakRadius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    tryBreak(player, center.offset(dx, dy, dz));
                }
            }
        }
        if (player.tickCount % 10 == 0) {
            damageNearby(player, Config.burstBreakRadius + 0.5, (float) Config.impactDamage);
        }
    }

    private static void tryBreak(ServerPlayer player, BlockPos bp) {
        if (!Config.BURST_BREAK_BLOCKS.get() || !player.level().hasChunkAt(bp)) {
            return;
        }
        BlockState state = player.level().getBlockState(bp);
        // 爆冲不拆容器、机器或其他方块实体，也不命中纯流体。
        if (state.isAir() || state.hasBlockEntity() || state.getBlock() instanceof LiquidBlock) {
            return;
        }
        if (state.getDestroySpeed(player.level(), bp) < 0f || !TerrainAccess.mayChange(player, bp, state)) {
            return;
        }
        player.level().destroyBlock(bp, Config.burstDropItems, player);
    }

    /** 对附近实体造成冲撞伤害（爆冲/下砸命中）。 */
    public static void damageNearby(ServerPlayer player, double radius, float damage) {
        AABB area = player.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && !(e instanceof Player));
        for (LivingEntity target : targets) {
            target.hurt(player.damageSources().playerAttack(player), damage);
        }
    }
}
