package com.cmcy.offense_armer;

/** 仅保存第三人称姿态过渡。不改玩家碰撞箱、鞘翅状态和相机。 */
public final class BurstPose {
    public static float blend(net.minecraft.world.entity.LivingEntity entity, float partial) {
        if (!entity.hasData(ModAttachments.BURST_POSE.get()) || !entity.isAlive() || entity.isPassenger()
                || entity.isSleeping() || entity.isFallFlying() || entity.isSwimming() || entity.isAutoSpinAttack()) {
            return 0;
        }
        return entity.getData(ModAttachments.BURST_POSE.get()).amount(entity.tickCount, partial);
    }

    private static final float DURATION = 4f;
    private boolean gliding;
    private float start;
    private int changed;

    public void set(boolean gliding, int tick) {
        if (this.gliding == gliding) return;
        start = amount(tick, 0);
        changed = tick;
        this.gliding = gliding;
    }

    public float amount(int tick, float partial) {
        float t = Math.clamp((tick - changed + partial) / DURATION, 0f, 1f);
        return start + ((gliding ? 1f : 0f) - start) * t * t * (3f - 2f * t);
    }
}
