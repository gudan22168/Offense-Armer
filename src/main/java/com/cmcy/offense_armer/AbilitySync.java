package com.cmcy.offense_armer;

/** 每个玩家单独记录已发送的快照。普通数值最多每 4 tick 发一次。 */
final class AbilitySync {
    private int level = -1;
    private boolean active;
    private boolean gliding;
    private float nitrogen;
    private float capacity;
    private int lastTick;

    boolean shellChanged(NitrogenAbility ability) {
        return level < 0 || active != ability.isActive() || gliding != ability.isGliding();
    }

    boolean shouldSend(NitrogenAbility ability, int tick) {
        if (shellChanged(ability) || level != ability.getLevel() || capacity != ability.getMaxNitrogen()) {
            return true;
        }
        float current = ability.getNitrogen();
        return current != nitrogen && (nitrogen == capacity || current == 0 || current == capacity || tick - lastTick >= 4);
    }

    void record(NitrogenAbility ability, int tick) {
        level = ability.getLevel();
        active = ability.isActive();
        gliding = ability.isGliding();
        nitrogen = ability.getNitrogen();
        capacity = ability.getMaxNitrogen();
        lastTick = tick;
    }
}
