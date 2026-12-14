package com.cmcy.offense_armer;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

    static final int FIELD = 1;
    static final int SPLASH = 2;
    private static final ResourceLocation CHILL = ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "chill");
    private static final AttributeModifier FIELD_SLOW = slow(0.45);
    private static final AttributeModifier SPLASH_SLOW = slow(0.65);

    private static AttributeModifier slow(double amount) {
        return new AttributeModifier(CHILL, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private FreezingEffect() {
        super(MobEffectCategory.HARMFUL, 0xB2EEFF, ParticleTypes.SNOWFLAKE);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    // I 级保留原有兼容规则。强化冰冻可以影响僵尸系，仍尊重原版免冻、皮革和火焰。
    private static boolean susceptible(LivingEntity entity, int amplifier) {
        if (!entity.isAlive() || entity.isOnFire() || !entity.canFreeze()) {
            return false;
        }
        var type = entity.getType();
        return amplifier >= FIELD || (type != EntityType.ZOMBIE && type != EntityType.HUSK && type != EntityType.DROWNED);
    }

    // 单独的临时修饰符随防护变化，绝不移除原版细雪、缓慢药水或其他模组的修饰符。
    private static void updateSlow(LivingEntity entity, int amplifier, boolean exposed) {
        var speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        AttributeModifier desired = !exposed || amplifier < FIELD ? null
                : amplifier >= SPLASH ? SPLASH_SLOW : FIELD_SLOW;
        var previous = speed.getModifier(CHILL);
        if (previous == desired) return;
        if (previous != null) speed.removeModifier(CHILL);
        if (desired != null) speed.addTransientModifier(desired);
    }

    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide()) {
            var current = entity.getEffect(FREEZING);
            if (current != null) {
                int active = current.getAmplifier();
                updateSlow(entity, active, susceptible(entity, active));
            }
        }
    }

    @Override
    public void removeAttributeModifiers(AttributeMap attributes) {
        super.removeAttributeModifiers(attributes);
        var speed = attributes.getInstance(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(CHILL);
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide()) return true;
        boolean exposed = susceptible(entity, amplifier);
        updateSlow(entity, amplifier, exposed);
        if (exposed && !entity.wasInPowderSnow && !entity.isInPowderSnow) {
            // 1.21.1 的 aiStep 随后会回暖 2 tick。细雪内只使用原版计时。
            int rate = amplifier >= SPLASH ? 8 : amplifier >= FIELD ? 4 : 1;
            int next = Math.min(entity.getTicksRequiredToFreeze(), entity.getTicksFrozen() + rate);
            entity.setTicksFrozen(next + 2);
        }
        return true;
    }
}
