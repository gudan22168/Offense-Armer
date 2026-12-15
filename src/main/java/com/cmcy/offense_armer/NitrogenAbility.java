package com.cmcy.offense_armer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

/**
 * 玩家身上挂载的「氮气装甲」能力数据。
 * 由 DataAttachment 持久化，随玩家存档保存（copyOnDeath）。
 */
public class NitrogenAbility {
    /** 能力最高等级（原作 Level 4 为巅峰，Lv5 为超越原作的觉醒）。 */
    public static final int MAX_LEVEL = 5;

    private DevelopmentProgress progress = new DevelopmentProgress();
    private int level;
    private float nitrogen;
    private boolean active;
    /** 爆冲状态（客户端按键同步，不持久化）。 */
    private boolean bursting;
    private boolean gliding;
    private Vec3 lastFlightPosition;
    private Vec3 lastTrailPosition;
    // 这些状态只属于当前连接，不进入能力存档。
    final AbilitySync sync = new AbilitySync();
    float originalSpeed;
    float appliedSpeed = Float.NaN;
    private double surplusMb;
    /** 耗尽后的落地免伤宽限期（tick 数，不持久化）。 */
    private int fallGraceTicks;

    public NitrogenAbility() {
        this.level = 0;
        this.nitrogen = 0f;
        this.active = false;
    }

    public NitrogenAbility(int level, float nitrogen, boolean active) {
        setLevel(level);
        setNitrogen(nitrogen);
        setActive(active);
    }

    private NitrogenAbility(int level, float nitrogen, boolean active, java.util.Optional<DevelopmentProgress> saved) {
        this(level, nitrogen, active);
        saved.ifPresent(value -> progress = value);
    }

    DevelopmentProgress progress() {
        return progress;
    }

    boolean needsTraining() {
        return (level == 1 || level == 2) && progress.mastery() < DevelopmentProgress.MAX;
    }

    boolean tryDevelop(int next) {
        if (next != level + 1 || next > MAX_LEVEL || needsTraining()) return false;
        setLevel(next);
        return true;
    }

    int efficiencyPercent() {
        return level > 0 && level < MAX_LEVEL ? progress.mastery() / 10 : 0;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        int next = Math.clamp(level, 0, MAX_LEVEL);
        if (this.level != next) progress.resetStage();
        this.level = next;
        if (this.level == 0) {
            setActive(false);
        }
        if (this.level < 5) {
            setBursting(false);
            surplusMb = 0;
        }
        lastFlightPosition = lastTrailPosition = null;
    }

    public float getNitrogen() {
        return nitrogen;
    }

    public void setNitrogen(float nitrogen) {
        this.nitrogen = Float.isFinite(nitrogen) ? Math.max(0f, Math.min(getMaxNitrogen(), nitrogen)) : 0f;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active && level > 0 && nitrogen > 0;
        if (!this.active) {
            surplusMb = 0;
            setBursting(false);
            lastFlightPosition = lastTrailPosition = null;
        }
    }

    /** 服务器收到的位置才算移动。首次起飞和悬停不应拆掉脚下的方块。 */
    Vec3 updateFlightPosition(Vec3 current) {
        Vec3 previous = lastFlightPosition;
        lastFlightPosition = current;
        if (current == null) gliding = false;
        return displacement(previous, current);
    }

    Vec3 updateTrailPosition(Vec3 current) {
        Vec3 previous = lastTrailPosition;
        lastTrailPosition = current;
        return displacement(previous, current);
    }

    // 过滤跨区传送和重连后的首个坐标样本。
    private static Vec3 displacement(Vec3 previous, Vec3 current) {
        if (previous == null || current == null || previous.distanceToSqr(current) > 256) {
            return Vec3.ZERO;
        }
        return current.subtract(previous);
    }

    public boolean isBursting() {
        return bursting;
    }

    public void setBursting(boolean bursting) {
        this.bursting = bursting && active && level >= 5;
        if (!this.bursting) gliding = false;
    }

    boolean isGliding() {
        return gliding;
    }

    void setGliding(boolean forward) {
        gliding = bursting && forward;
    }

    public int getFallGraceTicks() {
        return fallGraceTicks;
    }

    public void setFallGraceTicks(int ticks) {
        this.fallGraceTicks = Math.max(0, ticks);
    }

    public void tickFallGrace() {
        if (this.fallGraceTicks > 0) {
            this.fallGraceTicks--;
        }
    }

    public float getMaxNitrogen() {
        return (float) Config.maxNitrogen;
    }

    public void addNitrogen(float amount) {
        setNitrogen(this.nitrogen + amount);
    }

    public void consumeNitrogen(float amount) {
        setNitrogen(this.nitrogen - amount);
    }

    /** 每个游戏刻只结算一次。基础消耗已耗尽时不允许自动回复将装甲重启。 */
    void settleTick(boolean flying) {
        double delta = Config.regenForLevel(level);
        if (active) {
            double upkeep = Config.drainPerTick * (100 - efficiencyPercent()) / 100;
            if (nitrogen <= upkeep) {
                setNitrogen(0);
                return;
            }
            delta -= upkeep;
            if (level >= 4 && flying) {
                delta -= Config.flightExtraDrain;
                if (bursting) {
                    delta -= Config.burstExtraDrain;
                }
            }
        }
        double next = nitrogen + delta;
        if (active && level == MAX_LEVEL && next > getMaxNitrogen() && MekanismCompat.isLoaded()) {
            surplusMb = Math.min(Config.mekanismChargeMb + 1.0,
                    surplusMb + (next - getMaxNitrogen()) * MekanismCompat.MB_PER_NITROGEN);
        } else if (next < getMaxNitrogen()) {
            surplusMb = 0;
        }
        setNitrogen((float) next);
    }

    long takeSurplusMb() {
        int whole = (int) Math.floor(surplusMb + 1.0e-7);
        surplusMb = Math.max(0, surplusMb - whole);
        return Math.min(Config.mekanismChargeMb, whole);
    }

    /** 按最小可转移单位结算，最后不足一单位的缺口也要付费。 */
    int refillBudget(int unitsPerPoint, int limit) {
        if (level == 0 || nitrogen >= getMaxNitrogen()) {
            return 0;
        }
        double missing = ((double) getMaxNitrogen() - nitrogen) * unitsPerPoint;
        // 浮点存档可能在整单位附近多出一个舍入误差。
        int units = (int) Math.round(missing);
        if ((float) (nitrogen + (double) units / unitsPerPoint) < getMaxNitrogen()) {
            units++;
        }
        return Math.min(limit, Math.max(1, units));
    }

    public static final Codec<NitrogenAbility> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("level").forGetter(NitrogenAbility::getLevel),
            Codec.FLOAT.fieldOf("nitrogen").forGetter(NitrogenAbility::getNitrogen),
            Codec.BOOL.fieldOf("active").forGetter(NitrogenAbility::isActive),
            DevelopmentProgress.CODEC.optionalFieldOf("development").forGetter(a -> java.util.Optional.of(a.progress))
    ).apply(instance, NitrogenAbility::new));
}
