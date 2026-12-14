package com.cmcy.offense_armer;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 让原版负责霜冻减速、抖动、冻伤和解冻，不伪造碰撞或细雪环境。 */
public final class FreezingEffect extends MobEffect {
    static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, Offense_armer.MODID);
    static final DeferredHolder<MobEffect, FreezingEffect> FREEZING =
            EFFECTS.register("freezing", FreezingEffect::new);

    private FreezingEffect() {
        super(MobEffectCategory.HARMFUL, 0xB2EEFF, ParticleTypes.SNOWFLAKE);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    // 26.4 的额外免疫仅作用于这个效果，保留 1.21.1 细雪本身的行为。
    private static boolean resistsCold(LivingEntity entity) {
        var type = entity.getType();
        return type == EntityType.ZOMBIE || type == EntityType.HUSK || type == EntityType.DROWNED;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide() && !entity.wasInPowderSnow && !entity.isOnFire()
                && entity.canFreeze() && !resistsCold(entity) && entity.isAlive()) {
            // 1.21.1 在药效更新后的 aiStep 中会自然回暖 2 tick，抵消后每 tick 净增加 1。
            int next = Math.min(entity.getTicksRequiredToFreeze(), entity.getTicksFrozen() + 1);
            entity.setTicksFrozen(next + 2);
        }
        return true;
    }
}
