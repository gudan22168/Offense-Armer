package com.cmcy.offense_armer;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * 能力特效：马赫环、氮气尾迹、低温领域。
 */
public final class AbilityEffects {
    private AbilityEffects() {
    }

    /** 数量为零的原版粒子包会把速度向量原样传给工厂，这里用它传递环面法线。 */
    public static void spawnMachRing(ServerPlayer player, Vec3 movement) {
        if (player.isInvisible() || player.tickCount % 3 != 0 || movement.lengthSqr() < 0.02) {
            return;
        }
        Vec3 dir = movement.normalize();
        Vec3 pos = player.getBoundingBox().getCenter().subtract(dir.scale(0.65));
        player.serverLevel().sendParticles(ModParticles.MACH_RING.get(),
                pos.x, pos.y, pos.z, 0, dir.x, dir.y, dir.z, 1.0);
    }

    /** 根据服务器收到的实际位移确定气流方向，垂直飞行时改用身体朝向分开两道尾迹。 */
    public static void spawnTrail(ServerPlayer player, Vec3 movement) {
        if (player.tickCount % 2 != 0 || movement.lengthSqr() < 0.02 || player.isInvisible()) {
            return;
        }
        Vec3 dir = movement.normalize();
        Vec3 pos = player.getBoundingBox().getCenter().subtract(dir.scale(0.44));
        if (!player.getAbilities().flying) {
            player.serverLevel().sendParticles(ModParticles.NITRO_GLOW.get(),
                    pos.x, pos.y, pos.z, 1, 0.1, 0.16, 0.1, 0.01);
            return;
        }
        Vec3 side = dir.horizontalDistanceSqr() < 0.001
                ? Vec3.directionFromRotation(0, player.yBodyRot + 90)
                : new Vec3(-dir.z, 0, dir.x).normalize();
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 start = pos.add(side.scale(sign * 0.29));
            Vec3 drift = side.scale(sign * 0.032).subtract(dir.scale(0.072));
            player.serverLevel().sendParticles(ModParticles.NITRO_GLOW.get(),
                    start.x, start.y, start.z, 0, drift.x, drift.y, drift.z, 1.0);
        }
    }

    /** Lv5 低温领域：冻结附近的水、减速并冰冻生物。 */
    public static void applyCryoField(ServerPlayer player) {
        int r = Config.cryoRadius;
        BlockPos center = player.blockPosition();
        Level level = player.level();

        if (Config.CRYO_FREEZE_WATER.get() && player.mayBuild() && !player.isSpectator()) {
            for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
                if (center.distSqr(cursor) > r * r || !level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState state = level.getBlockState(cursor);
                // 含水楼梯、箱子等也返回水源流体，只允许替换水方块本身。
                if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()) {
                    continue;
                }
                BlockPos pos = cursor.immutable();
                BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
                if (!TerrainAccess.mayChange(player, pos, state)) {
                    continue;
                }
                var event = NeoForge.EVENT_BUS.post(new BlockEvent.FluidPlaceBlockEvent(level, pos, pos, ice));
                if (!event.isCanceled() && event.getNewState() == ice && level.getBlockState(pos) == state) {
                    level.setBlock(pos, ice, 3);
                }
            }
        }

        AABB area = player.getBoundingBox().inflate(r);
        List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> !(e instanceof Player) && e.isAlive() && player.distanceToSqr(e) <= r * r
                        && (!Config.cryoHostileOnly || e instanceof Enemy));
        for (LivingEntity mob : mobs) {
            // 短时间重复施加同一效果，多人领域重叠时只刷新时长。
            var previous = mob.getEffect(FreezingEffect.FREEZING);
            if (previous != null && previous.getAmplifier() > FreezingEffect.FIELD && previous.getDuration() >= 15) {
                continue;
            }
            if (previous == null && mob.canFreeze() && !mob.isOnFire()) {
                player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY(0.45), mob.getZ(),
                        10, 0.26, 0.32, 0.26, 0.04);
            }
            mob.addEffect(new MobEffectInstance(FreezingEffect.FREEZING, 15, FreezingEffect.FIELD), player);
        }
    }

    /** 脱甲时喷出氮气粒子。 */
    public static void stripArmorBurst(ServerPlayer player) {
        Vec3 pos = player.position();
        player.serverLevel().sendParticles(ModParticles.NITRO_GLOW.get(),
                pos.x, pos.y + 1.0, pos.z, 40, 0.4, 0.6, 0.4, 0.02);
    }
}
