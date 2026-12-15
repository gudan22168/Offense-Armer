package com.cmcy.offense_armer;

import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;

import com.cmcy.offense_armer.DevelopmentProgress.Skill;

/** 只有实际生效的能力事件才能向服务器提交训练。 */
final class AbilityTraining {
    private AbilityTraining() {}

    static void defend(ServerPlayer player, NitrogenAbility ability, Entity attacker, Skill skill) {
        if (attacker instanceof Enemy && !player.isAlliedTo(attacker)) {
            award(player, ability, skill, attacker.getUUID());
        }
    }

    static void award(ServerPlayer player, NitrogenAbility ability, Skill skill, UUID source) {
        if (!ability.isActive() || ability.getLevel() < skill.level || !player.isAlive()
                || player.isSpectator() || player.isCreative()) return;
        var progress = ability.progress();
        int gained = progress.practice(skill, player.level().getGameTime(), source);
        if (gained > 0) {
            player.displayClientMessage(Component.translatable("message.offense_armer.training",
                    Component.translatable("terminal.offense_armer.skill." + skill.name().toLowerCase(java.util.Locale.ROOT)),
                    gained, progress.mastery()).withColor(0x91E7C4), true);
        }
    }
}
