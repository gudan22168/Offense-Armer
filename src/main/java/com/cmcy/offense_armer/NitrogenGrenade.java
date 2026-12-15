package com.cmcy.offense_armer;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NitrogenGrenade extends ThrowableItemProjectile {
    static final int RADIUS = 4;
    static final int DURATION = 80;
    static final int DAMAGE = 4;
    static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Offense_armer.MODID);
    static final DeferredHolder<EntityType<?>, EntityType<NitrogenGrenade>> TYPE =
            TYPES.register("nitrogen_grenade", () -> EntityType.Builder.<NitrogenGrenade>of(
                    NitrogenGrenade::new, MobCategory.MISC).sized(0.25f, 0.25f)
                    .clientTrackingRange(4).updateInterval(2).build(Offense_armer.MODID + ":nitrogen_grenade"));

    private NitrogenGrenade(EntityType<? extends NitrogenGrenade> type, Level level) {
        super(type, level);
    }

    NitrogenGrenade(Level level, LivingEntity owner) {
        super(TYPE.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.NITROGEN_GRENADE.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && !isRemoved()) {
            level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0.01, 0);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        var center = result.getLocation();
        var owner = getOwner();
        // 以命中点到碰撞箱的最近距离判断，直接命中大型生物也能生效。
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(RADIUS))) {
            if (!mob.isAlive() || mob instanceof Player || mob instanceof ArmorStand || mob.isSpectator()
                    || mob == owner || (owner != null && (owner.isAlliedTo(mob) || mob.isAlliedTo(owner)))
                    || (owner != null && mob instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID()))
                    || mob.getBoundingBox().distanceToSqr(center) > RADIUS * RADIUS) continue;
            // 直击和范围共用一次结算，基础伤害不走持续冻伤的倍率。
            mob.hurt(damageSources().thrown(this, owner), DAMAGE);
            if (mob.isAlive()) {
                mob.addEffect(new MobEffectInstance(FreezingEffect.FREEZING, DURATION, FreezingEffect.SPLASH), owner);
                level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY(0.5), mob.getZ(),
                        12, 0.25, 0.35, 0.25, 0.06);
            }
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f, 1.35f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1f, 0.7f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y + 0.2, center.z, 70, 0.45, 0.3, 0.45, 0.55);
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z, 20, 0.3, 0.15, 0.3, 0.13);
        discard();
    }
}
